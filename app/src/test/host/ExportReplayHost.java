import com.reflect.launcher.CollectorStore;
import com.reflect.launcher.ExportReplayChecksKt;

/** Only the test host's private, in-memory SQLite database. */
public class ExportReplayHost {
    public static void main(String[] args) {
        try (var store = new CollectorStore(new android.content.Context(), null);
             var changed = new CollectorStore(new android.content.Context(), null)) {
            ExportReplayChecksKt.checkExportReplay(store, changed);
        }
    }
}
