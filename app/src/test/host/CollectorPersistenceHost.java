import com.reflect.launcher.CollectorPersistenceChecksKt;
import com.reflect.launcher.CollectorStore;

/** Standalone JVM only. Compile test/host separately from the Android source sets. */
public class CollectorPersistenceHost {
    public static void main(String[] args) {
        try (var store = new CollectorStore(new android.content.Context(), null)) {
            CollectorPersistenceChecksKt.checkCollectorPersistence(store);
            System.out.println("CollectorPersistenceChecks: PASS (host SQLite :memory:, Android substitutes)");
        }
    }
}
