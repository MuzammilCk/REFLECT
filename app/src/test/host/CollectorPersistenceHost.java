import com.reflect.launcher.CollectorPersistenceChecksKt;
import com.reflect.launcher.PersistenceRecoveryChecksKt;
import com.reflect.launcher.CollectorStore;
import android.content.Context;
import android.database.sqlite.SQLiteOpenHelper.TemporaryContext;

/** Standalone JVM only. Compile test/host separately from the Android source sets. */
public class CollectorPersistenceHost {
    public static void main(String[] args) throws Exception {
        try (var store = new CollectorStore(new Context(), null)) {
            PersistenceRecoveryChecksKt.checkPersistedOrdering(store);
        }
        try (var store = new CollectorStore(new Context(), null)) {
            PersistenceRecoveryChecksKt.checkCoverageAndRollback(store);
        }
        try (var store = new CollectorStore(new Context(), null)) {
            PersistenceRecoveryChecksKt.checkBackwardsQuery(store);
        }
        try (var temp = new TemporaryContext()) {
            try (var store = new CollectorStore(temp, null)) {
                PersistenceRecoveryChecksKt.checkInterruptedReconciliation(store);
            }
            try (var store = new CollectorStore(temp, null)) {
                PersistenceRecoveryChecksKt.checkRecoveredReconciliation(store);
            }
        }
        try (var store = new CollectorStore(new Context(), null)) {
            store.querySummaryCounts();
            CollectorPersistenceChecksKt.checkCollectorPersistence(store);
        }
        System.out.println("CollectorPersistenceChecks: PASS (host SQLite, Android substitutes)");
    }
}
