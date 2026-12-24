import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/**
 * Phase 6.1 Learning Lab 2: BufferedImage Grayscale & Threshold Preprocessing.
 */
public class BufferedImagePreprocessingDemo {
    public static void main(String[] args) {
        BufferedImage rgb = new BufferedImage(80, 40, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = rgb.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, 80, 40);
        g.setColor(Color.DARK_GRAY);
        g.drawString("CS301", 10, 24);
        g.dispose();

        BufferedImage gray = new BufferedImage(rgb.getWidth(), rgb.getHeight(), BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D gg = gray.createGraphics();
        gg.drawImage(rgb, 0, 0, null);
        gg.dispose();

        int darkPixels = 0;
        for (int y = 0; y < gray.getHeight(); y++) {
            for (int x = 0; x < gray.getWidth(); x++) {
                if (gray.getRaster().getSample(x, y, 0) < 180) darkPixels++;
            }
        }
        System.out.println("Preprocessed " + gray.getWidth() + "x" + gray.getHeight() + " | InkPixels=" + darkPixels);
    }
}
