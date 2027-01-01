import com.reflect.home.*;
import android.content.Context;
import java.util.*;
import kotlin.Unit;

// Synthetic v1 upgrades through the real Store, backed by the disposable host SQLite bridge.
public class StoreChecks {
    private static final Space S = Space.STROKE, C = Space.CURRENT;
    private static void check(boolean condition) {
        if (!condition) throw new AssertionError();
    }
    private static void reject(Runnable operation) {
        try { operation.run(); } catch (IllegalStateException | IllegalArgumentException expected) { return; }
        throw new AssertionError("unexpected success");
    }
    private static Book configured(Book base, Appearance style, Space active, Map<Space,Layout> layouts) {
        return new Book(base.getItems(), layouts, active, style, base.getPolicies());
    }
    private static Item item(String id, Kind kind, String target) {
        var ref = new Ref(kind,target,"fixture",7,"open","ref"+id);
        return new Item(id,List.of(ref),id,ref.getId(),"alias",List.of());
    }
    private static Book library() {
        var app = item("missing",Kind.APP,"fixture/.Missing");
        var doc = item("doc",Kind.DOCUMENT,"content://fixture/file");
        var pin = item("shortcut",Kind.SHORTCUT,"revoked");
        var group = new Item("group",List.of(),"group",null,"",List.of("doc","missing"));
        return new Book().save(app).save(doc).save(pin).save(group)
            .protect(app,Boundary.PRIVATE,true).protect(doc,Boundary.PAUSE,true)
            .protect(pin,Boundary.HIDDEN,true);
    }
    // Seed raw pre-retirement bytes. Production writes must refuse an active legacy layout.
    private static Revision seed(Store s,Book book) {
        byte[] bytes = Codec.INSTANCE.encode(book);
        var db = s.getWritableDatabase();
        db.execSQL("DELETE FROM configuration");
        int block = 128 * 1024;
        for (int pos=0; pos<bytes.length; pos+=block) {
            db.execSQL("INSERT INTO configuration VALUES (?,?,?)",new Object[]{
                pos/block,42,Arrays.copyOfRange(bytes,pos,Math.min(pos+block,bytes.length))});
        }
        var original = s.load();
        check(original.getNumber()==42 && original.getBook().equals(book));
        return original;
    }
    private static Revision upgrade(Store s) {
        return s.openHome(b -> { throw new AssertionError("unexpected external cleanup"); });
    }
    private static void matrix() throws Exception {
        var home = new Layout(new Layout().put(1,"missing").put(7,"group").getSeats(),true);
        var empty = new Layout(new Layout().getSeats(),true);
        var archive = new Layout().put(1,"doc").put(2,"shortcut").put(6,"group");
        var s = new Store(new Context());
        int transitions=0, cases=0;
        for (var style:Appearance.values()) {
            var lib = configured(library(),style,null,Map.of());
            var both = Map.of(S,home,C,archive);
            for (var b:List.of(configured(new Book(),style,null,Map.of()),lib,
                    configured(lib,style,C,Map.of(C,new Layout())),
                    configured(lib,style,C,Map.of(C,archive)),
                    configured(lib,style,S,Map.of(S,home)),
                    configured(lib,style,S,both),configured(lib,style,C,both),
                    configured(lib,style,C,Map.of(S,empty,C,archive)))) {
                var original = seed(s,b);
                boolean moving = b.getActive()==C;
                var result = moving ? upgrade(s) : s.openHome(stable -> {
                    check(stable.equals(b)); return Unit.INSTANCE;
                });
                if (moving) transitions++;
                cases++;
                check(result.getNumber()==(moving?43:42) && !result.getPendingRetirement());
                Book after = result.getHome();
                check(after.getActive()==(moving?S:b.getActive()));
                check(after.getItems().equals(b.getItems()) && after.getPolicies().equals(b.getPolicies()));
                check(after.getAppearance()==style && after.getRefs().equals(b.getRefs()));
                check(Objects.equals(after.getLayouts().get(C),b.getLayouts().get(C)));
                check(Objects.equals(after.getLayouts().get(S),
                    b.getLayouts().getOrDefault(S,moving?new Layout():null)));
                if (!moving) check(original.equals(result));
                s.close();
                s = new Store(new Context());
                check(s.openHome(stable -> Unit.INSTANCE).equals(result));
                check(s.load().equals(result));
            }
        }
        s.close();
        check(cases==24 && transitions==12);
        System.out.println("PASS · 24 v1 cases, 12 transitions, policy, placements, no upgrade cleanup, restart");
    }
    private static void interruptions() throws Exception {
        Store s = new Store(new Context());
        Book both = configured(library(),Appearance.NIGHT,C,
            Map.of(C,new Layout().put(1,"doc"),S,new Layout().put(0,"group")));
        for (int i=0; i<5; i++) both=both.save(item("large"+i,Kind.LINK,"x".repeat(40000)));
        var old = seed(s,both);
        reject(() -> s.commit(old,old.getBook()));
        var db = s.getWritableDatabase();
        db.execSQL("CREATE TRIGGER injected BEFORE INSERT ON configuration WHEN NEW.part=1 BEGIN SELECT RAISE(ABORT,'fixture'); END");
        var failed = upgrade(s);
        check(failed.equals(old) && failed.getPendingRetirement());
        check(failed.getHome().getActive()==S && failed.getHome().getLayout().equals(both.getLayouts().get(S)));
        check(failed.getHome().getPolicies().equals(both.getPolicies()));
        check(s.load().equals(old));
        db.execSQL("DROP TRIGGER injected");
        s.close();
        var reopened = new Store(new Context());
        check(reopened.load().equals(old));
        var committed = upgrade(reopened);
        var book = committed.getHome();
        check(committed.getNumber()==43 && book.getActive()==S);
        var changed = reopened.commit(committed,book.edit(book.getLayout().swap(0,4))
            .protect(book.getItems().get("doc"),Boundary.HIDDEN,true));
        reject(() -> reopened.commit(old,old.getHome()));
        check(reopened.load().equals(changed));
        check(changed.getHome().getLayouts().get(C).equals(both.getLayouts().get(C)));
        reject(() -> reopened.commit(changed,configured(changed.getHome(),Appearance.NIGHT,S,Map.of(S,new Layout()))));
        var deleted = reopened.commit(changed,changed.getHome().delete("doc")).getHome();
        check(deleted.placementCount("doc",true)==0 && deleted.getPolicies().equals(changed.getHome().getPolicies()));
        check(deleted.getItems().get("group").getMembers().equals(List.of("missing")));
        reopened.getWritableDatabase().execSQL("DELETE FROM configuration WHERE part=0");
        reject(() -> upgrade(reopened));
        reopened.close();
        System.out.println("PASS · multi-part rollback, retry, stale write, archive guard, global deletion and lost part");
    }
    private static void capacity() throws Exception {
        var s = new Store(new Context());
        Book full = configured(library(),Appearance.PAPER,C,Map.of(C,new Layout().put(3,"doc")));
        for (int i=0;i<128;i++) full=full.save(item("b"+i,Kind.LINK,"x".repeat(65000)));
        full=full.save(item("tail",Kind.LINK,"x".repeat(20000)));
        int total = 8*1024*1024+32;
        int n = total-Codec.INSTANCE.encode(full.save(item("last",Kind.LINK,"x"))).length+1;
        full=full.save(item("last",Kind.LINK,"x".repeat(n)));
        check(Codec.INSTANCE.encode(full).length==total);
        var original = seed(s,full);
        var pending = upgrade(s);
        check(pending.getPendingRetirement() && pending.equals(original));
        check(pending.getHome().getActive()==S && pending.getHome().getLayout().equals(new Layout()));
        check(pending.getHome().getItems().equals(full.getItems()));
        s.close();
        var again = new Store(new Context());
        check(again.load().equals(original));
        // Simulate a later explicit shortening of a saved item, without rewriting the archive.
        var saved = again.commit(pending,pending.getHome().save(item("last",Kind.LINK,"short")));
        check(!saved.getPendingRetirement() && saved.getBook().getActive()==S);
        check(saved.getBook().getLayouts().get(C).equals(full.getLayouts().get(C)));
        check(again.load().equals(saved));
        again.close();
        System.out.println("PASS · exact 8 MiB fallback, original retained and later fitting save");
    }
    public static void main(String[] args) throws Exception {
        matrix();
        interruptions();
        capacity();
    }
}
