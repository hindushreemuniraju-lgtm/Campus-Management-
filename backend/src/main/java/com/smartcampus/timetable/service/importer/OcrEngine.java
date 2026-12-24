package com.smartcampus.timetable.service.importer;

import java.awt.image.BufferedImage;

public interface OcrEngine {

    record OcrResult(boolean available, String text, String diagnosticNote) {}

    boolean isAvailable();

    OcrResult recognize(BufferedImage image);
}
