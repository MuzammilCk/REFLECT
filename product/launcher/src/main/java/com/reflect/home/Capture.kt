package com.reflect.home

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract

data class Destination(val seat:Int?=null,val replace:String?=null)
data class Pick(val request:Int,val dest:Destination,val revision:Long)
private const val PERSON = 410
private const val FILE = 411

fun HomeActivity.capture(dest:Destination=Destination()) {
    panel(if (dest.replace == null) "Add to REFLECT" else "Choose a new target",
        publicMenu = dest == Destination()) {
        option("Installed app") { chooseEntry(dest,false) }
        option("Published shortcut") { chooseEntry(dest,true) }
        option("Person · choose a number") {
            picker(PERSON,dest,Intent(Intent.ACTION_PICK,ContactsContract.CommonDataKinds.Phone.CONTENT_URI))
        }
        option("Document") {
            picker(FILE,dest,Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            })
        }
        option("Link") { linkForm(Kind.LINK,dest) }
        option("Place") { linkForm(Kind.PLACE,dest) }
        option("Media or playlist") { linkForm(Kind.MEDIA,dest) }
        if (dest.replace == null) option("New collection") { preview(Item("Collection",emptyList()),dest) }
        note("You can also share an HTTPS link from another app.")
    }
}

private fun HomeActivity.chooseEntry(dest:Destination,shortcut:Boolean) {
    val entries = if (shortcut) inventory?.shortcuts else inventory?.apps
    panel(if (shortcut) "Published shortcuts" else "Installed apps") {
        if (entries == null) {
            note("Checking apps. Try again in a moment.")
            option("Check again") { chooseEntry(dest,shortcut) }
            return@panel
        }
        val eligible = entries.filter { exposure(itemFor(it)) == Exposure.VISIBLE }
        if (eligible.isEmpty()) note(if (shortcut) "No shortcuts available. Check default Home access." else "No apps available.")
        eligible.forEach { entry ->
            option(entry.label) {
                val item = if (dest.replace == null) itemFor(entry) else Item(entry.label,listOf(entry.ref.copy(id=uniqueId())))
                preview(item,dest)
            }
        }
    }
}

private fun HomeActivity.picker(code:Int,dest:Destination,intent:Intent) {
    pendingPick = Pick(code,dest,requireNotNull(revision).number)
    if (!external(intent,code)) pendingPick = null
}

fun HomeActivity.handlePicker(code:Int,result:Int,uri:Uri?) {
    val pick = pendingPick ?: return
    if (code != pick.request) return
    pendingPick = null
    if (result != Activity.RESULT_OK || uri == null) return
    deferred = {
        val token = epoch
        worker({ if (code == FILE) actions.readDocument(uri) else actions.readContact(uri) }) { entry ->
            if (token == epoch && readyForInput() && revision?.number == pick.revision) {
                if (entry == null) message("Cannot retain that selection. Try another source.")
                else {
                    val ref = entry.ref
                    val refs = if (code == PERSON)
                        listOf(ref,ref.copy(action="message",id=uniqueId())) else listOf(ref)
                    preview(Item(entry.label,refs),pick.dest,if (code == FILE) uri else null)
                }
            }
        }
    }
}

fun HomeActivity.linkForm(kind:Kind,dest:Destination,initial:String="") {
    panel("Save ${kind.name.lowercase()}") {
        val input = field("https://…",initial,4096)
        add(input)
        note(if (kind==Kind.PLACE) "Map link or geo:latitude,longitude" else "Use an HTTPS address.")
        option("Preview",true) {
            val target = safeLink(input.text.toString(),kind)
            if (target == null) {
                message("Check the address and try again.")
                linkForm(kind,dest,input.text.toString())
            } else {
                val label = Uri.parse(target).host ?: "Place"
                preview(Item(label,listOf(Ref(kind,target))),dest)
            }
        }
    }
}

private fun HomeActivity.preview(candidate:Item,dest:Destination,grant:Uri?=null) {
    val old = book.items[dest.replace]
    val item = candidate.forReplacement(old)
    if ((dest.replace != null && old == null) ||
        exposure(item)!=Exposure.VISIBLE || old != null && exposure(old)!=Exposure.VISIBLE) {
        message("Unavailable or protected. Review your preferences first.")
        return
    }
    panel("Confirm · ${item.kind.name.lowercase()}") {
        val name = field("Name",old?.label ?: item.label)
        add(name)
        val ref = item.primary
        if (ref != null) note(when (ref.kind) {
            Kind.CONTACT -> "Copies ${ref.target} locally. Default action · ${ref.action}. This number may go stale."
            Kind.DOCUMENT -> "Keep read access to ${item.label}. You can reselect it if access changes."
            Kind.SHORTCUT -> "Pin ${item.label} for this launcher. The provider can revoke access."
            Kind.APP -> "${ref.target} · Profile ${ref.profile}"
            else -> "Open ${ref.target}"
        })
        fun edited():Item? {
            val label = name.text.toString().trim()
            if (label.isEmpty()) { message("A name is required"); return null }
            return item.copy(label=label)
        }
        if (old != null) {
            note("Replaces the actions of ${old.label} everywhere, including collections and archived placements.")
            option("Confirm replacement",true) {
                edited()?.let {
                    save(book.replace(old,it.copy(id=old.id,alias=old.alias)),grant=grant)
                }
            }
        } else {
            option("Save to library",dest.seat==null) {
                edited()?.let { save(book.save(it),grant=grant) }
            }
            if (book.active != null) {
                option(if (dest.seat==null) "Choose a Home seat" else "Save to seat ${dest.seat+1}",dest.seat!=null) {
                    edited()?.let { if (dest.seat==null) destination(it,grant=grant) else place(it,dest.seat,grant) }
                }
            }
        }
    }
}
