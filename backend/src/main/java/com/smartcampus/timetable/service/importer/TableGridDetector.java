package com.smartcampus.timetable.service.importer;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Pure-Java 21 morphological grid-line detector for bordered timetable images.
 * Detects horizontal/vertical table borders and reconstructs cells including
 * horizontal and vertical merged spans.
 */
@Component
public class TableGridDetector {

    public record DetectedCell(
            int rowIndex,
            int colIndex,
            int rowSpan,
            int colSpan,
            Rectangle bounds
    ) {}

    public record DetectedTable(
            Rectangle tableBounds,
            List<Integer> rowLines,
            List<Integer> colLines,
            List<DetectedCell> cells
    ) {}

    public DetectedTable detect(BufferedImage binary) {
        int w = binary.getWidth();
        int h = binary.getHeight();
        if (w < 100 || h < 100) {
            return null;
        }

        // 1. Find horizontal grid lines (rows with >= 35% black pixels across width)
        boolean[] isHorizLine = new boolean[h];
        for (int y = 0; y < h; y++) {
            int dark = 0;
            for (int x = 0; x < w; x++) {
                if (binary.getRaster().getSample(x, y, 0) < 128) dark++;
            }
            if (dark >= w * 0.35) {
                isHorizLine[y] = true;
            }
        }
        List<Integer> rowLines = collapseBands(isHorizLine, Math.max(20, h / 40));
        if (rowLines.size() < 4) {
            return null;
        }

        int topY = rowLines.get(0);
        int bottomY = rowLines.get(rowLines.size() - 1);
        int tableH = bottomY - topY;
        if (tableH < 60) {
            return null;
        }

        // 2. Find vertical grid lines within [topY, bottomY].
        // Keep slightly-tilted real borders (dark >= 30%) while rejecting scattered letter alignment
        // (e.g. a false split inside "12:05 PM") by requiring either >= 42% vertical darkness or a >= 18% contiguous stroke.
        boolean[] isVertLine = new boolean[w];
        int[] vertDark = new int[w];
        for (int x = 0; x < w; x++) {
            int dark = 0;
            int run = 0;
            int maxRun = 0;
            for (int y = topY; y <= bottomY; y++) {
                if (binary.getRaster().getSample(x, y, 0) < 128) {
                    dark++;
                    run++;
                    if (run > maxRun) maxRun = run;
                } else {
                    run = 0;
                }
            }
            vertDark[x] = dark;
            if (dark >= tableH * 0.42 || (dark >= tableH * 0.28 && maxRun >= tableH * 0.18)) {
                isVertLine[x] = true;
            }
        }
        List<Integer> colLines = collapseBands(isVertLine, Math.max(30, w / 28));
        // Drop any spurious interior split that yields a narrow (< 6.2% of table width) sub-column
        if (colLines.size() >= 4) {
            int tableW = colLines.get(colLines.size() - 1) - colLines.get(0);
            int minColW = Math.max(35, (int) Math.round(tableW * 0.062));
            List<Integer> filtered = new ArrayList<>();
            filtered.add(colLines.get(0));
            for (int i = 1; i < colLines.size() - 1; i++) {
                int prev = filtered.get(filtered.size() - 1);
                int cur = colLines.get(i);
                int next = colLines.get(i + 1);
                if (cur - prev < minColW || next - cur < minColW) {
                    // Keep the stronger border line if it's closer to the previous one
                    if (cur - prev < minColW && vertDark[cur] > vertDark[prev] && filtered.size() > 1) {
                        filtered.set(filtered.size() - 1, cur);
                    }
                    continue;
                }
                filtered.add(cur);
            }
            filtered.add(colLines.get(colLines.size() - 1));
            colLines = filtered;
        }
        if (colLines.size() < 4) {
            return null;
        }

        int leftX = colLines.get(0);
        int rightX = colLines.get(colLines.size() - 1);
        int numRows = rowLines.size() - 1;
        int numCols = colLines.size() - 1;

        boolean[][] visited = new boolean[numRows][numCols];
        List<DetectedCell> cells = new ArrayList<>();

        for (int r = 0; r < numRows; r++) {
            for (int c = 0; c < numCols; c++) {
                if (visited[r][c]) continue;

                // Determine horizontal colSpan by checking whether the right border exists in row r
                int colSpan = 1;
                while (c + colSpan < numCols) {
                    int borderX = colLines.get(c + colSpan);
                    if (hasVerticalSegment(binary, borderX, rowLines.get(r), rowLines.get(r + 1))) {
                        break;
                    }
                    colSpan++;
                }

                // Determine vertical rowSpan by checking whether the bottom border exists across [c, c+colSpan)
                int rowSpan = 1;
                while (r + rowSpan < numRows) {
                    int borderY = rowLines.get(r + rowSpan);
                    if (hasHorizontalSegment(binary, borderY, colLines.get(c), colLines.get(c + colSpan))) {
                        break;
                    }
                    rowSpan++;
                }

                for (int rr = r; rr < r + rowSpan; rr++) {
                    for (int cc = c; cc < c + colSpan; cc++) {
                        visited[rr][cc] = true;
                    }
                }

                int x1 = colLines.get(c);
                int y1 = rowLines.get(r);
                int x2 = colLines.get(c + colSpan);
                int y2 = rowLines.get(r + rowSpan);
                if ((x2 - x1) >= 10 && (y2 - y1) >= 10) {
                    cells.add(new DetectedCell(r, c, rowSpan, colSpan, new Rectangle(x1, y1, x2 - x1, y2 - y1)));
                }
            }
        }

        return new DetectedTable(
                new Rectangle(leftX, topY, rightX - leftX, bottomY - topY),
                rowLines,
                colLines,
                cells
        );
    }

    private List<Integer> collapseBands(boolean[] flags, int minGap) {
        List<Integer> centers = new ArrayList<>();
        int start = -1;
        for (int i = 0; i < flags.length; i++) {
            if (flags[i] && start == -1) {
                start = i;
            } else if (!flags[i] && start != -1) {
                int center = (start + i - 1) / 2;
                if (centers.isEmpty() || (center - centers.get(centers.size() - 1)) >= minGap) {
                    centers.add(center);
                }
                start = -1;
            }
        }
        if (start != -1) {
            int center = (start + flags.length - 1) / 2;
            if (centers.isEmpty() || (center - centers.get(centers.size() - 1)) >= minGap) {
                centers.add(center);
            }
        }
        return centers;
    }

    private boolean hasVerticalSegment(BufferedImage binary, int xCenter, int y1, int y2) {
        int margin = Math.max(2, (y2 - y1) / 8);
        int startY = Math.min(y2, y1 + margin);
        int endY = Math.max(startY + 1, y2 - margin);
        int len = endY - startY;
        int darkRows = 0;
        for (int y = startY; y < endY; y++) {
            boolean hit = false;
            for (int dx = -2; dx <= 2; dx++) {
                int x = xCenter + dx;
                if (x >= 0 && x < binary.getWidth() && binary.getRaster().getSample(x, y, 0) < 128) {
                    hit = true;
                    break;
                }
            }
            if (hit) darkRows++;
        }
        return darkRows >= len * 0.55;
    }

    private boolean hasHorizontalSegment(BufferedImage binary, int yCenter, int x1, int x2) {
        int margin = Math.max(2, (x2 - x1) / 8);
        int startX = Math.min(x2, x1 + margin);
        int endX = Math.max(startX + 1, x2 - margin);
        int len = endX - startX;
        int darkCols = 0;
        for (int x = startX; x < endX; x++) {
            boolean hit = false;
            for (int dy = -3; dy <= 3; dy++) {
                int y = yCenter + dy;
                if (y >= 0 && y < binary.getHeight() && binary.getRaster().getSample(x, y, 0) < 128) {
                    hit = true;
                    break;
                }
            }
            if (hit) darkCols++;
        }
        return darkCols >= len * 0.34;
    }
}
