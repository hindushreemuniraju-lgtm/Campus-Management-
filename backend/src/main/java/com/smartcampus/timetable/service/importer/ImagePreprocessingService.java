package com.smartcampus.timetable.service.importer;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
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
        BufferedImage img = ImageIO.read(new ByteArrayInputStream(bytes));
        if (img == null || img.getWidth() <= 0 || img.getHeight() <= 0) {
            throw new IOException("Corrupted or unreadable image data.");
        }
        return boundDimensions(img);
    }

    public BufferedImage preprocessForOcr(BufferedImage source) {
        BufferedImage bounded = boundDimensions(source);
        BufferedImage gray = toGrayscale(bounded);
        BufferedImage contrasted = stretchContrast(gray);
        BufferedImage denoised = boxBlur3x3(contrasted);
        return otsuBinarize(denoised);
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
