/** Phase 11 Lab 7: Inspecting JVM heap memory metrics via Runtime. */
public class MemoryAllocationAndGarbageCollectionLab {
    public static void main(String[] args) {
        Runtime rt = Runtime.getRuntime();
        long mb = 1024 * 1024;
        System.out.printf("Heap total=%dMB free=%dMB max=%dMB%n",
                rt.totalMemory() / mb, rt.freeMemory() / mb, rt.maxMemory() / mb);
    }
}
