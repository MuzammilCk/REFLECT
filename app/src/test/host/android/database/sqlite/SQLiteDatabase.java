package android.database.sqlite;

import android.database.Cursor;
import android.content.ContentValues;
import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;

// Only the calls used by the synthetic store check. Send bound statements to
// Python's standard-library SQLite using a private pipe, never a device DB.
public class SQLiteDatabase {
    public interface CursorFactory {}
    final Process process;
    final PrintWriter request;
    final BufferedReader response;
    boolean commit;

    SQLiteDatabase(java.nio.file.Path file) {
        try {
            process = new ProcessBuilder("python3", "-I", "-B", "-u", "-c", """
                import base64, sqlite3, sys
                db = sqlite3.connect(sys.argv[1], isolation_level=None)
                def decode(x):
                    return None if x == '-' else base64.b64decode(x).decode()
                def encode(x):
                    return '-' if x is None else base64.b64encode(str(x).encode()).decode()
                for line in sys.stdin:
                    sql, *params = map(decode, line.rstrip('\\n').split('\\t'))
                    try:
                        c = db.execute(sql, params)
                    except sqlite3.Error as error:
                        print(type(error).__name__)
                        continue
                    rows = c.fetchall() if c.description else [(c.rowcount, c.lastrowid)]
                    print(len(rows))
                    for row in rows:
                        print('\\t'.join(map(encode, row)))
                """, file == null ? ":memory:" : file.toString()).redirectError(ProcessBuilder.Redirect.INHERIT).start();
            request = new PrintWriter(process.getOutputStream(), true);
            response = process.inputReader();
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
    void close() {
        request.close();
        try {
            if (process.waitFor() != 0) throw new AssertionError("SQLite host failed");
            response.close();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static String encode(Object v) {
        return v == null ? "-" : Base64.getEncoder().encodeToString(v.toString().getBytes(StandardCharsets.UTF_8));
    }
    synchronized List<String[]> execute(String sql, Collection<?> params) {
        try {
            request.print(encode(sql));
            for (Object p : params) request.print("\t" + encode(p));
            request.println();
            String result = response.readLine();
            if (result == null || result.endsWith("Error")) {
                throw new IllegalStateException("SQLite host: " + result);
            }
            int count = Integer.parseInt(result);
            var rows = new ArrayList<String[]>();
            while (count-- > 0) {
                var row = response.readLine().split("\t", -1);
                for (int i = 0; i < row.length; i++) row[i] = row[i].equals("-") ? null :
                    new String(Base64.getDecoder().decode(row[i]), StandardCharsets.UTF_8);
                rows.add(row);
            }
            return rows;
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    public void execSQL(String sql) { writer(); execute(sql, List.of()); }
    public void beginTransaction() { execSQL("BEGIN"); commit = false; }
    public void setTransactionSuccessful() { commit = true; }
    public void endTransaction() { execSQL(commit ? "COMMIT" : "ROLLBACK"); }

    private void writer() {
        if (!Thread.currentThread().getName().equals("reflect-collector-db")) {
            throw new AssertionError("Unexpected writer thread: " + Thread.currentThread().getName());
        }
    }

    public long insertOrThrow(String table, String unused, ContentValues values) {
        return insertWithOnConflict(table, unused, values, 0);
    }
    public long insertWithOnConflict(String table, String unused, ContentValues values, int conflict) {
        writer();
        String mode = switch (conflict) {
            case 0 -> "";
            case 4 -> " OR IGNORE";
            case 5 -> " OR REPLACE";
            default -> throw new AssertionError("Unsupported conflict mode");
        };
        String sql = "INSERT" + mode + " INTO " + table + "(" + String.join(",", values.keySet()) +
            ") VALUES (" + String.join(",", Collections.nCopies(values.size(), "?")) + ")";
        var change = execute(sql, values.values()).get(0);
        return change[0].equals("0") ? -1 : Long.parseLong(change[1]);
    }
    public int update(String table, ContentValues values, String where, String[] args) {
        writer();
        var params = new ArrayList<>(values.values());
        Collections.addAll(params, args);
        return Integer.parseInt(execute("UPDATE " + table + " SET " + String.join("=?,", values.keySet())
            + "=? WHERE " + where, params).get(0)[0]);
    }

    public Cursor query(String table, String[] columns, String where, String[] args, String group, String having, String order) {
        if (group != null || having != null) throw new AssertionError("Unsupported grouped query");
        return rawQuery("SELECT " + String.join(",", columns) + " FROM " + table +
            (where == null ? "" : " WHERE " + where) + (order == null ? "" : " ORDER BY " + order), args);
    }
    public Cursor rawQuery(String sql, String[] args) {
        var rows = execute(sql, args == null ? List.of() : Arrays.asList(args));
        return new Cursor() {
            int index = -1;
            public boolean moveToFirst() { index = -1; return moveToNext(); }
            public boolean moveToNext() { return ++index < rows.size(); }
            public String getString(int i) { return rows.get(index)[i]; }
            public boolean isNull(int i) { return getString(i) == null; }
            public long getLong(int i) { return Long.parseLong(getString(i)); }
            public int getInt(int i) { return Integer.parseInt(getString(i)); }
        };
    }
}
