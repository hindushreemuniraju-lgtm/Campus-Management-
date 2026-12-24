import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Phase 9 Java Learning Lab 4:
 * Stream API aggregation excluding ABSENT entries from scored averages.
 */
public class MarksAggregationStreamsLab {
    record Entry(String usn, boolean absent, BigDecimal marks) {}

    public static void main(String[] args) {
        List<Entry> entries = List.of(
                new Entry("1XX26CS001", false, new BigDecimal("26")),
                new Entry("1XX26CS002", true, null),
                new Entry("1XX26CS003", false, new BigDecimal("22"))
        );

        List<BigDecimal> scored = entries.stream()
                .filter(e -> !e.absent() && e.marks() != null)
                .map(Entry::marks)
                .toList();

        BigDecimal avg = scored.stream()
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(scored.size()), 2, RoundingMode.HALF_UP);

        System.out.println("Scored count: " + scored.size() + " | Average: " + avg);
    }
}
