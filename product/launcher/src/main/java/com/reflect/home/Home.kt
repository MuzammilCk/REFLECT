package com.reflect.home

import android.graphics.Typeface
import android.provider.Settings
import android.content.Intent
import android.view.*
import android.view.inputmethod.InputMethodManager
import android.widget.*

internal class HomeLayers(
    val home: View, private val recovery: View, val revision: Revision, val profiles: Set<Long>
) {
    val waiting get() = home.visibility != View.VISIBLE
    fun showHome(ready:Boolean) {
        home.visibility = if (ready) View.VISIBLE else View.INVISIBLE
        recovery.visibility = if (ready) View.INVISIBLE else View.VISIBLE
    }
}

fun HomeActivity.render() {
    if (!foreground || isDestroyed) return
    homeLayers = null
    pageSerial++
    val root = stack()
    val p = colors
    root.setBackgroundColor(p.paper)
    window.statusBarColor = p.paper
    window.navigationBarColor = p.paper
    val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
    window.insetsController?.setSystemBarsAppearance(if (p.paper == 0xfff5f2e9.toInt()) mask else 0,mask)
    val insetsListener = View.OnApplyWindowInsetsListener { v,insets ->
        val safe = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
        val gestures = insets.getInsets(WindowInsets.Type.mandatorySystemGestures())
        v.setPadding(safe.left,safe.top,safe.right,maxOf(gestures.bottom,safe.bottom))
        insets
    }
    root.setOnApplyWindowInsetsListener(insetsListener)
    fun middle(v:View,scrollable:Boolean=true) {
        root.addView(if (scrollable) ScrollView(this).apply {
            isFillViewport = true
            addView(v)
        } else v,LinearLayout.LayoutParams(-1,0,1f))
    }
    fun bar(vararg views:View, parent:LinearLayout = root) {
        parent.addView(row().apply {
            setPadding(dp(10),dp(6),dp(10),dp(8))
            views.forEachIndexed { i,v ->
                addView(v,LinearLayout.LayoutParams(0,-2,1f).apply { if (i>0) marginStart=dp(6) })
            }
        })
    }
    fun escape(label:String, action:()->Unit) = chip(label) {}.apply {
        // Recovery is available even if a provider or SQLite operation is stalled.
        setOnClickListener { if (this@render.foreground) { interrupt(); action() } }
    }
    fun recovery(parent:LinearLayout = root) = bar(
        escape("Home settings") { stock() },
        escape("Settings") { external(Intent(Settings.ACTION_SETTINGS)) }, parent=parent
    )
    val ready = canShowContent(busy,slow,failed,revision != null,inventory != null)
    listen(ready && page == Page.WIDGETS)
    if (!ready) {
        middle(stack(24).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(text("R E F L E C T",14,p.accent,true))
            addView(text(if (failed) "Storage unavailable" else "Opening Home…",27))
            if (failed) addView(text("Your layout has not been reset. Retry or change your Home app below."))
            if (opening) addView(escape("Cancel opening") { go(Page.HOME) })
            else if (!busy) addView(chip("Retry") { if (failed || revision == null) readBook() else reload() })
            else addView(text("Waiting for storage…"))
        })
        recovery()
    } else if (book.active == null && page == Page.HOME) {
        middle(stack(24).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(text("R E F L E C T     /     A R C",14,p.accent,true))
            addView(text("Choose your Space",31,p.ink,true))
            addView(text("Each Space remembers its own layout. You can switch at any time.",16,p.muted))
            Space.entries.forEach { space ->
                addView(text(if (space==Space.STROKE) "A single sweep and an everyday row" else "Two open banks of personal landmarks",15))
                addView(chip(space.name,true) { switchTo(space) },LinearLayout.LayoutParams(-1,-2).apply { bottomMargin = dp(18) })
            }
            addView(chip("Browse everything") { go(Page.ALL) })
        })
        recovery()
    } else if (page == Page.HOME) {
        val space = requireNotNull(book.active)
        root.addView(row().apply {
            setPadding(dp(18),dp(8),dp(16),dp(2))
            grow(stack().apply {
                if (!shape) clockLock(this)
                addView(text("REFLECT    /    ${space.name}",12,p.accent,true).apply { letterSpacing = .09f })
                addView(TextClock(this@render).apply {
                    format12Hour = "h:mm"
                    format24Hour = "HH:mm"
                    textSize = if (resources.configuration.screenHeightDp < 640) 30f else 42f
                    typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
                    setTextColor(p.ink)
                })
                if (resources.configuration.screenHeightDp >= 640) addView(TextClock(this@render).apply {
                    format12Hour = "EEEE, MMM d"
                    format24Hour = format12Hour
                    setTextColor(p.muted)
                })
            })
            addView(chip(if (shape) "Done" else "Shape",shape) {
                selected = null
                shape = !shape
                render()
            })
        })
        // Reserve both hints so selection never moves the targets under a finger.
        root.addView(FrameLayout(this).apply {
            setPadding(dp(16),0,dp(16),dp(4))
            listOf("Select a seat to move or edit","Tap another to move, same to edit").forEachIndexed { i,label ->
                addView(text(label,14,p.accent).apply {
                    visibility = if (shape && (i == 0) == (selected == null)) View.VISIBLE else View.INVISIBLE
                    accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
                })
            }
        })
        middle(homeField(space))
        bar(chip("Everything",true) { go(Page.ALL) },
            chip(if (undo != null) "Undo" else "Add") { undo?.let { save(it) } ?: capture() },
            chip("More") { more() })
    } else {
        root.addView(row().apply {
            setPadding(dp(12),dp(6),dp(12),dp(6))
            addView(chip("Home") { go(Page.HOME) })
            val name = when(page) {
                Page.WIDGETS -> "Widgets"
                Page.COLLECTION -> book.items[collection]?.label ?: "Collection"
                else -> "Everything"
            }
            grow(text(name,20,p.ink,true).apply { gravity = Gravity.CENTER; maxLines = 2 })
            addView(chip("More") { more() })
        })
        when (page) {
            Page.WIDGETS -> {
                val profiles = inventory?.unlocked.orEmpty()
                val rules = book.policies
                middle(widgets.view(p) { pkg,serial ->
                    serial in profiles && rules["provider/$serial/$pkg"].isNullOrEmpty() &&
                        rules.none { (key,flags) -> key.startsWith("app/$serial/$pkg/") && Boundary.HIDDEN in flags }
                })
            }
            Page.ALL -> middle(library(),false)
            Page.COLLECTION -> middle(collectionPage())
            else -> Unit
        }
    }
    if (ready && page == Page.HOME && book.active != null && !authenticated && !shape && undo == null) {
        val cover = stack().apply {
            visibility = View.INVISIBLE
            setBackgroundColor(p.paper)
            setOnApplyWindowInsetsListener(insetsListener)
            addView(text("Opening Home…",18,p.muted).apply { gravity = Gravity.CENTER },
                LinearLayout.LayoutParams(-1,0,1f))
            recovery(this)
        }
        homeLayers = HomeLayers(root,cover,requireNotNull(revision),requireNotNull(inventory).unlocked)
        setContentView(FrameLayout(this).apply { addView(root); addView(cover) })
    } else setContentView(root)
    findViewById<View>(android.R.id.content).visibility = View.VISIBLE
    root.requestApplyInsets()
    if (ready) restoreSeatFocus(root)
}

internal fun HomeActivity.restoreSeatFocus(root:View) {
    val tag = focusTag ?: return
    focusTag = null
    root.post {
        if (foreground && root.isShown) root.findViewWithTag<View>(tag)?.let {
            it.requestFocus()
            it.requestRectangleOnScreen(android.graphics.Rect(0,0,it.width,it.height),true)
        }
    }
}

fun HomeActivity.exposure(item:Item) = book.exposure(item, inventory?.unlocked.orEmpty(), authenticated)
fun HomeActivity.available(ref:Ref?) = when(ref?.kind) {
    Kind.APP -> inventory?.apps.orEmpty().any { it.ref.key == ref.key }
    Kind.SHORTCUT -> inventory?.shortcuts.orEmpty().any { it.ref.key == ref.key }
    else -> true
}

private fun HomeActivity.homeField(space:Space):View {
    val layout = book.layout
    val items = layout.seats.map { book.items[it] }
    val seats = items.mapIndexed { i,item ->
        val selectedHere = selected == i
        if (item == null) Seat(i,"Add",null,null,null,true,selectedHere)
        else when (exposure(item)) {
            Exposure.PRIVATE -> Seat(i,"Private",null,null,"Private",false,false)
            Exposure.LOCKED -> Seat(i,"Locked",null,null,null,false,false)
            Exposure.HIDDEN -> Seat(i,"Hidden",null,null,null,false,false)
            Exposure.VISIBLE -> Seat(i,item.label,item.kind,icon(item.primary),when {
                !available(item.primary) -> "Repair"
                item.kind == Kind.COLLECTION -> "Collection"
                else -> null
            },false,selectedHere)
        }
    }
    val token = pageSerial
    val field = spaceView(this,space,layout.left,seats,colors,shape,{ index ->
        if (token == pageSerial && readyForInput()) {
            val item = items[index]
            val from = selected
            focusTag = "seat-$index"
            when {
                item != null && exposure(item) != Exposure.VISIBLE -> concealed(item,index)
                shape && from != null && from != index -> {
                    val source = items[from]
                    if (source != null && exposure(source) == Exposure.VISIBLE)
                        save(book.edit(layout.swap(from,index)),true)
                    else go(Page.HOME)
                }
                item == null -> chooseSeat(index)
                shape && from == null -> { selected = index; render() }
                shape -> { selected = null; render(); details(item,index) }
                else -> activate(item,index)
            }
        }
    },{ index ->
        if (token == pageSerial && readyForInput()) items[index]?.let { details(it,index) }
    })
    seats.forEach { seat ->
        if (seat.icon == null && seat.kind in setOf(Kind.APP,Kind.SHORTCUT)) {
            items[seat.index]?.primary?.let { ref ->
                loadIcon(ref) { applySeatIcon(field,seat.index,it) }
            }
        }
    }
    return field
}

fun HomeActivity.switchTo(space:Space) {
    if (space == book.active) { go(Page.HOME); return }
    fun switch(next:Book) {
        authenticated = false
        save(next) { go(Page.HOME); reload() }
    }
    if (space in book.layouts) { switch(book.enter(space)); return }
    val starter = inventory?.apps.orEmpty().filter { book.restrictions(it.ref).isEmpty() }.take(6)
    panel("Set up ${space.name}") {
        note("This only sets up the new Space. Your library stays shared.")
        if (starter.isNotEmpty()) {
            note("Editable starter · " + starter.joinToString { it.label })
            option("Use these apps",true) {
                var next = book
                var layout = Layout()
                starter.forEachIndexed { i,entry ->
                    val item = itemFor(entry)
                    next = next.save(item)
                    layout = layout.put(listOf(6,7,8,0,1,2)[i],item.id)
                }
                switch(next.enter(space,layout))
            }
        }
        option("Start empty") { switch(book.enter(space)) }
    }
}

fun HomeActivity.more() {
    panel("REFLECT") {
        option("Add to library or Home") { capture() }
        option("Everything · actions and editing") { go(Page.ALL) }
        option("Widgets") { go(Page.WIDGETS) }
        undo?.let { option("Undo last edit") { save(it) } }
        Space.entries.filter { it != book.active }.forEach {
            option("Switch to ${it.name}") { switchTo(it) }
        }
        if (book.active != null) option("Hand · " + if (book.layout.left) "Left" else "Right") {
            save(book.edit(book.layout.copy(left = !book.layout.left)),true)
        }
        option("Appearance · ${book.appearance.name.lowercase()}") {
            panel("Appearance") {
                note("Applies to both Spaces. Your positions stay the same.")
                Appearance.entries.forEach { style ->
                    option(style.name.lowercase().replaceFirstChar { it.uppercase() },style==book.appearance) {
                        save(book.copy(appearance=style))
                    }
                }
            }
        }
        option("Hidden and private items") { manage() }
        if (authenticated) option("Lock private items") { authenticated=false; reload(); go(Page.HOME) }
        option("Screen lock") { screenLockOptions() }
        option("Refresh apps") { reload(refreshResources = true) }
        option("Change default Home") { stock() }
        option("System settings") { external(Intent(Settings.ACTION_SETTINGS)) }
    }
}
