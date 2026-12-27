package android.database.sqlite;

import android.content.Context;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public abstract class SQLiteOpenHelper implements AutoCloseable {
    /** Explicit opt-in. Ordinary host contexts still get their own in-memory database. */
    public static final class TemporaryContext extends Context implements AutoCloseable {
        private final Path directory;
        private final Path file;
        public TemporaryContext() throws IOException {
            directory = Files.createTempDirectory(Path.of("app/build"), "recovery-");
            file = directory.resolve("synthetic.db");
        }
        public void close() throws IOException {
            Files.deleteIfExists(file);
            Files.deleteIfExists(directory);
        }
    }

    private final Path file;
    private SQLiteDatabase db;
    public SQLiteOpenHelper(Context ctx, String name, SQLiteDatabase.CursorFactory f, int version) {
        file = ctx instanceof TemporaryContext temp ? temp.file : null;
    }
    public abstract void onCreate(SQLiteDatabase db);
    public synchronized SQLiteDatabase getReadableDatabase() {
        if (db == null) {
            db = new SQLiteDatabase(file);
            if (db.execute("SELECT 1 FROM sqlite_master WHERE type='table'", java.util.List.of()).isEmpty()) {
                onCreate(db);
            }
        }
        return db;
    }
    public SQLiteDatabase getWritableDatabase() { return getReadableDatabase(); }
    public void close() { if (db != null) db.close(); }
}
