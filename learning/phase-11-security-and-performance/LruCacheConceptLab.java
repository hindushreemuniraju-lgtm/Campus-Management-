import java.util.LinkedHashMap;
import java.util.Map;

/** Phase 11 Lab 9: Bounded LRU cache using LinkedHashMap(accessOrder=true). */
public class LruCacheConceptLab {
    public static void main(String[] args) {
        int capacity = 2;
        Map<String, String> cache = new LinkedHashMap<>(capacity, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
                return size() > capacity;
            }
        };
        cache.put("CS301", "Java");
        cache.put("CS302", "DSA");
        cache.get("CS301");
        cache.put("CS303", "OS");
        System.out.println("Bounded LRU keys=" + cache.keySet());
    }
}
