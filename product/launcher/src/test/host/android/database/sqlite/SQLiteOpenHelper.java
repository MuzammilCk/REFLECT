package android.database.sqlite;
import android.content.Context;
import android.database.DatabaseErrorHandler;

public abstract class SQLiteOpenHelper {
    private SQLiteDatabase db;
    public SQLiteOpenHelper(Context c, String name, SQLiteDatabase.CursorFactory f, int version,
                            DatabaseErrorHandler handler) {
        if (!"arc.db".equals(name) || version != 1) throw new AssertionError();
    }
    public abstract void onCreate(SQLiteDatabase db);
    public abstract void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion);
    public SQLiteDatabase getReadableDatabase() { return getWritableDatabase(); }
    public SQLiteDatabase getWritableDatabase() {
        if (db == null) {
            db = new SQLiteDatabase();
            if (db.fresh) onCreate(db);
        }
        return db;
    }
    public void close() throws Exception { db.close(); }
}
