package com.smartcampus.timetable.service.importer;

import java.awt.image.BufferedImage;

public interface OcrEngine {

    record OcrResult(boolean available, String text, String diagnosticNote, int meanConfidence) {
        public OcrResult(boolean available, String text, String diagnosticNote) {
            this(available, text, diagnosticNote, -1);
        }
    }

    boolean isAvailable();

    OcrResult recognize(BufferedImage image);

    default OcrResult recognize(BufferedImage image, int pageSegMode) {
        return recognize(image);
    }
}
