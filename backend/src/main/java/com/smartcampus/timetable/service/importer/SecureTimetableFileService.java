package com.smartcampus.timetable.service.importer;

import com.smartcampus.timetable.domain.ImportSourceFormat;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/**
 * Validates uploaded timetable files by magic bytes (not file extension alone),
 * enforces size limits, computes SHA-256 checksums, and stores temporary files
 * inside a path-traversal-safe directory.
 */
@Service
public class SecureTimetableFileService {

    public record ValidatedUpload(
            String originalFilename,
            String detectedMimeType,
            ImportSourceFormat sourceFormat,
            long sizeBytes,
            String sha256Hex,
            String tempStorageKey,
            byte[] bytes
    ) {}

    private final Path tempDir;
    private final long maxFileBytes;

    public SecureTimetableFileService(
            @Value("${smartcampus.timetable.import-jobs.temp-dir:${java.io.tmpdir}/smartcampus-timetable-imports}") String tempDirPath,
            @Value("${smartcampus.timetable.import-jobs.max-file-bytes:10485760}") long maxFileBytes
    ) {
        this.tempDir = Path.of(tempDirPath).toAbsolutePath().normalize();
        this.maxFileBytes = maxFileBytes;
    }

    public ValidatedUpload validateAndStore(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Uploaded timetable file is empty.");
        }
        if (file.getSize() > maxFileBytes) {
            throw new ResponseStatusException(
                    HttpStatus.PAYLOAD_TOO_LARGE,
                    "File exceeds maximum allowed size of " + (maxFileBytes / (1024 * 1024)) + " MB."
            );
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unable to read uploaded file.");
        }
        if (bytes.length == 0 || bytes.length > maxFileBytes) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid uploaded file size.");
        }

        String safeName = sanitizeFilename(file.getOriginalFilename());
        ImportSourceFormat format = detectFormatByMagicBytes(bytes, safeName);
        String mimeType = mimeTypeFor(format);
        String sha256 = sha256Hex(bytes);
        String storageKey = UUID.randomUUID() + "." + format.name().toLowerCase(Locale.ROOT);

        try {
            Files.createDirectories(tempDir);
            Path target = resolveSafePath(storageKey);
            Files.write(target, bytes);
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to store temporary import file.");
        }

        return new ValidatedUpload(safeName, mimeType, format, bytes.length, sha256, storageKey, bytes);
    }

    public byte[] readStoredBytes(String tempStorageKey) throws IOException {
        Path target = resolveSafePath(tempStorageKey);
        if (!Files.exists(target)) {
            throw new IOException("Temporary import file no longer exists.");
        }
        return Files.readAllBytes(target);
    }

    public void deleteStoredFile(String tempStorageKey) {
        if (tempStorageKey == null || tempStorageKey.isBlank()) {
            return;
        }
        try {
            Path target = resolveSafePath(tempStorageKey);
            Files.deleteIfExists(target);
        } catch (IOException | IllegalArgumentException ignored) {
            // Best-effort cleanup
        }
    }

    public Path resolveSafePath(String storageKey) {
        if (storageKey == null || storageKey.contains("..") || storageKey.contains("/") || storageKey.contains("\\")) {
            throw new IllegalArgumentException("Invalid storage key");
        }
        Path resolved = tempDir.resolve(storageKey).normalize();
        if (!resolved.startsWith(tempDir)) {
            throw new IllegalArgumentException("Path traversal detected");
        }
        return resolved;
    }

    public ImportSourceFormat detectFormatByMagicBytes(byte[] bytes, String filename) {
        // PDF: %PDF-
        if (bytes.length >= 5
                && bytes[0] == '%' && bytes[1] == 'P' && bytes[2] == 'D' && bytes[3] == 'F' && bytes[4] == '-') {
            return ImportSourceFormat.PDF;
        }
        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if (bytes.length >= 8
                && (bytes[0] & 0xFF) == 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G'
                && bytes[4] == 0x0D && bytes[5] == 0x0A && bytes[6] == 0x1A && bytes[7] == 0x0A) {
            return ImportSourceFormat.PNG;
        }
        // JPEG: FF D8 FF
        if (bytes.length >= 3
                && (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8 && (bytes[2] & 0xFF) == 0xFF) {
            return ImportSourceFormat.JPEG;
        }
        // WEBP: RIFF....WEBP
        if (bytes.length >= 12
                && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') {
            return ImportSourceFormat.WEBP;
        }
        // XLSX (ZIP): PK\x03\x04
        if (bytes.length >= 4
                && bytes[0] == 'P' && bytes[1] == 'K' && bytes[2] == 0x03 && bytes[3] == 0x04) {
            return ImportSourceFormat.XLSX;
        }
        // CSV: validate printable UTF-8 text and .csv / text content
        String lower = filename.toLowerCase(Locale.ROOT);
        if ((lower.endsWith(".csv") || lower.endsWith(".txt")) && looksLikeUtf8Text(bytes)) {
            return ImportSourceFormat.CSV;
        }
        throw new ResponseStatusException(
                HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                "Unsupported or corrupted file format. Supported formats: PDF, PNG, JPG/JPEG, WEBP, XLSX, CSV."
        );
    }

    private boolean looksLikeUtf8Text(byte[] bytes) {
        int checkLen = Math.min(bytes.length, 4096);
        int controlChars = 0;
        for (int i = 0; i < checkLen; i++) {
            int b = bytes[i] & 0xFF;
            if (b == 0) {
                return false;
            }
            if (b < 0x20 && b != '\n' && b != '\r' && b != '\t') {
                controlChars++;
            }
        }
        return controlChars == 0 && new String(bytes, 0, checkLen, StandardCharsets.UTF_8).length() > 0;
    }

    public static String sanitizeCsvFormula(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (!trimmed.isEmpty()) {
            char first = trimmed.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
                return "'" + trimmed;
            }
        }
        return trimmed;
    }

    private String sanitizeFilename(String raw) {
        if (raw == null || raw.isBlank()) {
            return "timetable-upload";
        }
        String base = Path.of(raw).getFileName().toString();
        return base.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    private String mimeTypeFor(ImportSourceFormat format) {
        return switch (format) {
            case PDF -> "application/pdf";
            case PNG -> "image/png";
            case JPEG -> "image/jpeg";
            case WEBP -> "image/webp";
            case XLSX -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            case CSV -> "text/csv";
        };
    }

    private String sha256Hex(byte[] bytes) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(bytes));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
