import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Phase 6.1 Learning Lab 3: Regex Slot Extraction, Normalization & Levenshtein Similarity.
 */
public class RegexAndSimilarityMatchingDemo {
    private static final Pattern SLOT = Pattern.compile(
            "^(MON|TUE|WED|THU|FRI|SAT)\\s*\\|\\s*P(\\d+)\\s*\\|\\s*(\\d{2}:\\d{2}-\\d{2}:\\d{2})\\s*\\|\\s*([A-Z0-9]+)"
    );

    public static void main(String[] args) {
        Map<String, String> aliases = Map.of("DSA", "CS302", "JAVA", "CS301");
        List<String> lines = List.of(
                "MON | P1 | 09:00-10:00 | JAVA",
                "TUE | P2 | 10:00-11:00 | CS301"
        );
        for (String line : lines) {
            Matcher m = SLOT.matcher(line);
            if (m.find()) {
                String rawSubj = m.group(4);
                String mapped = aliases.getOrDefault(rawSubj, rawSubj);
                System.out.println(m.group(1) + " P" + m.group(2) + " (" + m.group(3) + ") -> " + mapped
                        + " [dist(CS301)=" + levenshtein(mapped, "CS301") + "]");
            }
        }
    }

    private static int levenshtein(String a, String b) {
        int[] dp = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) dp[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int prev = dp[0];
            dp[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int tmp = dp[j];
                dp[j] = Math.min(Math.min(dp[j] + 1, dp[j - 1] + 1), prev + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
                prev = tmp;
            }
        }
        return dp[b.length()];
    }
}
