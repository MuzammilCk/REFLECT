import com.reflect.home.*;
import android.content.Context;
import java.util.*;

public class StoreChecks {
    private static void reject(Runnable operation) {
        try { operation.run(); } catch (IllegalStateException expected) { return; }
        throw new AssertionError("unexpected success");
    }
    public static void main(String[] args) throws Exception {
        Store store = new Store(new Context());
        Revision zero = store.load();
        Book first = zero.getBook().enter(Space.STROKE, new Layout());
        Revision one = store.commit(zero,first);
        reject(() -> store.commit(zero,new Book()));
        Book large = first.enter(Space.CURRENT,new Layout());
        for (int i=0; i<650; i++) {
            var id = "fixture"+i;
            var ref = new Ref(Kind.LINK,"https://example.invalid/"+i,"",0,"open",id);
            large = large.save(new Item("test"+i,List.of(ref),id,id,"x".repeat(240),List.of()));
        }
        Book next = large.edit(large.getLayout().put(3,"fixture0"));
        var db = store.getWritableDatabase();
        db.execSQL("CREATE TRIGGER injected BEFORE INSERT ON configuration WHEN NEW.part=1 BEGIN SELECT RAISE(ABORT,'fixture'); END");
        reject(() -> store.commit(one,next));
        if (!one.equals(store.load())) throw new AssertionError("rollback lost old layout");
        db.execSQL("DROP TRIGGER injected");
        Revision both = store.commit(one,next);
        store.close();
        var reopened = new Store(new Context());
        if (!both.equals(reopened.load())) throw new AssertionError("reload changed data");
        reopened.getWritableDatabase().execSQL("DELETE FROM configuration WHERE part=0");
        reject(reopened::load);
        reopened.close();
        System.out.println("PASS · Store with host SQLite, multi-row rollback, stale revision, reopen and lost row");
    }
}
