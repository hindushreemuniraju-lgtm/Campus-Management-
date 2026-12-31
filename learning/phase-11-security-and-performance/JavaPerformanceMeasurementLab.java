/** Phase 11 Lab 8: High-precision latency measurement with System.nanoTime(). */
public class JavaPerformanceMeasurementLab {
    public static void main(String[] args) {
        long start = System.nanoTime();
        long sum = 0;
        for (int i = 0; i < 100_000; i++) sum += i;
        long elapsedUs = (System.nanoTime() - start) / 1_000;
        System.out.println("Sum=" + sum + " elapsed=" + elapsedUs + "us");
    }
}
