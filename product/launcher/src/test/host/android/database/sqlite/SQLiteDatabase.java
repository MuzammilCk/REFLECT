package android.database.sqlite;

import android.database.Cursor;
import java.io.*;
import java.util.*;
import java.nio.file.*;

// Test-only subset for the real Store bytecode. Python's SQLite handles
// transactions, file durability and bound blob values in a disposable DB.
public class SQLiteDatabase {
    public interface CursorFactory {}
    private final Process process;
    private final PrintWriter request;
    private final BufferedReader response;
    private boolean success;
    private static final Path path;
    public final boolean fresh;
    static {
        try {
            path = Files.createTempFile("reflect-fixture", ".db");
            path.toFile().deleteOnExit();
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
    SQLiteDatabase() {
        try {
            fresh = Files.size(path) == 0;
            process = new ProcessBuilder("python3", "-IBu", "-c", """
                import sys,sqlite3,base64
                db = sqlite3.connect(sys.argv[1],isolation_level=None)
                for line in sys.stdin:
                    sql,*args = line.rstrip().split('\\t')
                    if args: args = [int(args[0]),int(args[1]),base64.b64decode(args[2])]
                    try:
                        rows = db.execute(sql,args).fetchall()
                        print(len(rows))
                        for part,revision,data in rows:
                            print(part,revision,base64.b64encode(data).decode())
                    except sqlite3.DatabaseError: print("failed")
                db.close()
                """,path.toString()).redirectError(ProcessBuilder.Redirect.INHERIT).start();
            request = new PrintWriter(process.getOutputStream(),true);
            response = process.inputReader();
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
    void close() throws Exception {
        request.close();
        if (process.waitFor() != 0) throw new AssertionError();
        response.close();
    }
    private List<String[]> execute(String sql) {
        try {
            request.println(sql);
            var result = response.readLine();
            if ("failed".equals(result)) throw new IllegalStateException("SQLite rejected statement");
            int count = Integer.parseInt(result);
            var rows = new ArrayList<String[]>();
            while (count-- > 0) rows.add(response.readLine().split(" "));
            return rows;
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
    public void execSQL(String sql) { execute(sql); }
    public void execSQL(String sql,Object[] parts) {
        execute(sql+"\t"+parts[0]+"\t"+parts[1]+"\t"+Base64.getEncoder().encodeToString((byte[])parts[2]));
    }
    public int delete(String table,String where,String[] args) {
        if (where != null || args != null) throw new AssertionError();
        execSQL("DELETE FROM "+table);
        return 0;
    }
    public Cursor rawQuery(String sql,String[] args) {
        var rows = execute(sql);
        return new Cursor() {
            int pos = -1;
            public boolean moveToNext() { return ++pos < rows.size(); }
            public int getPosition() { return pos; }
            public int getInt(int n) { return Integer.parseInt(rows.get(pos)[n]); }
            public long getLong(int n) { return Long.parseLong(rows.get(pos)[n]); }
            public byte[] getBlob(int n) { return Base64.getDecoder().decode(rows.get(pos)[n]); }
            public void close() {}
        };
    }
    public void beginTransaction() { execSQL("BEGIN"); success = false; }
    public void setTransactionSuccessful() { success = true; }
    public void endTransaction() { execSQL(success ? "COMMIT" : "ROLLBACK"); }
}
