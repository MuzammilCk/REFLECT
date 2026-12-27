import com.reflect.launcher.CatalogueRecoveryChecksKt;
import com.reflect.launcher.CollectorStore;

/** Isolated synthetic store. Uses the same host stand-ins as CollectorPersistenceHost. */
public class CatalogueRecoveryHost {
    public static void main(String[] args) {
        try (var store = new CollectorStore(new android.content.Context(), null)) {
            CatalogueRecoveryChecksKt.checkCatalogueRecoveryPersistence(store);
        }
    }
}
