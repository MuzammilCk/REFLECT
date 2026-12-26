package android.database;
public interface Cursor extends java.io.Closeable {
    boolean moveToFirst();
    boolean moveToNext();
    long getLong(int i);
    int getInt(int i);
    String getString(int i);
    boolean isNull(int i);
    default void close() {}
}
