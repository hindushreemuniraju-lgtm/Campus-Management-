package com.smartcampus.timetable.service.importer;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Layout-agnostic parser for extracted timetable text (PDF text, OCR output, or CSV/XLSX rows).
 * Supports row-wise day grids, column-wise day grids, and delimited slot lines without
 * assuming a single fixed institutional template.
 */
@Component
public class TimetableTextParser {

    public record ExtractedMetadata(
            String institutionName,
            String departmentHint,
            String academicYearHint,
            Integer semesterHint,
            String sectionHint,
            LocalDate effectiveDateHint
    ) {}

    public record RawSlotCandidate(
            int pageNumber,
            String rawDayText,
            String rawPeriodText,
            String rawTimeText,
            String rawSubjectText,
            String rawFacultyText,
            String rawRoomText,
            String rawClassTypeText,
            String rawBatchText,
            DayOfWeek parsedDay,
            Integer parsedPeriodNumber,
            LocalTime parsedStartTime,
            LocalTime parsedEndTime,
            boolean breakSlot,
            int spanPeriods
    ) {}

    private static final Pattern TIME_RANGE_PATTERN = Pattern.compile(
            "(\\d{1,2}[:.]\\d{2})\\s*(A\\.?\\s*M\\.?|P\\.?\\s*M\\.?)?\\s*(?:[-–—~]|T[o0]|1o)+\\s*(\\d{1,2}[:.]\\d{2})\\s*(A\\.?\\s*M\\.?|P\\.?\\s*M\\.?)?",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern SINGLE_TIME_TOKEN_PATTERN = Pattern.compile(
            "(\\d{1,2}[:.]\\d{2})\\s*(A\\.?\\s*M\\.?|P\\.?\\s*M\\.?)?",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern PERIOD_NUM_PATTERN = Pattern.compile(
            "\\b(?:P|PERIOD)\\s*[-:]?\\s*(\\d{1,2})(?:\\s*[-–]\\s*P?(\\d{1,2}))?\\b",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern SUBJECT_CODE_PATTERN = Pattern.compile(
            "\\b([A-Z]{2,5}\\d{2,4}[A-Z]?)\\b"
    );
    private static final Pattern ROOM_CODE_PATTERN = Pattern.compile(
            "\\b((?:CR|LH|LAB|RM|ROOM|HALL)[- ]?[A-Z0-9]{1,8}|[A-Z]{1,3}-\\d{2,4})\\b",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern FACULTY_ID_PATTERN = Pattern.compile(
            "\\b(FAC\\d{2,6}|[A-Z]{2,4}\\d{3,4})\\b"
    );
    private static final Pattern SEM_PATTERN = Pattern.compile(
            "\\b(?:SEM(?:ESTER)?\\s*[:\\-]?\\s*([1-8]))\\b",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern SEC_PATTERN = Pattern.compile(
            "\\b(?:SEC(?:TION)?\\s*[:\\-]?\\s*([A-Z]))\\b",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern YEAR_PATTERN = Pattern.compile(
            "\\b(20\\d{2}\\s*[-–/]\\s*(?:20)?\\d{2})\\b"
    );
    private static final Pattern DATE_ISO_PATTERN = Pattern.compile(
            "\\b(20\\d{2}-\\d{2}-\\d{2})\\b"
    );
    private static final Pattern PARENS_FACULTY_PATTERN = Pattern.compile("\\(([^()]{2,40})\\)");

    public ExtractedMetadata extractMetadata(String fullText) {
        if (fullText == null || fullText.isBlank()) {
            return new ExtractedMetadata(null, null, null, null, null, null);
        }
        String[] lines = fullText.split("\\R");
        String institution = null;
        String dept = null;
        String year = null;
        Integer sem = null;
        String sec = null;
        LocalDate effDate = null;

        for (int i = 0; i < Math.min(lines.length, 12); i++) {
            String line = lines[i].trim();
            if (line.isBlank()) continue;
            if (institution == null && line.length() >= 6 && !line.toUpperCase(Locale.ROOT).contains("TIMETABLE")) {
                institution = line.length() > 180 ? line.substring(0, 180) : line;
            }
            if (dept == null && (line.toUpperCase(Locale.ROOT).contains("DEPARTMENT") || line.toUpperCase(Locale.ROOT).contains("DEPT"))) {
                dept = line.replaceAll("(?i)department\\s*(of)?\\s*[:\\-]?\\s*", "").trim();
            }
        }

        Matcher ym = YEAR_PATTERN.matcher(fullText);
        if (ym.find()) year = ym.group(1).replaceAll("\\s+", "");

        Matcher sm = SEM_PATTERN.matcher(fullText);
        if (sm.find()) sem = Integer.parseInt(sm.group(1));

        Matcher secm = SEC_PATTERN.matcher(fullText);
        if (secm.find()) sec = secm.group(1).toUpperCase(Locale.ROOT);

        Matcher dm = DATE_ISO_PATTERN.matcher(fullText);
        if (dm.find()) {
            try {
                effDate = LocalDate.parse(dm.group(1));
            } catch (Exception ignored) {
                // ignore invalid date
            }
        }
        return new ExtractedMetadata(institution, dept, year, sem, sec, effDate);
    }

    public List<RawSlotCandidate> parsePageText(int pageNumber, String text) {
        List<RawSlotCandidate> slots = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return slots;
        }
        String[] lines = text.split("\\R");

        // Check for column-wise day header (e.g. "Period | Time | MON | TUE | WED | THU | FRI")
        DayOfWeek[] columnDays = null;
        for (String rawLine : lines) {
            String trimmed = rawLine.trim();
            if (trimmed.isBlank()) continue;

            String[] cols = splitColumns(trimmed);
            if (columnDays == null && cols.length >= 4 && countDayColumns(cols) >= 3) {
                columnDays = mapDayColumns(cols);
                continue;
            }

            if (columnDays != null && cols.length >= 3) {
                LocalTime[] times = parseTimeRange(trimmed);
                Integer periodNum = parsePeriodNumber(cols[0]);
                for (int c = 0; c < Math.min(cols.length, columnDays.length); c++) {
                    DayOfWeek day = columnDays[c];
                    if (day == null) continue;
                    String cell = cols[c].trim();
                    if (cell.isBlank() || cell.equals("-") || cell.equalsIgnoreCase("FREE")) continue;
                    slots.add(parseCellContent(pageNumber, day.name(), cols[0], extractTimeText(trimmed), cell, day, periodNum, times));
                }
                continue;
            }

            // Row-wise day grid or delimited slot line starting with a day name
            DayOfWeek lineDay = detectLeadingDay(cols.length > 0 ? cols[0] : trimmed);
            if (lineDay != null && cols.length >= 2) {
                // Check if this is a single slot line: DAY | P1 | 09:00-10:00 | CS301 | FAC01 | CR-101 | LECTURE
                if (cols.length >= 4 && (parseTimeRange(trimmed) != null || parsePeriodNumber(cols[1]) != null)) {
                    String pText = cols[1];
                    String tText = cols.length > 2 ? cols[2] : "";
                    LocalTime[] times = parseTimeRange(trimmed);
                    Integer pNum = parsePeriodNumber(pText);
                    String subj = cols.length > 3 ? cols[3] : "";
                    String fac = cols.length > 4 ? cols[4] : "";
                    String room = cols.length > 5 ? cols[5] : "";
                    String ctype = cols.length > 6 ? cols[6] : "";
                    boolean isBreak = isBreakText(subj) || isBreakText(pText);
                    int span = detectSpan(pText, times, ctype);
                    slots.add(new RawSlotCandidate(
                            pageNumber,
                            cols[0],
                            pText,
                            tText,
                            subj,
                            fac,
                            room,
                            ctype,
                            null,
                            lineDay,
                            pNum,
                            times != null ? times[0] : null,
                            times != null ? times[1] : null,
                            isBreak,
                            span
                    ));
                } else {
                    // Row-wise matrix: MON | Cell1 | Cell2 | Cell3 ...
                    for (int c = 1; c < cols.length; c++) {
                        String cell = cols[c].trim();
                        if (cell.isBlank() || cell.equals("-")) continue;
                        LocalTime[] times = parseTimeRange(cell);
                        slots.add(parseCellContent(pageNumber, cols[0], "P" + c, extractTimeText(cell), cell, lineDay, c, times));
                    }
                }
            }
        }
        return slots;
    }

    private RawSlotCandidate parseCellContent(
            int pageNumber,
            String rawDay,
            String rawPeriod,
            String rawTime,
            String cell,
            DayOfWeek day,
            Integer periodNum,
            LocalTime[] times
    ) {
        if (isBreakText(cell)) {
            return new RawSlotCandidate(
                    pageNumber, rawDay, rawPeriod, rawTime, cell, null, null, "BREAK", null,
                    day, periodNum, times != null ? times[0] : null, times != null ? times[1] : null,
                    true, 1
            );
        }

        String subj = cell;
        Matcher sm = SUBJECT_CODE_PATTERN.matcher(cell);
        if (sm.find()) {
            subj = sm.group(1);
        }

        String fac = null;
        Matcher pm = PARENS_FACULTY_PATTERN.matcher(cell);
        if (pm.find()) {
            fac = pm.group(1).trim();
        } else {
            Matcher fm = FACULTY_ID_PATTERN.matcher(cell);
            while (fm.find()) {
                String cand = fm.group(1);
                if (!cand.equals(subj)) {
                    fac = cand;
                    break;
                }
            }
        }

        String room = null;
        Matcher rm = ROOM_CODE_PATTERN.matcher(cell);
        if (rm.find()) {
            room = rm.group(1).trim();
        }

        String classType = inferClassType(cell);
        int span = detectSpan(rawPeriod, times, cell);

        return new RawSlotCandidate(
                pageNumber,
                rawDay,
                rawPeriod,
                rawTime,
                subj,
                fac,
                room,
                classType,
                null,
                day,
                periodNum,
                times != null ? times[0] : null,
                times != null ? times[1] : null,
                false,
                span
        );
    }

    private String[] splitColumns(String line) {
        if (line.contains("|")) {
            return line.split("\\s*\\|\\s*");
        }
        if (line.contains("\t")) {
            return line.split("\\t+");
        }
        if (line.contains(";")) {
            return line.split("\\s*;\\s*");
        }
        if (line.contains(",")) {
            return line.split("\\s*,\\s*");
        }
        return line.split("\\s{2,}");
    }

    private int countDayColumns(String[] cols) {
        int count = 0;
        for (String c : cols) {
            if (parseDay(c) != null) count++;
        }
        return count;
    }

    private DayOfWeek[] mapDayColumns(String[] cols) {
        DayOfWeek[] map = new DayOfWeek[cols.length];
        for (int i = 0; i < cols.length; i++) {
            map[i] = parseDay(cols[i]);
        }
        return map;
    }

    private DayOfWeek detectLeadingDay(String token) {
        if (token == null) return null;
        return parseDay(token);
    }

    public static DayOfWeek parseDay(String raw) {
        if (raw == null) return null;
        String norm = raw.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        if (norm.startsWith("MON") || norm.startsWith("M0N")) return DayOfWeek.MONDAY;
        if (norm.startsWith("TUE")) return DayOfWeek.TUESDAY;
        if (norm.startsWith("WED")) return DayOfWeek.WEDNESDAY;
        if (norm.startsWith("THU") || norm.startsWith("THJR")) return DayOfWeek.THURSDAY;
        if (norm.startsWith("FRI") || norm.startsWith("FR1")) return DayOfWeek.FRIDAY;
        if (norm.startsWith("SAT")) return DayOfWeek.SATURDAY;
        return null;
    }

    public static Integer parsePeriodNumber(String raw) {
        if (raw == null) return null;
        Matcher m = PERIOD_NUM_PATTERN.matcher(raw.trim());
        if (m.find()) {
            return Integer.parseInt(m.group(1));
        }
        if (raw.trim().matches("\\d{1,2}")) {
            return Integer.parseInt(raw.trim());
        }
        return null;
    }

    public static LocalTime[] parseTimeRange(String raw) {
        if (raw == null) return null;
        String singleLine = raw.replaceAll("\\R+", " ")
                .replace('$', '5')
                .replaceAll("\\s+", " ")
                .trim();
        String t1 = null;
        String ap1 = null;
        String t2 = null;
        String ap2 = null;
        Matcher m = TIME_RANGE_PATTERN.matcher(singleLine);
        if (m.find()) {
            t1 = m.group(1);
            ap1 = m.group(2);
            t2 = m.group(3);
            ap2 = m.group(4);
        } else {
            Matcher tm = SINGLE_TIME_TOKEN_PATTERN.matcher(singleLine);
            if (tm.find()) {
                t1 = tm.group(1);
                ap1 = tm.group(2);
                if (tm.find()) {
                    t2 = tm.group(1);
                    ap2 = tm.group(2);
                }
            }
        }
        if (t1 == null || t2 == null) return null;
        try {
            LocalTime start = parseFlexibleTime(t1, ap1);
            LocalTime end = parseFlexibleTime(t2, ap2);
            if (start != null && end != null && !end.isAfter(start) && start.getHour() >= 7 && end.getHour() <= 7) {
                end = end.plusHours(12);
            }
            if (start != null && end != null && end.isAfter(start)) {
                return new LocalTime[]{start, end};
            }
        } catch (Exception ignored) {
            // ignore unparseable time
        }
        return null;
    }

    private static LocalTime parseFlexibleTime(String t, String amPm) {
        String clean = t.replace('.', ':');
        String[] parts = clean.split(":");
        int h = Integer.parseInt(parts[0]);
        int m = Integer.parseInt(parts[1]);
        if (amPm != null) {
            String ap = amPm.replace(".", "").replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
            if (ap.equals("PM") && h < 12) h += 12;
            if (ap.equals("AM") && h == 12) h = 0;
        } else if (h >= 1 && h <= 6) {
            // Typical afternoon college slot without PM marker (e.g. 1:00 - 2:00)
            h += 12;
        }
        if (h < 0 || h > 23 || m < 0 || m > 59) return null;
        return LocalTime.of(h, m);
    }

    private String extractTimeText(String raw) {
        Matcher m = TIME_RANGE_PATTERN.matcher(raw);
        return m.find() ? m.group(0) : null;
    }

    private boolean isBreakText(String text) {
        if (text == null) return false;
        String u = text.toUpperCase(Locale.ROOT);
        return u.contains("LUNCH") || u.contains("SHORT BREAK") || u.contains("TEA BREAK") || u.contains("RECESS") || u.equals("BREAK");
    }

    private String inferClassType(String text) {
        return inferClassTypeName(text, 1);
    }

    public static String inferClassTypeName(String text, int span) {
        if (text == null || text.isBlank()) {
            return span >= 2 ? "LAB" : "LECTURE";
        }
        String u = text.toUpperCase(Locale.ROOT);
        String compact = u.replaceAll("[^A-Z]", "");
        if (compact.contains("COUNSEL") || compact.contains("MENTOR")) {
            return "COUNSELING";
        }
        if (compact.contains("DEPTACT") || compact.contains("DEPARTMENTACT")) {
            return "DEPARTMENT_ACTIVITY";
        }
        if (compact.contains("COMMUNITYPROJ") || compact.contains("COMMPROJ")
                || compact.contains("MINIPROJ") || compact.contains("MAJORPROJ")
                || compact.contains("PROJECT")) {
            return "COMMUNITY_PROJECT";
        }
        if (compact.contains("TUTORIAL") || u.matches(".*\\bTUT\\b.*")) {
            return "TUTORIAL";
        }
        if (compact.contains("LAB") || compact.contains("PRACTICAL") || span >= 2) {
            return "LAB";
        }
        return "LECTURE";
    }

    public static boolean looksLikeTimeRange(String text) {
        if (text == null || text.isBlank()) return false;
        String stripped = stripTimeRange(text);
        return stripped.isBlank() && parseTimeRange(text) != null;
    }

    public static String stripTimeRange(String text) {
        if (text == null) return "";
        String cleaned = TIME_RANGE_PATTERN.matcher(text).replaceAll(" ");
        cleaned = SINGLE_TIME_TOKEN_PATTERN.matcher(cleaned).replaceAll(" ");
        return cleaned.replaceAll("[\\-–—|:]+", " ").replaceAll("\\s+", " ").trim();
    }

    /**
     * Returns true for synthetic placeholder strings that must never be treated as actual faculty names or aliases.
     */
    public static boolean isPlaceholderFacultyLabel(String raw) {
        if (raw == null || raw.isBlank()) {
            return true;
        }
        String trimmed = raw.trim().replaceAll("^\\((.*)\\)$", "$1").trim().toLowerCase(Locale.ROOT);
        if (trimmed.isBlank()) {
            return true;
        }
        return trimmed.equals("missing faculty")
                || trimmed.startsWith("no faculty listed")
                || trimmed.equals("no faculty")
                || trimmed.equals("faculty missing")
                || trimmed.equals("unassigned")
                || trimmed.equals("none")
                || trimmed.equals("n/a")
                || trimmed.equals("na")
                || trimmed.equals("tbd")
                || trimmed.equals("tba")
                || trimmed.equals("-")
                || trimmed.equals("—");
    }

    /**
     * Splits combined laboratory/co-teaching faculty labels separated by "+" into individual tokens.
     * Example: "KGJ + KGM" -> ["KGJ", "KGM"], "MSC+PTS" -> ["MSC", "PTS"].
     * Filters out placeholder values such as "(Missing Faculty)" or "No faculty listed".
     */
    public static List<String> splitFacultyTokens(String rawFacultyText) {
        if (rawFacultyText == null || rawFacultyText.isBlank()) {
            return List.of();
        }
        List<String> tokens = new ArrayList<>();
        java.util.LinkedHashSet<String> seenNorm = new java.util.LinkedHashSet<>();
        for (String part : rawFacultyText.split("\\+")) {
            String trimmed = part.trim();
            if (trimmed.isBlank() || isPlaceholderFacultyLabel(trimmed)) continue;
            String norm = trimmed.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
            if (!norm.isBlank() && seenNorm.add(norm)) {
                tokens.add(trimmed);
            }
        }
        return tokens;
    }

    private int detectSpan(String periodText, LocalTime[] times, String extra) {
        if (periodText != null) {
            Matcher m = PERIOD_NUM_PATTERN.matcher(periodText);
            if (m.find() && m.group(2) != null) {
                int p1 = Integer.parseInt(m.group(1));
                int p2 = Integer.parseInt(m.group(2));
                if (p2 > p1 && (p2 - p1 + 1) <= 4) {
                    return p2 - p1 + 1;
                }
            }
        }
        if (times != null) {
            long mins = java.time.Duration.between(times[0], times[1]).toMinutes();
            if (mins >= 100 && mins <= 240) {
                return (int) Math.max(2, Math.round(mins / 60.0));
            }
        }
        if (extra != null && extra.toUpperCase(Locale.ROOT).contains("2 HRS")) {
            return 2;
        }
        return 1;
    }
}
