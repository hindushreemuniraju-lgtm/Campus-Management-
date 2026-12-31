import java.util.concurrent.locks.ReentrantLock;

/** Phase 11 Lab 2: Deadlock prevention via consistent lock ordering. */
public class SynchronizationAndDeadlockLab {
    public static void main(String[] args) {
        ReentrantLock lockA = new ReentrantLock();
        ReentrantLock lockB = new ReentrantLock();
        lockA.lock();
        try {
            lockB.lock();
            try {
                System.out.println("Acquired lockA -> lockB in deterministic order without deadlock.");
            } finally {
                lockB.unlock();
            }
        } finally {
            lockA.unlock();
        }
    }
}
