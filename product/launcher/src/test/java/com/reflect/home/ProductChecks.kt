package com.reflect.home

import java.nio.file.Files
import java.security.MessageDigest

private fun rejected(block:()->Unit) = check(runCatching(block).isFailure)
private fun roundTrip(book:Book) = Codec.decode(Codec.encode(book)).also { check(it == book) }

private fun layouts() {
    val app = Item("Camera",listOf(Ref(Kind.APP,"camera/camera.Lens","camera",7)),alias="Lens")
    val pdf = Item("Reading",listOf(Ref(Kind.DOCUMENT,"content://test/document/id")))
    val collection = Item("Weekend",emptyList(),members=listOf(pdf.id))
    val initial = Book().save(app).save(pdf).save(collection).startStroke()
    val stroke = initial.edit(Layout(left = true).put(0,pdf.id).put(1,collection.id).put(7,app.id))
    val archive = Layout().put(7,pdf.id).put(0,app.id)
    val legacy = roundTrip(stroke.copy(active = Space.CURRENT, layouts = stroke.layouts + (Space.CURRENT to archive)))
    rejected { legacy.edit(Layout()) }
    check(!legacy.sameHomeTargets(emptySet(),emptySet()) { true })
    val back = roundTrip(legacy.startStroke().copy(appearance=Appearance.NIGHT))
    check(back.layout == stroke.layout && back.layouts[Space.CURRENT] == archive)
    check(back.placementCount(pdf.id)==1 && back.placementCount(pdf.id,true)==1 && app.matches("LenS"))
    val rename = roundTrip(back.save(pdf.copy(label="Story")))
    check(rename.items.getValue(collection.id).members.single()==pdf.id)
    check(rename.items[archive.seats[7]]?.label=="Story")
    val remove = roundTrip(rename.edit(rename.layout.put(0,null)))
    check(pdf.id in remove.items && remove.placementCount(pdf.id)==0 && remove.layouts[Space.CURRENT]==archive)
    check(roundTrip(remove.delete(collection.id)).items.containsKey(pdf.id))
    val deleted = roundTrip(rename.delete(pdf.id))
    check(deleted.items.getValue(collection.id).members.isEmpty())
    check(deleted.placementCount(pdf.id)==0 && deleted.placementCount(pdf.id,true)==0)
    check(deleted.layout.seats[7] == app.id)
    rejected { roundTrip(rename.edit(rename.layout.put(2,"missing"))) }
    rejected { roundTrip(rename.save(collection.copy(members=listOf(collection.id)))) }
    rejected { roundTrip(rename.save(app.copy(defaultId="missing"))) }
    rejected { roundTrip(rename.save(app.copy(id="duplicate ref"))) }
    val bytes = Codec.encode(rename)
    rejected { Codec.decode(bytes.copyOf(bytes.size-1)) }
    bytes[40] = (bytes[40].toInt() xor 1).toByte()
    rejected { Codec.decode(bytes) }
    val future = Codec.encode(rename).drop(32).toByteArray()
    future[3] = 42
    rejected { Codec.decode(MessageDigest.getInstance("SHA-256").digest(future)+future) }
    val many = (1..1500).map { Item("Item $it",listOf(Ref(Kind.LINK,"https://example.invalid/$it"))) }
    roundTrip(Book(items=many.associateBy { it.id }))
    println("PASS · configuration, STROKE and archived placements, membership, editing, invalid data and restart")
}

private fun privacy() {
    val ref = Ref(Kind.APP,"a/a.Main","a",7)
    val a = Item("A",listOf(ref))
    val b = Item("B",listOf(ref.copy(id=uniqueId())))
    val other = Item("Other",listOf(ref.copy(profile=9,id=uniqueId())))
    val shortcut = Item("Action",listOf(Ref(Kind.SHORTCUT,"go","a",7)))
    val profiles = setOf(7L,9L)
    val first = roundTrip(Book().save(a).save(b).protect(a,Boundary.PRIVATE,true))
    check(first.exposure(b,profiles)==Exposure.PRIVATE)
    check(first.exposure(b,emptySet(),true)==Exposure.LOCKED)
    check(first.exposure(other,profiles)==Exposure.VISIBLE)
    check(first.exposure(shortcut,profiles)==Exposure.PRIVATE)
    check(first.exposure(shortcut,profiles,true)==Exposure.VISIBLE)
    val alternate = Item("Alternate",listOf(Ref(Kind.APP,"b/b.Main","b",7),ref))
    check(first.exposure(alternate,profiles)==Exposure.PRIVATE)
    check(first.delete(a.id).exposure(b,profiles)==Exposure.PRIVATE)
    val replacement = a.copy(refs=other.refs,defaultId=other.defaultId)
    check(first.replace(a,replacement).exposure(other,profiles)==Exposure.PRIVATE)
    val hidden = first.protect(a,Boundary.PRIVATE,false).protect(a,Boundary.HIDDEN,true)
    check(hidden.exposure(b,profiles)==Exposure.HIDDEN)
    check(hidden.exposure(other,profiles)==Exposure.VISIBLE)
    val site = Ref(Kind.LINK,"https://example.invalid/")
    val policy = Book().protect(Item("Site",listOf(site)),Boundary.PRIVATE,true)
    check(policy.exposure(Item("Play",listOf(site.copy(kind=Kind.MEDIA))),profiles)==Exposure.PRIVATE)
    println("PASS · privacy, aliases, profile separation and secondary actions")
}

private fun actions() {
    for (kind in listOf(Kind.LINK,Kind.MEDIA,Kind.PLACE)) {
        check(safeLink("HTTPS://EXAMPLE.INVALID:443",kind)=="https://example.invalid/")
        for (url in listOf("file:///tmp","javascript:bad","intent:bad","https://name@a.test",
            "https://a.test/%00","https://a.test:65536/","http://a.test","https://a.test/\ntext",
            "https://a.test/\u202Etest","https://127.0.0.1/"))
            check(safeLink(url,kind)==null)
    }
    check(safeLink("geo:0,0",Kind.PLACE)=="geo:0,0")
    check(safeLink("geo:91,0",Kind.PLACE)==null && safeLink("geo:0,0",Kind.MEDIA)==null)
    check(recipient("+1 (555) 010-0")=="+15550100")
    for (number in listOf("*123#","555;1","555,456","555?body=test","", "1+3"))
        check(recipient(number)==null)
    println("PASS · restricted link and recipient parsing")
}

private fun widgetChecks() {
    val dir = Files.createTempDirectory("reflect-synthetic").toFile()
    try {
        val state = WidgetState(dir)
        val key = WidgetKey("provider","Widget",3)
        val released = mutableListOf<Int>()
        val existing = intArrayOf(1,2)
        check(state.reconcile(existing,null,released::add)==WidgetInventory(emptyList(),true))
        var allocated = false
        rejected { state.reserve(key,existing) { allocated=true; 3 } }
        check(!allocated && released.isEmpty() && !dir.resolve("widgets").exists())
        val slot = state.reserve(key,intArrayOf()) { 1 }
        rejected { state.reserve(key,intArrayOf(1)) { 1 } }
        check(state.reconcile(existing,slot,released::add)==WidgetInventory(listOf(slot),true))
        check(released.isEmpty() && state.reconcile(intArrayOf(1),slot,released::add)==WidgetInventory(listOf(slot),false))
        val saved = slot.copy(pending=false)
        state.change(slot,saved)
        rejected { state.change(slot,saved) }
        val resized = saved.copy(width=120,height=240)
        state.change(saved,resized)
        val pending = state.reserve(key,intArrayOf(1)) { 3 }
        val before = dir.resolve("widgets").readBytes()
        val uncertain = state.reconcile(intArrayOf(1,2,3),null,released::add)
        check(uncertain.uncertain && uncertain.slots.filterNot { it.pending }==listOf(resized))
        check(state.reconcile(intArrayOf(1),null,released::add).slots==listOf(resized,pending))
        check(released.isEmpty() && before.contentEquals(dir.resolve("widgets").readBytes()))
        rejected { state.reconcile(intArrayOf(1,3),null) { error("release failed") } }
        check(WidgetState(dir).reconcile(intArrayOf(3),null,released::add).slots==listOf(resized))
        check(released==listOf(3))
        state.change(resized,resized.copy(pending=true))
        check(state.reconcile(intArrayOf(1),null,released::add).slots.isEmpty())
        check(released==listOf(3,1))
        check(state.reconcile(existing,null,released::add)==WidgetInventory(emptyList(),true))
        dir.resolve("widgets").writeBytes(byteArrayOf(0,0,0,9))
        rejected { state.reconcile(existing,null,released::add) }
        check(released==listOf(3,1))
    } finally {
        dir.resolve("widgets").delete()
        dir.resolve("widgets.new").delete()
        dir.delete()
    }
    println("PASS · widget allocation, interruption, stale write, missing provider, resize and recovery")
}

private fun appResources() {
    val app = Ref(Kind.APP,"tools/tools.Main","tools",2)
    var reads = 0
    val first = mutableMapOf<String,AppResource>()
    check(appResource(app,"A",1,emptyMap(),first,true) { reads++; "Tools" } == "Tools")
    val next = mutableMapOf<String,AppResource>()
    check(appResource(app.copy(id=uniqueId()),"A",1,first,next,true) { error("reread") } == "Tools")
    check(next[app.key] === first[app.key] && reads == 1)
    for (other in listOf(app.copy(profile=3),app.copy(target="tools/tools.Other"))) {
        check(appResource(other,"A",1,first,next,true) { "Other" } == "Other")
    }
    for ((path,modified) in listOf("B" to 1L,"A" to 2L)) {
        check(appResource(app,path,modified,first,next,true) { "Updated" } == "Updated")
        check(next[app.key] !== first[app.key])
    }
    val excluded = mutableMapOf<String,AppResource>()
    check(appResource(app,"A",1,first,excluded,false) { "Restricted" } == "Restricted")
    check(appResource(app.copy(kind=Kind.SHORTCUT),"A",1,first,excluded,true) { "Shortcut" } == "Shortcut")
    check(appResource(app,"B",2,first,excluded,true) { null } == app.provider)
    check(appResource(app,"A",0,first,excluded,true) { "Unstamped" } == "Unstamped")
    check(excluded.isEmpty())
    println("PASS · app resource reuse, profile, component, updates, restrictions and failed lookup")
}

private fun resumeAndRepair() {
    val app = Ref(Kind.APP,"a/a.Main","a",2)
    val item = Item("A", listOf(app))
    val book = Book().save(item).startStroke(Layout().put(1,item.id))
    val profiles = setOf(2L)
    check(book.sameHomeTargets(profiles,profiles) { it == app })
    check(!book.sameHomeTargets(profiles,profiles) { false })
    check(!book.sameHomeTargets(profiles,emptySet()) { true })
    check(!book.sameHomeTargets(emptySet(),profiles) { true })
    val masked = book.protect(item,Boundary.PRIVATE,true)
    check(masked.sameHomeTargets(profiles,profiles) { error("read private icon") })
    check(!book.protect(item,Boundary.PAUSE,true).sameHomeTargets(profiles,profiles) { true })
    val shortcut = app.copy(kind=Kind.SHORTCUT)
    check(!book.save(item.copy(refs=listOf(shortcut))).sameHomeTargets(profiles,profiles) { true })
    fun person(number:String):Item {
        val dial = Ref(Kind.CONTACT,number,action="dial")
        return Item("Example",listOf(dial,dial.copy(action="message",id=uniqueId())))
    }
    val before = person("100")
    val message = before.copy(defaultId=before.refs.last().id)
    val updated = person("200")
    check(updated.forReplacement(null).primary?.action == "dial")
    check(updated.forReplacement(before).primary?.action == "dial")
    val repaired = updated.forReplacement(message)
    check(repaired.primary == updated.refs.last())
    check(roundTrip(Book().save(message).replace(message,repaired.copy(id=message.id)))
        .items.getValue(message.id).primary == updated.refs.last())
    println("PASS · warm Home eligibility, locked profile, private seat and contact action repair")
}

private fun lockTaps() {
    val taps = LockTap(12,300)
    fun first() {
        taps.cancel()
        taps.down(0,10f,10f)
        check(!taps.up(70,10f,10f))
    }
    first()
    taps.down(170,11f,11f)
    check(taps.up(220,10f,11f))
    check(!taps.up(230,10f,11f))
    for (delay in listOf(71L,400L)) {
        first()
        taps.down(delay,10f,10f)
        check(!taps.up(delay+45,10f,10f))
    }
    first()
    taps.down(150,10f,10f)
    taps.cancel()
    check(!taps.up(200,10f,10f))
    first()
    taps.down(150,10f,10f)
    taps.move(10f,99f)
    check(!taps.up(200,10f,10f))
    first()
    taps.down(150,10f,10f)
    check(!taps.up(480,10f,10f))
    first()
    taps.down(150,50f,10f)
    check(!taps.up(200,50f,10f))
    println("PASS · clock double tap, cancellation, movement, timing and duplicate suppression")
}

private fun earlyHomeAndKeyboard() {
    val item = Item("Example",listOf(Ref(Kind.APP,"test/.Main","test",7)),alias="Alias")
    val book = Book().save(item).startStroke(Layout().put(1,item.id))
    check(book.canPreviewHome(setOf(7L),7L))
    check(!book.canPreviewHome(setOf(7L,8L),7L))
    check(!book.canPreviewHome(setOf(7L),null))
    check(!book.canPreviewHome(setOf(7L),8L))
    check(!book.save(item.copy(refs=listOf(item.primary!!.copy(kind=Kind.SHORTCUT))))
        .canPreviewHome(setOf(7L),7L))
    check(book.protect(item,Boundary.PRIVATE,true).exposure(item,setOf(7L))==Exposure.PRIVATE)
    check(book.exposure(item,emptySet())==Exposure.LOCKED)
    check(canShowContent(false,false,false,true,false,true))
    check(!canShowContent(false,false,false,false,false,true))
    check(!canShowContent(true,false,false,true,false,true))
    check(!canShowContent(false,true,false,true,false,true))
    check(!canShowContent(false,false,true,true,false,true))
    fun hit(q:String,shown:Item?=item,first:Int=0,ime:Boolean=false,moving:Boolean=false) =
        keyboardTarget(listOf(item),q,shown,first,ime,moving)
    check(hit("exa")===item && hit("ALIAS")===item)
    check(hit(" ")==null && hit("zzz")==null && hit("ex",null)==null && hit("ex",item.copy())==null)
    check(hit("ex",first=1)==null && hit("ex",ime=true)==null && hit("ex",moving=true)==null)
    check(keyboardTarget(emptyList(),"ex",item,0,false,false)==null)
    println("PASS · masked Home readiness, local profile and keyboard selection guards")
}

private fun sharedProvider() {
    val a = Item("One",listOf(Ref(Kind.APP,"pkg/pkg.One","pkg",7)))
    val b = Item("Two",listOf(Ref(Kind.APP,"pkg/pkg.Two","pkg",7)))
    val shortcut = Item("Shortcut",listOf(Ref(Kind.SHORTCUT,"id","pkg",7)))
    val profile = setOf(7L)
    val base = Book().save(a).save(b).save(shortcut)
    val both = roundTrip(base.protect(a,Boundary.PRIVATE,true).protect(b,Boundary.PRIVATE,true))
    val key = a.primary!!.providerKey
    for ((first,last) in listOf(a to b,b to a)) {
        val one = roundTrip(both.protect(first,Boundary.PRIVATE,false))
        check(!one.directlyPrivate(first) && one.directlyPrivate(last))
        for (item in listOf(a,b,shortcut)) check(one.exposure(item,profile)==Exposure.PRIVATE)
        check(!one.widgetAllowed("pkg",7) && one.widgetAllowed("pkg",8))
        check(key !in one.orphanRules())
        check(one.protect(last,Boundary.PRIVATE,false)==base)
        val orphan = one.delete(last.id)
        val removed = last.primary!!.key
        check(orphan.orphanRules()==setOf(removed))
        rejected { orphan.forgetOrphan(key) }
        check(roundTrip(orphan.forgetOrphan(removed))==base.delete(last.id))
    }
    val missing = roundTrip(both.copy(policies=both.policies-key))
    check(missing.privateProvider(key) && missing.hasPrivateProviders && !missing.widgetAllowed("pkg",7))
    check(missing.exposure(shortcut,profile)==Exposure.PRIVATE)
    val legacy = base.copy(policies=mapOf(key to setOf(Boundary.PRIVATE)))
    check(legacy.orphanRules()==setOf(key) && legacy.forgetOrphan(key)==base)
    val individual = base.protect(shortcut,Boundary.PRIVATE,true)
    check(individual.widgetAllowed("pkg",7) && individual.exposure(a,profile)==Exposure.VISIBLE)
    check(individual.exposure(shortcut,profile)==Exposure.PRIVATE)
    check(!base.protect(a,Boundary.HIDDEN,true).widgetAllowed("pkg",7))
    println("PASS · shared app privacy, missing and orphaned markers, explicit removal and widgets")
}

private fun accessAndLock() {
    val auth = PrivateAccess()
    check(auth.begin(1001) && !auth.begin(1002))
    auth.cancel(keepRequest=true)
    check(!auth.result(1002,true) && auth.result(1001,true))
    auth.resume()
    check(!auth.consume(false,true) && auth.consume(true,true) && !auth.consume(true,true))
    check(auth.begin(1002) && auth.result(1002,false) && !auth.consume(true,true))
    check(auth.begin(1003) && auth.result(1003,true) && !auth.consume(true,false))
    check(!auth.consume(true,true))
    check(auth.begin(1006))
    auth.resume()
    check(!auth.result(1006,true))
    check(auth.begin(1004))
    auth.cancel()
    check(!auth.result(1004,true) && auth.begin(1005) && auth.result(1005,true))
    auth.cancel(keepRequest=true)
    check(!auth.consume(true,true))
    for (revealed in listOf(false,true)) for (widgets in listOf(false,true))
        check(needsSecureSurface(revealed,widgets) == (revealed || widgets))
    check(!securePanel(true,false) && securePanel(true,true))
    check(securePanel(false,false) && securePanel(false,true))
    val conn = LockConnection<Any>()
    val a = Any()
    val b = Any()
    check(!conn.request { error("Disconnected") })
    conn.attach(a)
    check(!conn.request { false })
    conn.attach(b)
    conn.detach(a)
    check(conn.connected && conn.request { it === b })
    conn.detach(b)
    check(!conn.connected && !conn.request { error("Detached") })
    println("PASS · credential continuation, lockout, interruption, protected surfaces and service reconnect")
}

fun main() {
    sharedProvider()
    accessAndLock()
    earlyHomeAndKeyboard()
    lockTaps()
    resumeAndRepair()
    appResources()
    check(canShowContent(false,false,false,true,true))
    for (slow in listOf(true,false)) check(!canShowContent(true,slow,false,true,true))
    check(!canShowContent(false,false,true,true,true))
    check(!canShowContent(false,true,false,true,true))
    layouts()
    privacy()
    actions()
    widgetChecks()
    geometryChecks()
    println("PASS · 6000 synthetic layouts across scale, size, hand and content")
}
