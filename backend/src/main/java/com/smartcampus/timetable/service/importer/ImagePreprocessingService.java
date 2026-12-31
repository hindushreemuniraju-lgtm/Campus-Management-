package com.smartcampus.timetable.service.importer;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Pure-Java 21 image preprocessing pipeline for uploaded screenshots, photographs,
 * and rendered scanned PDF pages: bounded resizing, grayscale conversion, contrast
 * stretching, noise reduction, Otsu adaptive thresholding, and projection-based deskew.
 */
@Service
public class ImagePreprocessingService {

    private final int maxDimension;

    public ImagePreprocessingService(
            @Value("${smartcampus.timetable.import-jobs.max-image-dimension:4096}") int maxDimension
    ) {
        this.maxDimension = Math.max(512, maxDimension);
    }

    public BufferedImage decodeImage(byte[] bytes) throws IOException {
        ImageIO.scanForPlugins();
        try (ImageInputStream iis = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            if (iis == null) {
                throw new IOException("Corrupted or unreadable image stream.");
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(iis);
            if (!readers.hasNext()) {
                throw new IOException("Unsupported or corrupted image data.");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(iis, true, true);
                int w = reader.getWidth(0);
                int h = reader.getHeight(0);
                if (w <= 0 || h <= 0 || w > 10000 || h > 10000 || ((long) w * h) > 40_000_000L) {
                    throw new IOException("Image dimensions (" + w + "x" + h + ") exceed safe decompression limits.");
                }
                BufferedImage img = reader.read(0);
                if (img == null) {
                    throw new IOException("Unable to decode image pixels.");
                }
                return boundDimensions(img);
            } finally {
                reader.dispose();
            }
        }
    }

    public BufferedImage preprocessForOcr(BufferedImage source) {
        BufferedImage bounded = boundDimensions(source);
        BufferedImage upscaled = upscaleIfLowRes(bounded, 2000);
        BufferedImage gray = toGrayscale(upscaled);
        BufferedImage contrasted = stretchContrast(gray);
        BufferedImage denoised = boxBlur3x3(contrasted);
        BufferedImage binary = otsuBinarize(denoised);
        return autoDeskew(binary);
    }

    public BufferedImage upscaleIfLowRes(BufferedImage img, int minWidth) {
        int w = img.getWidth();
        int h = img.getHeight();
        if (w >= minWidth || w <= 0 || h <= 0) {
            return img;
        }
        double scale = Math.min(2.2, (double) minWidth / w);
        int targetW = Math.min(maxDimension, (int) Math.round(w * scale));
        int targetH = Math.min(maxDimension, (int) Math.round(h * scale));
        BufferedImage resized = new BufferedImage(targetW, targetH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = resized.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.drawImage(img, 0, 0, targetW, targetH, null);
        } finally {
            g.dispose();
        }
        return resized;
    }

    public BufferedImage cropNormalized(BufferedImage img, double xNorm, double yNorm, double wNorm, double hNorm) {
        int x = Math.max(0, Math.min(img.getWidth() - 1, (int) Math.round(xNorm * img.getWidth())));
        int y = Math.max(0, Math.min(img.getHeight() - 1, (int) Math.round(yNorm * img.getHeight())));
        int w = Math.max(10, Math.min(img.getWidth() - x, (int) Math.round(wNorm * img.getWidth())));
        int h = Math.max(10, Math.min(img.getHeight() - y, (int) Math.round(hNorm * img.getHeight())));
        return img.getSubimage(x, y, w, h);
    }

    public BufferedImage autoDeskew(BufferedImage binary) {
        double bestAngle = 0.0;
        double bestVar = horizontalProjectionVariance(binary);
        for (double angle = -3.0; angle <= 3.0; angle += 0.75) {
            if (Math.abs(angle) < 0.1) continue;
            BufferedImage candidate = rotate(binary, angle);
            double var = horizontalProjectionVariance(candidate);
            if (var > bestVar * 1.03) {
                bestVar = var;
                bestAngle = angle;
            }
        }
        return Math.abs(bestAngle) < 0.1 ? binary : rotate(binary, bestAngle);
    }

    private double horizontalProjectionVariance(BufferedImage binary) {
        int w = binary.getWidth();
        int h = binary.getHeight();
        int stepX = Math.max(1, w / 200);
        double sum = 0;
        double sumSq = 0;
        int count = 0;
        for (int y = 0; y < h; y += 2) {
            int dark = 0;
            for (int x = 0; x < w; x += stepX) {
                if (binary.getRaster().getSample(x, y, 0) < 128) dark++;
            }
            sum += dark;
            sumSq += (double) dark * dark;
            count++;
        }
        if (count == 0) return 0;
        double mean = sum / count;
        return (sumSq / count) - (mean * mean);
    }

    public BufferedImage boundDimensions(BufferedImage img) {
        int w = img.getWidth();
        int h = img.getHeight();
        if (w <= maxDimension && h <= maxDimension) {
            return img;
        }
        double scale = Math.min((double) maxDimension / w, (double) maxDimension / h);
        int targetW = Math.max(1, (int) Math.round(w * scale));
        int targetH = Math.max(1, (int) Math.round(h * scale));
        BufferedImage resized = new BufferedImage(targetW, targetH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = resized.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.drawImage(img, 0, 0, targetW, targetH, null);
        } finally {
            g.dispose();
        }
        return resized;
    }

    public BufferedImage rotate(BufferedImage img, double degrees) {
        if (Math.abs(degrees) < 0.05) {
            return img;
        }
        double rads = Math.toRadians(degrees);
        double sin = Math.abs(Math.sin(rads));
        double cos = Math.abs(Math.cos(rads));
        int w = img.getWidth();
        int h = img.getHeight();
        int newW = (int) Math.floor(w * cos + h * sin);
        int newH = (int) Math.floor(h * cos + w * sin);
        BufferedImage rotated = new BufferedImage(newW, newH, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = rotated.createGraphics();
        try {
            g.setColor(java.awt.Color.WHITE);
            g.fillRect(0, 0, newW, newH);
            AffineTransform at = new AffineTransform();
            at.translate((newW - w) / 2.0, (newH - h) / 2.0);
            at.rotate(rads, w / 2.0, h / 2.0);
            g.setTransform(at);
            g.drawImage(img, 0, 0, null);
        } finally {
            g.dispose();
        }
        return rotated;
    }

    public BufferedImage toGrayscale(BufferedImage src) {
        if (src.getType() == BufferedImage.TYPE_BYTE_GRAY) {
            return src;
        }
        BufferedImage gray = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = gray.createGraphics();
        try {
            g.drawImage(src, 0, 0, null);
        } finally {
            g.dispose();
        }
        return gray;
    }

    public BufferedImage stretchContrast(BufferedImage gray) {
        int w = gray.getWidth();
        int h = gray.getHeight();
        int min = 255;
        int max = 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int v = gray.getRaster().getSample(x, y, 0);
                if (v < min) min = v;
                if (v > max) max = v;
            }
        }
        if (max <= min) {
            return gray;
        }
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_BYTE_GRAY);
        double scale = 255.0 / (max - min);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int v = gray.getRaster().getSample(x, y, 0);
                int stretched = Math.min(255, Math.max(0, (int) Math.round((v - min) * scale)));
                out.getRaster().setSample(x, y, 0, stretched);
            }
        }
        return out;
    }

    public BufferedImage boxBlur3x3(BufferedImage gray) {
        int w = gray.getWidth();
        int h = gray.getHeight();
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_BYTE_GRAY);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int sum = 0;
                int count = 0;
                for (int dy = -1; dy <= 1; dy++) {
                    int ny = y + dy;
                    if (ny < 0 || ny >= h) continue;
                    for (int dx = -1; dx <= 1; dx++) {
                        int nx = x + dx;
                        if (nx < 0 || nx >= w) continue;
                        sum += gray.getRaster().getSample(nx, ny, 0);
                        count++;
                    }
                }
                out.getRaster().setSample(x, y, 0, sum / Math.max(1, count));
            }
        }
        return out;
    }

    public BufferedImage otsuBinarize(BufferedImage gray) {
        int w = gray.getWidth();
        int h = gray.getHeight();
        int[] hist = new int[256];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                hist[gray.getRaster().getSample(x, y, 0)]++;
            }
        }
        int total = w * h;
        double sum = 0;
        for (int i = 0; i < 256; i++) {
            sum += i * hist[i];
        }
        double sumB = 0;
        int wB = 0;
        double varMax = 0;
        int threshold = 128;
        for (int t = 0; t < 256; t++) {
            wB += hist[t];
            if (wB == 0) continue;
            int wF = total - wB;
            if (wF == 0) break;
            sumB += t * hist[t];
            double mB = sumB / wB;
            double mF = (sum - sumB) / wF;
            double varBetween = (double) wB * wF * (mB - mF) * (mB - mF);
            if (varBetween > varMax) {
                varMax = varBetween;
                threshold = t;
            }
        }
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_BYTE_GRAY);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int v = gray.getRaster().getSample(x, y, 0);
                out.getRaster().setSample(x, y, 0, v > threshold ? 255 : 0);
            }
        }
        return out;
    }
}
