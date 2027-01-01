package com.reflect.home

import java.util.UUID

// v1 wire names. CURRENT is a read-only archive key, never a navigation choice.
enum class Space { STROKE, CURRENT }
enum class Kind { APP, SHORTCUT, CONTACT, DOCUMENT, LINK, PLACE, MEDIA, COLLECTION }
enum class Appearance { PAPER, NIGHT, SYSTEM }
enum class Boundary { PRIVATE, HIDDEN, PAUSE }
fun uniqueId(): String = UUID.randomUUID().toString()

data class Ref(
    val kind: Kind,
    val target: String,
    val provider: String = "",
    val profile: Long = 0,
    val action: String = "open",
    val id: String = uniqueId()
) {
    // A manual URL can also represent a place or a playlist. Keep its policy across types.
    val key: String get() = when (kind) {
        Kind.CONTACT -> "person/$profile/" + target.filter { it.isDigit() || it == '+' }
        Kind.APP -> "app/$profile/$target"
        Kind.SHORTCUT -> "shortcut/$profile/$provider/$target"
        Kind.DOCUMENT -> "document/$profile/$target"
        else -> "link/$profile/$target"
    }
    val providerKey get() = "provider/$profile/$provider"
}

// One Activity's last accepted scan. Neither component availability nor access is cached.
// Reuse only public app artwork and raw labels. Ref.key includes profile and component.
internal data class AppResource(val path:String, val modified:Long, val label:String)

internal fun appResource(
    ref:Ref, path:String?, modified:Long, previous:Map<String,AppResource>,
    next:MutableMap<String,AppResource>, publicApp:Boolean, readLabel:()->String?
):String {
    if (!publicApp || ref.kind != Kind.APP || modified <= 0 || path.isNullOrEmpty()) return readLabel() ?: ref.provider
    val key = ref.key
    val old = previous[key]
    val entry = if (old != null && old.path == path && old.modified == modified) old
        else AppResource(path,modified,readLabel() ?: return ref.provider)
    next[key] = entry
    return entry.label
}

data class Item(
    val label: String,
    val refs: List<Ref>,
    val id: String = uniqueId(),
    val defaultId: String? = refs.firstOrNull()?.id,
    val alias: String = "",
    val members: List<String> = emptyList()
) {
    val primary get() = refs.firstOrNull { it.id == defaultId }
    val kind get() = primary?.kind ?: Kind.COLLECTION
}

data class Layout(
    val seats: List<String?> = List(9) { null },
    val left: Boolean = false
) {
    fun put(index: Int, id: String?) = copy(seats = seats.toMutableList().apply { set(index,id) })
    fun swap(a: Int, b: Int) = put(a, seats[b]).put(b, seats[a])
}

private fun appProvider(key:String):String? {
    if (!key.startsWith("app/")) return null
    val parts = key.split('/',limit=4)
    return if (parts.size == 4) "provider/${parts[1]}/${parts[2]}" else null
}

data class Book(
    val items: Map<String, Item> = emptyMap(),
    val layouts: Map<Space, Layout> = emptyMap(),
    val active: Space? = null,
    val appearance: Appearance = Appearance.SYSTEM,
    val policies: Map<String, Set<Boundary>> = emptyMap()
) {
    val layout get() = layouts.getValue(Space.STROKE)
    val refs get() = items.values.flatMap { it.refs }

    fun validate(): Book {
        require(active == null && layouts.isEmpty() || active != null && layouts.containsKey(active))
        require(items.size <= 10000 && policies.size <= 50000)
        layouts.values.forEach { l ->
            require(l.seats.size == 9 && l.seats.all { it == null || it in items })
        }
        val refIds = hashSetOf<String>()
        items.forEach { (id,item) ->
            require(id.isNotBlank() && item.id == id && item.label.isNotBlank())
            require(item.label.length <= 256 && item.alias.length <= 512)
            if (item.refs.isEmpty()) {
                require(item.defaultId == null)
                require(item.members.distinct() == item.members)
                item.members.forEach { require(items.getValue(it).refs.isNotEmpty()) }
            } else {
                require(item.primary != null && item.members.isEmpty() && item.refs.size <= 32)
                item.refs.forEach {
                    require(it.kind != Kind.COLLECTION && it.target.isNotBlank() && it.profile >= 0)
                    require(it.id.isNotEmpty() && refIds.add(it.id))
                }
            }
        }
        return this
    }

    fun save(item: Item) = copy(items = items + (item.id to item))
    fun edit(l: Layout): Book {
        check(active == Space.STROKE)
        return copy(layouts = layouts + (Space.STROKE to l))
    }

    fun startStroke(starter: Layout = Layout()): Book = copy(
        active = Space.STROKE,
        layouts = if (Space.STROKE in layouts) layouts else layouts + (Space.STROKE to starter)
    )

    fun placementCount(id: String, archived: Boolean = false) =
        layouts[if (archived) Space.CURRENT else Space.STROKE]?.seats?.count { it == id } ?: 0

    fun delete(id: String): Book = copy(
        items = (items - id).mapValues { (_,v) -> v.copy(members = v.members - id) },
        layouts = layouts.mapValues { (_,l) -> l.copy(seats = l.seats.map { it?.takeUnless { key -> key == id } }) }
    )

    // v1 stores both the component rule and a provider marker. Derive coverage
    // from direct rules too, including deleted targets and older missing markers.
    private val privateApps by lazy {
        policies.keys.mapNotNullTo(mutableSetOf()) { key ->
            if (Boundary.PRIVATE in policies[key].orEmpty()) appProvider(key) else null
        }
    }
    internal val hasPrivateProviders get() = privateApps.isNotEmpty() ||
        policies.any { (key,rules) -> key.startsWith("provider/") && Boundary.PRIVATE in rules }

    internal fun privateProvider(key:String) =
        key in privateApps || Boundary.PRIVATE in policies[key].orEmpty()

    internal fun widgetAllowed(pkg:String,serial:Long) =
        policies["provider/$serial/$pkg"].isNullOrEmpty() &&
            !privateProvider("provider/$serial/$pkg") && policies.none { (key,rules) ->
            key.startsWith("app/$serial/$pkg/") && Boundary.HIDDEN in rules
        }

    fun restrictions(ref: Ref):Set<Boundary> {
        val flags = policies[ref.key].orEmpty() + policies[ref.providerKey].orEmpty()
        return if (ref.providerKey in privateApps) flags + Boundary.PRIVATE else flags
    }
    fun restricted(item: Item, rule: Boundary) = item.refs.any { rule in restrictions(it) }
    internal fun directlyPrivate(item:Item) =
        item.refs.any { Boundary.PRIVATE in policies[it.key].orEmpty() }

    internal fun orphanRules():Set<String> {
        val used = refs.mapTo(mutableSetOf()) { it.key }
        // A shortcut depending on an app rule is not its owner.
        return policies.keys - used - privateApps
    }

    internal fun forgetOrphan(key:String):Book {
        require(key in orphanRules())
        return changeRules(setOf(key),null,false)
    }

    fun protect(item: Item, rule: Boundary, enabled: Boolean):Book =
        changeRules(item.refs.mapTo(mutableSetOf()) { it.key },rule,enabled)

    private fun changeRules(keys:Set<String>,rule:Boundary?,enabled:Boolean):Book {
        val updated = policies.toMutableMap()
        fun update(key:String,flag:Boundary,on:Boolean) {
            val old = updated[key].orEmpty()
            val flags = if (on) old + flag else old - flag
            if (flags.isEmpty()) updated.remove(key) else updated[key] = flags
        }
        for (key in keys) {
            if (rule == null) updated.remove(key) else update(key,rule,enabled)
        }
        if (rule == Boundary.PRIVATE || rule == null) {
            for (provider in keys.mapNotNull(::appProvider).distinct()) {
                // Preserve an independent legacy marker when forgetting an unrelated rule.
                if (!enabled && keys.none { appProvider(it) == provider &&
                        Boundary.PRIVATE in policies[it].orEmpty() }) continue
                val stillPrivate = updated.any { (key,rules) ->
                    Boundary.PRIVATE in rules && appProvider(key) == provider
                }
                update(provider,Boundary.PRIVATE,stillPrivate)
            }
        }
        return copy(policies = updated)
    }

    // Replacement cannot silently remove privacy or reveal a previously protected target.
    fun replace(old: Item, replacement: Item): Book {
        require(old.id == replacement.id && old.refs.isNotEmpty() && replacement.refs.isNotEmpty())
        return Boundary.entries.filter { restricted(old,it) }
            .fold(save(replacement)) { book,rule -> book.protect(replacement,rule,true) }
    }
}

enum class Exposure { LOCKED, PRIVATE, HIDDEN, VISIBLE }

fun Book.exposure(item: Item, unlockedProfiles: Set<Long>, authenticated: Boolean = false): Exposure = when {
    item.refs.any { (it.kind == Kind.APP || it.kind == Kind.SHORTCUT) && it.profile !in unlockedProfiles } ->
        Exposure.LOCKED
    !authenticated && restricted(item,Boundary.PRIVATE) -> Exposure.PRIVATE
    restricted(item,Boundary.HIDDEN) -> Exposure.HIDDEN
    else -> Exposure.VISIBLE
}

fun Item.matches(query: String) = label.contains(query.trim(), ignoreCase = true) ||
    alias.contains(query.trim(), ignoreCase = true)

// Recovery must remain reachable if Back changes the epoch during a slow write.
fun canShowContent(busy:Boolean, slow:Boolean, failed:Boolean, stored:Boolean, scanned:Boolean,
                   committedHome:Boolean = false) =
    !busy && !slow && !failed && stored && (scanned || committedHome)

// A saved label may be shown before discovery only inside this user's unlocked
// profile. Never carry a work profile, dynamic shortcut or authenticated tree.
internal fun Book.canPreviewHome(previous:Set<Long>, local:Long?):Boolean =
    active == Space.STROKE && local != null && previous == setOf(local) &&
        layout.seats.none { id -> items[id]?.refs?.any { it.kind == Kind.SHORTCUT } == true }

internal fun keyboardTarget(rows:List<Item>, query:String, shown:Item?, firstVisible:Int,
                            composing:Boolean, moving:Boolean):Item? {
    val first = rows.firstOrNull() ?: return null
    return first.takeIf { query.isNotBlank() && it.matches(query) && it === shown &&
        firstVisible == 0 && !composing && !moving }
}

// The same committed book fixes all seat labels, actions and protection rules.
// After discovery keep the preview only if the profile set and every visible
// app's artwork still match. Otherwise replace it with the current projection.
internal fun Book.sameHomeTargets(
    previousProfiles:Set<Long>, profiles:Set<Long>, unchangedIcon:(Ref)->Boolean
):Boolean {
    if (active != Space.STROKE || previousProfiles != profiles) return false
    return layout.seats.all { id ->
        val item = items[id] ?: return@all id == null
        if (exposure(item,profiles) != Exposure.VISIBLE) return@all true
        val ref = item.primary ?: return@all true
        when (ref.kind) {
            Kind.SHORTCUT -> false
            Kind.APP -> restrictions(ref).isEmpty() && unchangedIcon(ref)
            else -> true
        }
    }
}

// Repairing a copied number must preserve the owner's choice of composer vs dialer.
internal fun Item.forReplacement(old:Item?):Item {
    if (kind != Kind.CONTACT || old?.kind != Kind.CONTACT) return this
    val method = old.primary?.action ?: return this
    val chosen = refs.singleOrNull { it.action == method } ?: return this
    return copy(defaultId=chosen.id)
}
