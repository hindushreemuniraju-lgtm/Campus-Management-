import java.io.ByteArrayInputStream;
import java.io.IOException;

/** Phase 11 Lab 6: Deterministic resource cleanup with try-with-resources. */
public class ExceptionAndResourceManagementLab {
    public static void main(String[] args) throws IOException {
        try (var stream = new ByteArrayInputStream(new byte[]{1, 2, 3})) {
            System.out.println("Read bytes safely=" + stream.readAllBytes().length);
        }
    }
}
