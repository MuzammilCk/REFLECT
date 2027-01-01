package com.reflect.home

import android.app.Activity
import android.app.Dialog
import android.app.KeyguardManager
import android.content.Intent
import android.content.res.Configuration
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.util.LruCache
import android.view.*
import android.widget.*
import java.util.concurrent.Executors

enum class Page { HOME, ALL, WIDGETS, COLLECTION }

class HomeActivity : Activity() {
    companion object {
        // A replacement activity queues its first read behind writes from the old one.
        private val writer = Executors.newSingleThreadExecutor()
        private val loader = Executors.newFixedThreadPool(2)
    }

    val actions by lazy { Actions(this) }
    internal val widgets by lazy { Widgets(this,{ if (foreground && page == Page.WIDGETS) render() },::message) }
    private val store by lazy { Store(applicationContext) }
    var revision: Revision? = null
    val book get() = requireNotNull(revision).home
    var inventory:Inventory? = null
    private var localProfile:Long? = null
    internal var previewProfile:Long? = null
        private set
    var page = Page.HOME
    var collection:String? = null
    var shape = false
    var selected:Int? = null
    var panel:Dialog? = null
    var authenticated = false
    internal val privateAccess = PrivateAccess()
    internal var protectedSurface:Dialog? = null
    internal fun surfaceFocused() = protectedSurface?.window?.decorView?.hasWindowFocus() ?: hasWindowFocus()
    var undo:Book? = null
    var pendingPick: Pick? = null
    var deferred: (() -> Unit)? = null
    var sharedLink:String? = null
    var focusTag:String? = null
    var query = ""
    var scroll = 0
    var pageSerial = 0L
    var foreground = false
    var busy = false
    var failed = false
    var slow = false
    var opening = false
    var epoch = 0L
    private var scan = 0L
    private var listening = false
    private val icons = LruCache<String,Drawable.ConstantState>(48)

    internal var clockTaps:LockTap? = null
    internal var homeLayers: HomeLayers? = null
    private var resourcesByApp:Map<String,AppResource> = emptyMap()

    private fun dropResources() {
        resourcesByApp = emptyMap()
        icons.evictAll()
    }

    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        window.setDecorFitsSystemWindows(false)
        if (savedInstanceState == null) receiveShare(intent)
        readBook()
    }

    private fun receiveShare(incoming:Intent) {
        sharedLink = if (incoming.action == Intent.ACTION_SEND && incoming.type == "text/plain")
            runCatching { safeLink(incoming.getStringExtra(Intent.EXTRA_TEXT).orEmpty(),Kind.LINK) }.getOrNull()
        else null
    }

    // Avoid retaining share extras for a later activity recreation.
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("created",true)
    }

    fun interrupt(credentialPause:Boolean = false) {
        privateAccess.cancel(keepRequest = credentialPause)
        authenticated = false
        selected = null
        shape = false
        query = ""
        scroll = 0
        undo = null
        deferred = null
        sharedLink = null
        opening = false
        slow = false
        epoch++
        dismissPanel()
    }

    override fun onWindowFocusChanged(hasFocus:Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) continuePrivateAccess()
        if (!hasFocus) {
            clockTaps?.cancel()
            if (privateAccess.granted) privateAccess.cancel()
        }
        if (protectedSurface?.isShowing == true) return
        if (!hasFocus && foreground && panel?.isShowing != true) {
            if (authenticated || opening || selected != null) {
                interrupt()
                dropResources()
                render()
            }
        }
    }

    override fun onNewIntent(incoming:Intent) {
        super.onNewIntent(incoming)
        widgets.abandon()
        interrupt()
        receiveShare(incoming)
        pendingPick = null
        go(Page.HOME)
        if (foreground) reload()
    }

    override fun onResume() {
        super.onResume()
        privateAccess.resume()
        foreground = true
        opening = false
        actions.start {
            if (foreground) {
                interrupt()
                dropResources()
                previewProfile = null
                localProfile = null
                inventory = null
                render()
                reload()
            }
        }
        previewProfile = localProfile?.takeUnless {
            getSystemService(KeyguardManager::class.java).isDeviceLocked
        }
        val layers = homeLayers
        if (layers != null && layers.revision === revision && !busy && !failed &&
            !authenticated && page == Page.HOME && deferred == null && sharedLink == null &&
            book.canPreviewHome(layers.profiles, previewProfile)) {
            // Previously committed, masked local Home. No cached execution authority.
            findViewById<View>(android.R.id.content).visibility = View.VISIBLE
        } else render()
        reload()
    }

    override fun onPause() {
        foreground = false
        interrupt(credentialPause = true)
        closeProtectedSurface()
        scan++
        actions.stop()
        listen(false)
        // Keep only unrestricted artwork. A warm preview is limited to the local user.
        for (key in icons.snapshot().keys) if (key !in resourcesByApp) icons.remove(key)
        inventory = null
        // Remove sensitive views before another activity owns the foreground.
        window.decorView.findViewById<View>(android.R.id.content)?.visibility = View.INVISIBLE
        previewProfile = null
        super.onPause()
    }

    override fun onDestroy() {
        closeProtectedSurface()
        widgets.abandon()
        writer.execute { store.close() }
        super.onDestroy()
    }

    fun listen(enable:Boolean) {
        if (enable == listening) return
        listening = enable
        if (enable) widgets.start() else widgets.stop()
    }

    fun go(to:Page,id:String?=null) {
        privateAccess.cancel()
        dismissPanel()
        opening = false
        slow = false
        epoch++
        shape = false
        selected = null
        page = to
        collection = id
        query = ""
        scroll = 0
        if (foreground) render()
    }

    @Deprecated("Android 11 Home uses explicit layer navigation")
    override fun onBackPressed() {
        privateAccess.cancel()
        if (panel != null) dismissPanel()
        else if (page != Page.HOME || shape || authenticated) {
            authenticated = false
            go(Page.HOME)
            reload()
        }
    }

    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
        if (requestCode in 500..599) {
            widgets.result(requestCode,resultCode,data)
            return
        }
        if (requestCode >= 1000) {
            if (privateAccess.result(requestCode,resultCode == RESULT_OK)) {
                if (resultCode != RESULT_OK) message("Private items remain locked.")
                else continuePrivateAccess()
            }
            return
        }
        handlePicker(requestCode,resultCode,data?.data)
    }

    private fun continuePrivateAccess() {
        if (!privateAccess.granted) return
        val ready = readyForInput() && surfaceFocused() && inventory != null && revision != null && !failed
        if (!ready) return
        val keyguard = getSystemService(KeyguardManager::class.java)
        val unlocked = runCatching { keyguard.isDeviceSecure && !keyguard.isDeviceLocked }.getOrDefault(false)
        if (!privateAccess.consume(ready,unlocked)) {
            message("Unlock your device and try again.")
            return
        }
        authenticated = true
        render()
        manage()
        reload()
    }

    fun readyForInput() = foreground && !busy && !opening && !isFinishing && !isDestroyed

    fun message(value:String) {
        if (!isDestroyed && !isFinishing) Toast.makeText(this,value,Toast.LENGTH_SHORT).show()
    }

    fun external(intent:Intent,request:Int?=null):Boolean = try {
        if (request == null) startActivity(intent) else startActivityForResult(intent, request)
        true
    } catch (_:RuntimeException) {
        message("Unavailable on this device")
        false
    }

    fun stock() {
        if (!external(Intent(Settings.ACTION_HOME_SETTINGS))) external(Intent(Settings.ACTION_SETTINGS))
    }

    fun <T> worker(work:()->T, done:(T?)->Unit) {
        loader.execute {
            val result = try { work() } catch (_:Exception) { null }
            runOnUiThread { if (!isDestroyed && !isFinishing) done(result) }
        }
    }

    fun showEscapeIfSlow() {
        val token = epoch
        window.decorView.postDelayed({
            if (foreground && (busy || token == epoch && opening)) {
                slow = true
                render()
            }
        }, 900)
    }

    fun readBook() {
        if (revision != null || failed) {
            interrupt()
            pendingPick = null
            page = Page.HOME
            scan++
            inventory = null
            dropResources()
        }
        busy = true
        failed = false
        if (foreground) render()
        writer.execute {
            val state = try {
                store.openHome { stable ->
                    releaseUnused(stable)
                    if (stable.refs.any { it.kind == Kind.SHORTCUT }) {
                        runCatching { actions.reconcilePins(stable.refs) }
                    }
                }
            } catch (_:Exception) { null }
            val local = if (state?.home?.active != null) actions.localProfile() else null
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                localProfile = local
                previewProfile = local?.takeIf { foreground &&
                    !getSystemService(KeyguardManager::class.java).isDeviceLocked }
                revision = state
                failed = state == null
                slow = false
                busy = false
                if (foreground) {
                    if (failed || inventory != null || state?.home?.active != null) render()
                    reload()
                }
            }
        }
    }

    private fun releaseUnused(book:Book) {
        runCatching {
            val keep = book.refs.filter { it.kind == Kind.DOCUMENT }.map { it.target }.toSet()
            contentResolver.persistedUriPermissions.forEach {
                if (it.uri.toString() !in keep) runCatching {
                    contentResolver.releasePersistableUriPermission(it.uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
        }
    }

    fun save(
        next:Book, reversible:Boolean = false, grant:Uri? = null,
        after:()->Unit = { go(Page.HOME) }
    ) {
        if (!readyForInput()) return
        val old = revision ?: return
        privateAccess.cancel()
        if (old.home.policies != next.policies) {
            // Retire any previously public frame before the privacy write.
            findViewById<View>(android.R.id.content).visibility = View.INVISIBLE
        }
        dismissPanel()
        busy = true
        // Keep the current frame during a normal quick commit. Any navigation or
        // delayed refresh renders recovery until the transaction has finished.
        showEscapeIfSlow()
        val started = epoch
        writer.execute {
            val result = try {
                if (grant != null) {
                    contentResolver.takePersistableUriPermission(grant,Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    check(actions.canReadDocument(next.refs.first { it.kind == Kind.DOCUMENT && it.target == grant.toString() }))
                }
                store.commit(old,next)
            } catch (_:Exception) { null }
            if (result != null) releaseUnused(next)
            val shortcutsChanged = result != null && next.refs.filter { it.kind == Kind.SHORTCUT } !=
                old.home.refs.filter { it.kind == Kind.SHORTCUT }
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                busy = false
                slow = false
                if (result == null) {
                    message("Could not save. Check storage and access, then try again.")
                    readBook()
                    return@runOnUiThread
                }
                revision = result
                undo = if (reversible && foreground && started == epoch) old.home else null
                if (old.home.policies != next.policies) {
                    authenticated = false
                    dropResources()
                    inventory = null
                }
                if (foreground) {
                    if (started == epoch) after() else go(Page.HOME)
                    if (inventory == null) reload()
                }
            }
            if (shortcutsChanged) {
                val ok = runCatching { actions.reconcilePins(next.refs) }.getOrDefault(false)
                runOnUiThread {
                    if (foreground && !ok) message("Shortcut pin unavailable. Its place is saved.")
                    if (foreground) reload()
                }
            }
        }
    }

    fun reload(refreshResources:Boolean = false) {
        if (refreshResources) dropResources()
        val current = revision ?: return
        if (!foreground || busy) return
        val request = ++scan
        val reveal = authenticated
        val previous = resourcesByApp
        val next = mutableMapOf<String,AppResource>()
        worker({ actions.inventory(previous,next,current.home,reveal) }) { fresh ->
            if (!foreground || request != scan || busy) return@worker
            if (current !== revision || reveal != authenticated) { reload(); return@worker }
            // Commit the worker's resources only alongside its accepted scan.
            resourcesByApp = if (fresh == null) emptyMap() else next
            for (key in icons.snapshot().keys) {
                if (previous[key] == null || previous[key] !== resourcesByApp[key]) icons.remove(key)
            }
            localProfile = fresh?.local
            previewProfile = localProfile
            inventory = fresh ?: Inventory(emptyList(),emptyList(),"Apps unavailable · Retry", emptySet())
            val layers = homeLayers
            if (layers != null && layers.revision === current &&
                page == Page.HOME && !authenticated && !shape && !failed && undo == null &&
                fresh != null && current.home.sameHomeTargets(layers.profiles,fresh.unlocked) { ref ->
                    icons.get(ref.key) != null && resourcesByApp[ref.key] != null
                }) {
                restoreSeatFocus(layers.home)
            } else render()
            if (privateAccess.granted) {
                continuePrivateAccess()
                return@worker
            }
            val resume = deferred
            deferred = null
            val link = sharedLink
            sharedLink = null
            if (resume != null) resume()
            else if (link != null) {
                val ref = Ref(Kind.LINK,link)
                if (book.restrictions(ref).any { it != Boundary.PAUSE })
                    message("Protected target. Review your preferences first.")
                else linkForm(Kind.LINK,Destination(),link)
            }
        }
    }

    fun icon(ref:Ref?):Drawable? = ref?.let { icons.get(it.key)?.newDrawable(resources) }

    fun loadIcon(ref:Ref, done:(Drawable)->Unit) {
        val token = pageSerial
        val generation = scan
        worker({ actions.icon(ref) }) { result ->
            if (result != null && foreground && token == pageSerial && generation == scan &&
                (authenticated || Boundary.PRIVATE !in book.restrictions(ref))) {
                result.constantState?.let { icons.put(ref.key,it) }
                done(result)
            }
        }
    }
}
