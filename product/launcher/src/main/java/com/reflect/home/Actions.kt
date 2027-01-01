package com.reflect.home

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.LauncherApps.ShortcutQuery
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import java.text.Collator
import java.util.concurrent.atomic.AtomicReference

data class Entry(val label: String, val ref: Ref)
data class Inventory(
    val apps: List<Entry>,
    val shortcuts: List<Entry>,
    val warning: String?,
    val unlocked: Set<Long>,
    val local: Long? = null
)

// Android can revoke access at any point, including between lookup and dispatch.
// Don't expose exception messages, provider paths, shortcut IDs or recipient data.
private inline fun <T> attempt(block: () -> T): T? = try {
    block()
} catch (_: Exception) {
    null
}

private fun CharSequence?.caption(): String? =
    this?.take(180)?.toString()?.filterNot { it.isISOControl() || it.category == CharCategory.FORMAT }
        ?.trim()?.ifEmpty { null }

private fun Ref.component(): ComponentName? = ComponentName.unflattenFromString(target)
    ?.takeIf { it.packageName == provider && it.flattenToString() == target }

class Actions(private val activity: Activity) {
    private val launcher = activity.getSystemService(LauncherApps::class.java)
    private val users = activity.getSystemService(UserManager::class.java)
    private val resolver get() = activity.contentResolver
    private val prepared = AtomicReference<Pair<Ref, String>?>()
    private var changed: (() -> Unit)? = null
    private val packages = object : LauncherApps.Callback() {
        override fun onPackageAdded(name: String, user: UserHandle) = refresh()
        override fun onPackageRemoved(name: String, user: UserHandle) = refresh()
        override fun onPackageChanged(name: String, user: UserHandle) = refresh()
        override fun onPackagesAvailable(names: Array<String>, user: UserHandle, replacing: Boolean) = refresh()
        override fun onPackagesUnavailable(names: Array<String>, user: UserHandle, replacing: Boolean) = refresh()
        override fun onPackagesSuspended(names: Array<String>, user: UserHandle) = refresh()
        override fun onPackagesUnsuspended(names: Array<String>, user: UserHandle) = refresh()
        override fun onShortcutsChanged(name: String, shortcuts: List<ShortcutInfo>, user: UserHandle) = refresh()
    }
    private val profiles = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = refresh()
    }

    private fun refresh() {
        prepared.set(null)
        changed?.invoke()
    }

    fun start(onChange: () -> Unit) {
        val active = changed != null
        changed = onChange
        if (active) return
        attempt { launcher?.registerCallback(packages) }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_MANAGED_PROFILE_ADDED)
            addAction(Intent.ACTION_MANAGED_PROFILE_REMOVED)
            addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE)
            addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
            addAction(Intent.ACTION_MANAGED_PROFILE_UNLOCKED)
            addAction(Intent.ACTION_USER_UNLOCKED)
            if (Build.VERSION.SDK_INT >= 35) {
                addAction(Intent.ACTION_PROFILE_ADDED)
                addAction(Intent.ACTION_PROFILE_REMOVED)
                addAction(Intent.ACTION_PROFILE_ACCESSIBLE)
                addAction(Intent.ACTION_PROFILE_INACCESSIBLE)
            }
        }
        attempt {
            if (Build.VERSION.SDK_INT >= 33) {
                activity.registerReceiver(profiles, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                activity.registerReceiver(profiles, filter)
            }
        }
    }

    fun stop() {
        prepared.set(null)
        if (changed == null) return
        changed = null
        attempt { launcher?.unregisterCallback(packages) }
        attempt { activity.unregisterReceiver(profiles) }
    }

    private fun available(user: UserHandle): Boolean =
        users?.isUserUnlocked(user) == true && (user == Process.myUserHandle() || !users.isQuietModeEnabled(user))

    private fun resolve(serial: Long): UserHandle? {
        if (serial < 0 || users == null) return null
        val user = users.getUserForSerialNumber(serial) ?: return null
        return user.takeIf { users.getSerialNumberForUser(it) == serial && available(it) }
    }

    // Worker only. Resolve just this user's identity without enumerating apps.
    internal fun localProfile(): Long? = attempt {
        val user = Process.myUserHandle()
        users?.getSerialNumberForUser(user)?.takeIf { resolve(it) == user }
    }

    internal fun availableBeforeScan(ref:Ref):Boolean {
        val user = resolve(ref.profile) ?: return false
        if (user != Process.myUserHandle() || ref.kind != Kind.APP) return false
        val component = ref.component() ?: return false
        return launcher?.getActivityList(ref.provider,user)?.any {
            it.user == user && it.componentName == component &&
                it.applicationInfo.flags and ApplicationInfo.FLAG_SUSPENDED == 0
        } == true
    }

    private fun published(user: UserHandle, provider: String? = null, id: String? = null): List<ShortcutInfo> {
        val query = ShortcutQuery().setQueryFlags(
            ShortcutQuery.FLAG_MATCH_DYNAMIC or ShortcutQuery.FLAG_MATCH_MANIFEST or ShortcutQuery.FLAG_MATCH_PINNED
        )
        provider?.let { query.setPackage(it) }
        id?.let { query.setShortcutIds(listOf(it)) }
        return checkNotNull(launcher?.getShortcuts(query, user)).filter {
            it.userHandle == user && (provider == null || provider == it.`package`) && (id == null || id == it.id)
        }
    }

    // Worker only. An incomplete result never implies removal of a saved item.
    internal fun inventory(
        previous: Map<String, AppResource>, next: MutableMap<String, AppResource>,
        book: Book, reveal: Boolean
    ): Inventory {
        fun allow(ref: Ref) = reveal || Boundary.PRIVATE !in book.restrictions(ref)
        val apps = mutableListOf<Entry>()
        val shortcuts = mutableListOf<Entry>()
        val unlocked = mutableSetOf<Long>()
        var local: Long? = null
        val warnings = linkedSetOf<String>()
        val handles = attempt { launcher?.profiles }.orEmpty()
        if (handles.isEmpty()) warnings += "Couldn’t load apps. Try refreshing."
        val host = attempt { launcher?.hasShortcutHostPermission() } == true
        if (!host) warnings += "Published shortcuts require default Home access."
        for (user in handles) {
            val serial = attempt { users?.getSerialNumberForUser(user)?.takeIf { resolve(it) == user } }
            if (serial == null) {
                warnings += "A profile is locked or unavailable."
                continue
            }
            unlocked += serial
            if (user == Process.myUserHandle()) local = serial
            val suffix = if (user == Process.myUserHandle()) "" else " · Profile $serial"
            val entries = attempt { launcher?.getActivityList(null, user) }
            if (entries == null) warnings += "Some apps couldn’t be checked. Refresh to retry."
            for (info in entries.orEmpty()) {
                val component = info.componentName
                if (info.user != user || component.packageName == activity.packageName) continue
                val ref = Ref(Kind.APP, component.flattenToString(), component.packageName, serial)
                if (!allow(ref) || info.applicationInfo.flags and ApplicationInfo.FLAG_SUSPENDED != 0) continue
                val path = info.applicationInfo.publicSourceDir
                val modified = attempt { java.io.File(path).lastModified() } ?: 0L
                val label = appResource(ref, path, modified, previous, next,
                    book.restrictions(ref).isEmpty()) { attempt { info.label.caption() } }
                apps += Entry(label + suffix, ref)
            }
            if (!host) continue
            val found = attempt { published(user) }
            if (found == null) warnings += "Some shortcuts couldn’t be checked."
            for (info in found.orEmpty()) {
                if (!info.isEnabled || info.id.isBlank() || info.`package` == activity.packageName) continue
                val ref = Ref(Kind.SHORTCUT, info.id, info.`package`, serial)
                if (!allow(ref)) continue
                val label = info.shortLabel.caption() ?: info.longLabel.caption() ?: continue
                shortcuts += Entry("$label · ${ref.provider}$suffix", ref)
            }
        }
        val order = Collator.getInstance()
        fun sorted(items: List<Entry>): List<Entry> {
            val unique = items.distinctBy { it.ref.key }
            val counts = unique.groupingBy { it.label }.eachCount()
            val seen = mutableMapOf<String, Int>()
            return unique.sortedWith(compareBy<Entry> { it.ref.provider }.thenBy { it.ref.target })
                .map { item ->
                    if (counts[item.label] == 1) item else {
                        val tag = if (item.ref.kind == Kind.APP) item.ref.target
                            else seen.merge(item.label, 1, Int::plus).toString()
                        item.copy(label = "${item.label} · $tag".take(256))
                    }
                }.sortedWith { a, b -> order.compare(a.label, b.label) }
        }
        return Inventory(sorted(apps), sorted(shortcuts), warnings.joinToString(" ").ifBlank { null }, unlocked, local)
    }

    // 'saved' is the complete committed pin set (including hidden objects), never a filtered view.
    // Android scopes isPinned to this launcher. Leave inaccessible profiles and failed queries alone.
    fun reconcilePins(saved: List<Ref>): Boolean {
        val refs = saved.filter { it.kind == Kind.SHORTCUT }.distinctBy { it.key }.toSet()
        val service = launcher ?: return false
        if (attempt { service.hasShortcutHostPermission() } != true) return refs.isEmpty()
        val handles = attempt { service.profiles } ?: return false
        val confirmed = mutableSetOf<Ref>()
        var complete = true
        for (user in handles) {
            val serial = attempt { users?.getSerialNumberForUser(user)?.takeIf { resolve(it) == user } } ?: continue
            val installed = attempt { published(user) }
            if (installed == null) {
                complete = false
                continue
            }
            for ((provider, group) in installed.groupBy { it.`package` }) {
                val requests = refs.filter { it.profile == serial && it.provider == provider }
                val pinned = group.filter { it.isPinned }.map { it.id }.toSet()
                val pinnable = group.filter { it.isEnabled || it.isPinned }.map { it.id }.toSet()
                val desired = requests.map { it.target }.intersect(pinnable)
                val actual = if (pinned == desired) group else attempt {
                    service.pinShortcuts(provider, desired.toList(), user)
                    published(user, provider)
                }
                if (actual == null || actual.filter { it.isPinned }.map { it.id }.toSet() != desired) complete = false
                val enabled = actual.orEmpty().filter { it.isEnabled && it.isPinned }.map { it.id }.toSet()
                confirmed += requests.filter { it.target in enabled }
            }
        }
        return complete && confirmed == refs
    }

    // Called by the visible-row loader, after policy filtering.
    fun icon(ref: Ref): Drawable? = attempt {
        val service = launcher ?: return null
        val user = resolve(ref.profile) ?: return null
        val density = activity.resources.displayMetrics.densityDpi
        when (ref.kind) {
            Kind.APP -> {
                val component = ref.component() ?: return null
                service.getActivityList(ref.provider, user)
                    .firstOrNull { it.user == user && it.componentName == component }?.getBadgedIcon(density)
            }
            Kind.SHORTCUT -> {
                if (!service.hasShortcutHostPermission()) return null
                val shortcut = published(user, ref.provider, ref.target).singleOrNull { it.isEnabled } ?: return null
                service.getShortcutBadgedIconDrawable(shortcut, density)
            }
            else -> null
        }
    }

    fun appInfo(ref: Ref): String? {
        val failure = "App details unavailable. Check the app and profile."
        val service = launcher ?: return failure
        val component = ref.component()?.takeIf { ref.kind == Kind.APP } ?: return failure
        return if (attempt {
            val user = resolve(ref.profile) ?: return failure
            service.startAppDetailsActivity(component, user, null, null)
        } == null) failure else null
    }

    // A null result reports that the system accepted a request, never destination success.
    fun launch(ref: Ref, book: Book, authenticated: Boolean): String? {
        val failure = "Couldn’t open this item. Check its availability or choose a replacement."
        return try {
            if (ref.kind != Kind.CONTACT && ref.action != "open") return failure
            fun external(request:Intent) {
                if (!authenticated && book.policies.any { (key,rules) ->
                        key.startsWith("provider/") && Boundary.PRIVATE in rules
                    }) {
                    // An implicit request must not automatically route into a private app.
                    // Android controls the external, explicitly user-selected chooser.
                    val serial = users?.getSerialNumberForUser(Process.myUserHandle()) ?: error("Profile")
                    check(serial >= 0)
                    val component = request.resolveActivity(activity.packageManager)
                    if (component == null || component.packageName == "android") {
                        activity.startActivity(Intent.createChooser(request, "Choose an app outside REFLECT"))
                        return
                    }
                    check(Boundary.PRIVATE !in book.policies["provider/$serial/${component.packageName}"].orEmpty())
                    request.component = component
                }
                activity.startActivity(request)
            }
            when (ref.kind) {
                Kind.APP, Kind.SHORTCUT -> {
                    val service = launcher ?: return failure
                    val user = resolve(ref.profile) ?: return "Profile unavailable. Unlock it and retry."
                    if (ref.provider.isBlank() || ref.provider == activity.packageName) return failure
                    if (ref.kind == Kind.APP) {
                        val component = ref.component() ?: return failure
                        if (!service.isActivityEnabled(component, user)) return failure
                        service.startMainActivity(component, user, null, null)
                    } else {
                        if (!service.hasShortcutHostPermission()) return "Check default Home access."
                        service.startShortcut(ref.provider, ref.target, null, null, user)
                    }
                }
                Kind.CONTACT -> {
                    if (ref.profile != 0L || ref.provider != ContactsContract.AUTHORITY) return failure
                    val number = recipient(ref.target) ?: return failure
                    val request = when (ref.action) {
                        "dial" -> Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null))
                        "message" -> Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null))
                        else -> return failure
                    }
                    external(request)
                }
                Kind.DOCUMENT -> {
                    val pending = prepared.getAndSet(null)
                    val uri = Uri.parse(ref.target)
                    if (pending?.first != ref || !validDocument(ref, uri) || !hasGrant(uri)) {
                        return "Document unavailable. Select it again to restore access."
                    }
                    external(Intent(Intent.ACTION_VIEW).setDataAndType(uri, pending.second)
                        .addFlags(FLAG_GRANT_READ_URI_PERMISSION))
                }
                Kind.LINK, Kind.MEDIA, Kind.PLACE -> {
                    val url = safeLink(ref.target, ref.kind) ?: return failure
                    if (ref.profile != 0L || url != ref.target) return failure
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    if (url.startsWith("https://")) intent.addCategory(Intent.CATEGORY_BROWSABLE)
                    external(intent)
                }
                Kind.COLLECTION -> return failure
            }
            null
        } catch (_: RuntimeException) {
            failure
        }
    }

    // Worker only. Accept a single phone data row, never an entire contacts table.
    fun readContact(uri: Uri): Entry? = attempt {
        if (uri.scheme != "content" || uri.encodedAuthority != ContactsContract.AUTHORITY ||
            uri.query != null || uri.fragment != null || !hasGrant(uri)) return null
        val segments = uri.pathSegments
        if (segments.lastOrNull()?.toLongOrNull() == null ||
            segments.dropLast(1) !in listOf(listOf("data"), listOf("data", "phones"))) return null
        resolver.query(uri, arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER, Phone.MIMETYPE), null, null, null)?.use {
            if (!it.moveToFirst() || it.getString(2) != Phone.CONTENT_ITEM_TYPE) return null
            val number = recipient(it.getString(1) ?: return null) ?: return null
            val label = it.getString(0).caption() ?: number
            if (it.moveToNext()) return null
            Entry(label, Ref(Kind.CONTACT, number, ContactsContract.AUTHORITY, action = "dial"))
        }
    }

    private fun validDocument(ref: Ref, uri: Uri): Boolean =
        ref.kind == Kind.DOCUMENT && ref.profile == 0L && ref.provider.isNotBlank() &&
            uri.scheme == "content" && uri.encodedAuthority == ref.provider && '@' !in ref.provider &&
            uri.pathSegments.size == 2 && uri.pathSegments.first() == "document" && uri.fragment == null

    private fun hasGrant(uri: Uri): Boolean =
        activity.checkUriPermission(uri, Process.myPid(), Process.myUid(), FLAG_GRANT_READ_URI_PERMISSION) ==
            PackageManager.PERMISSION_GRANTED

    // Metadata only. The caller takes a persistable read grant on confirmation, never on preview.
    fun readDocument(uri: Uri): Entry? = attempt {
        val ref = Ref(Kind.DOCUMENT, uri.toString(), uri.authority ?: return null)
        if (!validDocument(ref, uri) || !hasGrant(uri) || !DocumentsContract.isDocumentUri(activity, uri)) return null
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (!it.moveToFirst()) return null
            Entry(it.getString(0).caption() ?: "Document", ref)
        }
    }

    // Worker preflight for a confirmed save or a tap. The main-thread dispatch consumes
    // only the matching result, without resolving the MIME type through a remote provider.
    fun canReadDocument(ref: Ref): Boolean = attempt {
        val uri = Uri.parse(ref.target)
        if (!validDocument(ref, uri) || !hasGrant(uri) ||
            resolver.persistedUriPermissions.none { it.uri == uri && it.isReadPermission }) return false
        val mime = resolver.getType(uri) ?: return false
        if (mime == DocumentsContract.Document.MIME_TYPE_DIR || '/' !in mime || '*' in mime) return false
        resolver.openAssetFileDescriptor(uri, "r")?.close() ?: return false
        prepared.set(ref to mime)
        true
    } == true
}
