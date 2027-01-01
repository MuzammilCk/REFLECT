package com.reflect.home

import android.app.KeyguardManager

private var nextChallenge = 1000

fun HomeActivity.authenticate() {
    if (!readyForInput() || authenticated || failed || revision == null) return
    val keyguard = getSystemService(KeyguardManager::class.java)
    @Suppress("DEPRECATION")
    val request = runCatching {
        if (packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_SECURE_LOCK_SCREEN) &&
            keyguard.isDeviceSecure && !keyguard.isDeviceLocked)
            keyguard.createConfirmDeviceCredentialIntent("REFLECT","Manage private items") else null
    }.getOrNull()
    if (request == null) {
        message("Unlock your device and check its screen lock in Settings.")
        return
    }
    if (page == Page.WIDGETS) go(Page.HOME)
    val code = nextChallenge
    if (!privateAccess.begin(code)) return
    nextChallenge = if (code == 65534) 1000 else code + 1
    if (!external(request,code)) privateAccess.cancel()
}

fun HomeActivity.concealed(item:Item,seat:Int?=null) {
    when (exposure(item)) {
        Exposure.LOCKED -> panel("Profile unavailable") {
            note("Unlock the profile and refresh, or free this seat. No app or saved object will be deleted.")
            option("Refresh") { reload(refreshResources = true) }
            if (seat != null) option("Remove placement") {
                if (book.restricted(item,Boundary.PRIVATE) && !authenticated) authenticate()
                else panel("Free seat ${seat+1}?") {
                    option("Remove this placement",true) { remove(seat) }
                }
            }
        }
        Exposure.PRIVATE -> authenticate()
        Exposure.HIDDEN -> manage()
        Exposure.VISIBLE -> Unit
    }
}

fun HomeActivity.manage() {
    panel("Hidden and private") {
        note("Hide removes items from ordinary views. Private masks them inside REFLECT. Unlocking reveals all private items for this visit until you lock them or leave. Storage is local and not separately encrypted.")
        if (!authenticated) option("Unlock private items",true) { authenticate() }
        val restricted = book.items.values.filter { item ->
            exposure(item) !in setOf(Exposure.LOCKED,Exposure.PRIVATE) &&
                (book.restricted(item,Boundary.HIDDEN) || book.restricted(item,Boundary.PRIVATE))
        }
        restricted.sortedByDescending { book.directlyPrivate(it) }.forEach { item ->
            val source = if (book.restricted(item,Boundary.PRIVATE) && !book.directlyPrivate(item))
                " · protected by app" else ""
            option(item.label + source) { privacy(item) }
        }
        if (authenticated) {
            option("Lock now") { authenticated=false; go(Page.HOME); reload() }
            // Unreachable policy records must still be removable after deletion or repair.
            val orphaned = book.orphanRules()
            if (orphaned.isNotEmpty()) option("Review rules for removed items") {
                panel("Rules for removed items") {
                    note("Removing a rule can make the item foreground if you add it again.")
                    orphaned.forEach { key ->
                        option("Forget · $key") {
                            if (authenticated && key in book.orphanRules()) save(book.forgetOrphan(key))
                        }
                    }
                }
            }
        }
    }
}

fun HomeActivity.privacy(item:Item) {
    if (exposure(item) in setOf(Exposure.PRIVATE,Exposure.LOCKED)) { concealed(item); return }
    panel(item.label) {
        note("These rules follow the target across saved copies. Private app rules mask all activities and shortcuts of that app in this profile. Private or hidden apps also hide their widgets. Other objects protect only their targets, not the provider or its widgets.")
        for ((rule,label) in listOf(
            Boundary.PRIVATE to "Private",Boundary.HIDDEN to "Hide",Boundary.PAUSE to "Pause before opening"
        )) {
            val enabled = book.restricted(item,rule)
            if (rule == Boundary.PRIVATE && enabled && !book.directlyPrivate(item)) {
                note("Protected by another app rule. Turn off Private on the source app or review rules for removed items.")
                option("Review private items") { manage() }
                continue
            }
            val title = if (rule == Boundary.PRIVATE && enabled) "Turn off Private for this target"
                else "$label · " + if (enabled) "On" else "Off"
            option(title) {
                if (rule == Boundary.PRIVATE && !getSystemService(KeyguardManager::class.java).isDeviceSecure)
                    message("Set a screen lock in Android Settings first.")
                else if (rule == Boundary.PRIVATE && enabled && !authenticated) authenticate()
                else {
                    val next = book.save(item).protect(item,rule,!enabled)
                    if (rule == Boundary.PRIVATE && enabled && next.restricted(item,rule))
                        message("Another private app rule still applies.")
                    save(next)
                }
            }
        }
    }
}

fun HomeActivity.activate(item:Item,index:Int?=null,ref:Ref?=item.primary,confirmed:Boolean=false) {
    if (!readyForInput()) return
    // Only a committed local app seat may launch before discovery. Actions.launch
    // re-resolves the profile and checks the exact component at dispatch.
    if (inventory == null && (index == null || page != Page.HOME || ref?.kind != Kind.APP ||
        ref.profile != previewProfile || book.layout.seats.getOrNull(index) != item.id ||
        book.items[item.id] != item || item.primary != ref)) return
    if (exposure(item) != Exposure.VISIBLE) { concealed(item); return }
    if (ref == null) {
        if (item.kind == Kind.COLLECTION) go(Page.COLLECTION,item.id)
        return
    }
    if (item.refs.none { it == ref }) return
    if (inventory != null && !available(ref)) { repair(item,index); return }
    if (Boundary.PAUSE in book.restrictions(ref) && !confirmed) {
        panel("Open ${item.label}?") {
            option("Continue",true) { activate(item,index,ref,true) }
            option("Stay here") {}
        }
        return
    }
    val current = revision
    val token = epoch
    opening = true
    showEscapeIfSlow()
    fun dispatch(readable:Boolean) {
        if (token != epoch) return
        if (slow) { slow=false; render() }
        if (!foreground || current !== revision || exposure(item) != Exposure.VISIBLE ||
            (ref.kind == Kind.DOCUMENT && !surfaceFocused()) ||
            getSystemService(KeyguardManager::class.java).isDeviceLocked) {
            opening = false
            return
        }
        val failure = if (readable) actions.launch(ref,book,authenticated) else "Document access lost. Select it again."
        if (failure != null) {
            opening = false
            repair(item,index,failure)
        } else window.decorView.postDelayed({ if (token == epoch) opening = false },600)
    }
    when {
        ref.kind == Kind.DOCUMENT -> worker({ actions.canReadDocument(ref) }) { dispatch(it == true) }
        inventory == null -> worker({ actions.availableBeforeScan(ref) }) { valid ->
            if (token == epoch) {
                if (valid == true && (inventory == null || available(ref))) dispatch(true)
                else {
                    opening = false
                    if (slow) { slow = false; render() }
                    message("App unavailable. Refresh and try again.")
                }
            }
        }
        else -> dispatch(true)
    }
}

private fun HomeActivity.repair(item:Item,index:Int?,reason:String="This target is unavailable.") {
    panel("Repair · ${item.label}") {
        note("$reason Its saved places will stay where they are.")
        option("Refresh availability") { reload(refreshResources = true) }
        if (item.id in book.items) {
            option("Choose replacement") { capture(Destination(replace=item.id)) }
            if (index != null) option("Remove this placement") { remove(index) }
            option("Delete saved object") { deletePrompt(item) }
        }
    }
}

fun HomeActivity.details(item:Item,index:Int?=null) {
    if (exposure(item) != Exposure.VISIBLE) { concealed(item); return }
    val saved = item.id in book.items
    panel(item.label) {
        val primary = item.primary
        if (primary == null) {
            option("Open collection") { activate(item) }
            option("Edit members") { membership(item) }
        } else {
            item.refs.forEach { ref ->
                val name = ref.action.replaceFirstChar { it.uppercase() }
                option(name + if (ref == primary) " · Default" else "") { activate(item,index,ref) }
                if (ref != primary) option("Make $name the default") {
                    save(book.save(item.copy(defaultId=ref.id)),true)
                }
            }
            if (primary.kind == Kind.APP) option("App info") { actions.appInfo(primary)?.let(::message) }
            if (saved) option("Repair or replace target") { capture(Destination(replace=item.id)) }
            option("Privacy and preferences") { privacy(item) }
        }
        if (book.active != null) option(if (index==null) "Place on Home" else "Move or swap") {
            destination(item,index)
        }
        if (!saved) option("Save in library") { save(book.save(item)) }
        option("Rename and search aliases") { rename(item) }
        if (index != null) option("Remove this placement") { remove(index) }
        if (saved) option(if (primary == null) "Delete collection" else "Delete saved object") { deletePrompt(item) }
    }
}

private fun HomeActivity.rename(item:Item) {
    panel("Edit everywhere") {
        val name = field("Name",item.label)
        val alias = field("Search aliases",item.alias,512)
        note("Name throughout REFLECT")
        add(name)
        note("Additional search terms")
        add(alias)
        option("Save",true) {
            val label = name.text.toString().trim()
            if (label.isBlank()) message("A name is required")
            else save(book.save(item.copy(label=label,alias=alias.text.toString().trim())),true)
        }
    }
}

private fun HomeActivity.remove(index:Int) = save(book.edit(book.layout.put(index,null)),true)

private fun HomeActivity.deletePrompt(item:Item) {
    panel("Delete ${item.label}?") {
        val archived = book.placementCount(item.id, archived = true)
        val groups = book.items.values.count { item.id in it.members }
        note("Removes saved information from REFLECT and $groups collections. This does not uninstall apps or delete source files or collection members. No undo.")
        note("Home placements · ${book.placementCount(item.id)}")
        if (archived > 0) note("Also clears $archived archived placements.")
        option("Delete from REFLECT",true) { save(book.delete(item.id)) }
    }
}

fun HomeActivity.chooseSeat(index:Int) {
    panel("Seat ${index+1}") {
        option("Capture something new",true) { capture(Destination(seat=index)) }
        everything().forEach { item ->
            option(item.label) { place(item,index) }
        }
    }
}

fun HomeActivity.destination(item:Item,from:Int?=null,grant:android.net.Uri?=null) {
    panel("Place · ${item.label}") {
        note(if (from == null) "Replaced items stay in Everything." else "Occupied seats swap places.")
        book.layout.seats.forEachIndexed { i,id ->
            val target = book.items[id]
            if (target != null && exposure(target)!=Exposure.VISIBLE) note("${i+1} · Reserved")
            else option("${i+1} · ${target?.label ?: "Empty"}") {
                if (from != null) save(book.edit(book.layout.swap(from,i)),true)
                else place(item,i,grant)
            }
        }
    }
}

fun HomeActivity.place(item:Item,index:Int,grant:android.net.Uri?=null) {
    val next = book.save(item).edit(book.layout.put(index,item.id))
    val displaced = book.items[book.layout.seats[index]]
    if (displaced != null && displaced.id != item.id) {
        if (exposure(displaced)!=Exposure.VISIBLE) { message("Reserved seat"); return }
        panel("Replace ${displaced.label}?") {
            note("It will stay in Everything.")
            option("Place ${item.label}",true) { save(next,item.id in book.items,grant) }
        }
    } else save(next,item.id in book.items,grant)
}
