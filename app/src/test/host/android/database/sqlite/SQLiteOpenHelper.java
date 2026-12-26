package android.database.sqlite;
public abstract class SQLiteOpenHelper implements AutoCloseable {
    private SQLiteDatabase db;
    public SQLiteOpenHelper(android.content.Context ctx, String name, SQLiteDatabase.CursorFactory f, int version) {}
    public abstract void onCreate(SQLiteDatabase db);
    public synchronized SQLiteDatabase getReadableDatabase() {
        if (db == null) {
            db = new SQLiteDatabase();
            onCreate(db);
        }
        return db;
    }
    public SQLiteDatabase getWritableDatabase() { return getReadableDatabase(); }
    public void close() { if (db != null) db.close(); }
}
