package android.database;
public interface Cursor extends java.io.Closeable {
    boolean moveToNext();
    int getPosition();
    int getInt(int column);
    long getLong(int column);
    byte[] getBlob(int column);
}
