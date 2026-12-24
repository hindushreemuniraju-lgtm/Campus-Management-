import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * Phase 6.1 Learning Lab 1: Safe File Handling, Magic-Byte Validation & Streams.
 */
public class FileHandlingAndStreamsDemo {
    public static void main(String[] args) throws Exception {
        byte[] samplePdfHeader = "%PDF-1.7\nSmartCampus Timetable".getBytes(StandardCharsets.UTF_8);

        try (InputStream in = new ByteArrayInputStream(samplePdfHeader);
             ByteArrayOutputStream buffer = new ByteArrayOutputStream()) {
            byte[] chunk = new byte[1024];
            int read;
            while ((read = in.read(chunk)) != -1) {
                buffer.write(chunk, 0, read);
            }
            byte[] bytes = buffer.toByteArray();
            boolean isPdf = bytes.length >= 5 && bytes[0] == '%' && bytes[1] == 'P' && bytes[2] == 'D' && bytes[3] == 'F';
            String sha256 = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
            System.out.println("Magic-Byte PDF=" + isPdf + " | Bytes=" + bytes.length + " | SHA256=" + sha256.substring(0, 12));
        }
    }
}
