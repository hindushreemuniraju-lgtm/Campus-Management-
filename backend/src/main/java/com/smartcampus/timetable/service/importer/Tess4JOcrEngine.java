package com.smartcampus.timetable.service.importer;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.sourceforge.tess4j.ITessAPI;
import net.sourceforge.tess4j.Tesseract;
import net.sourceforge.tess4j.TesseractException;
import net.sourceforge.tess4j.Word;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Self-hosted Tess4J / Tesseract OCR adapter with configurable PSM and word-level confidence.
 */
@Component
public class Tess4JOcrEngine implements OcrEngine {

    private final String configuredDataPath;
    private final String language;

    public Tess4JOcrEngine(
            @Value("${smartcampus.timetable.import-jobs.tesseract-datapath:}") String configuredDataPath,
            @Value("${smartcampus.timetable.import-jobs.tesseract-language:eng}") String language
    ) {
        this.configuredDataPath = configuredDataPath;
        this.language = (language == null || language.isBlank()) ? "eng" : language.trim();
    }

    @Override
    public boolean isAvailable() {
        return resolveDataPath() != null;
    }

    @Override
    public OcrResult recognize(BufferedImage image) {
        return recognize(image, 6);
    }

    @Override
    public OcrResult recognize(BufferedImage image, int pageSegMode) {
        Path dataPath = resolveDataPath();
        if (dataPath == null) {
            return new OcrResult(
                    false,
                    "",
                    "Native Tesseract OCR (tessdata/" + language + ".traineddata) is not installed on this host. "
                            + "Use side-by-side manual entry or install Tesseract OCR.",
                    -1
            );
        }
        try {
            Tesseract tesseract = new Tesseract();
            tesseract.setDatapath(dataPath.toString());
            tesseract.setLanguage(language);
            tesseract.setPageSegMode(pageSegMode);
            String text = tesseract.doOCR(image);
            int meanConf = -1;
            try {
                List<Word> words = tesseract.getWords(image, ITessAPI.TessPageIteratorLevel.RIL_WORD);
                if (words != null && !words.isEmpty()) {
                    meanConf = (int) Math.round(words.stream()
                            .mapToDouble(Word::getConfidence)
                            .filter(c -> c >= 0)
                            .average()
                            .orElse(-1));
                }
            } catch (Exception ignored) {
                // Word confidence is optional
            }
            return new OcrResult(true, text == null ? "" : text, null, meanConf);
        } catch (UnsatisfiedLinkError | NoClassDefFoundError | TesseractException ex) {
            return new OcrResult(
                    false,
                    "",
                    "OCR engine unavailable on host: " + ex.getMessage(),
                    -1
            );
        }
    }

    private Path resolveDataPath() {
        List<String> candidates = new java.util.ArrayList<>();
        if (configuredDataPath != null && !configuredDataPath.isBlank()) {
            candidates.add(configuredDataPath.trim());
        }
        String envPrefix = System.getenv("TESSDATA_PREFIX");
        if (envPrefix != null && !envPrefix.isBlank()) {
            candidates.add(envPrefix.trim());
        }
        candidates.add("C:\\Program Files\\Tesseract-OCR\\tessdata");
        candidates.add("/usr/share/tesseract-ocr/5/tessdata");
        candidates.add("/usr/share/tesseract-ocr/4.00/tessdata");
        candidates.add("/usr/share/tessdata");

        for (String candidate : candidates) {
            try {
                Path p = Path.of(candidate);
                if (Files.isDirectory(p) && Files.exists(p.resolve(language + ".traineddata"))) {
                    return p;
                }
            } catch (Exception ignored) {
                // ignore invalid path syntax
            }
        }
        return null;
    }
}
