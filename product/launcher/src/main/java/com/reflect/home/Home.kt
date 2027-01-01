package com.reflect.home

import android.graphics.Typeface
import android.provider.Settings
import android.content.Intent
import android.view.*
import android.view.inputmethod.InputMethodManager
import android.widget.*

internal class HomeLayers(val home: View, val revision: Revision, val profiles: Set<Long>)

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
    fun bar(vararg views:View) {
        root.addView(row().apply {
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
    // No Settings action under a normal navigation target, even for a failed
    // load. More explicitly reveals the exits above the fixed navigation row.
    fun recovery(box:LinearLayout) {
        val exits = stack().apply {
            visibility = View.GONE
            addView(escape("Home settings") { stock() })
            addView(escape("System settings") { external(Intent(Settings.ACTION_SETTINGS)) })
        }
        box.addView(exits)
        bar(chip("Everything") {}.apply { isEnabled = false },
            chip("Add") {}.apply { isEnabled = false },
            chip("More") {}.apply {
                contentDescription = "More · recovery options"
                setOnClickListener {
                    exits.visibility = View.VISIBLE
                    exits.post { exits.requestRectangleOnScreen(android.graphics.Rect(0,0,exits.width,exits.height),true) }
                }
            })
    }
    val ready = canShowContent(busy,slow,failed,revision != null,inventory != null,
        page == Page.HOME && revision?.home?.active != null && !authenticated)
    listen(ready && page == Page.WIDGETS)
    if (!ready) {
        val box = stack(24).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(text("R E F L E C T",14,p.accent,true))
            addView(text(if (failed) "Storage unavailable" else if (slow) "Taking longer than usual" else "STROKE",27))
            if (failed) addView(text("Your layout has not been reset. Retry or change your Home app below."))
            if (opening) addView(escape("Cancel opening") { go(Page.HOME) })
            else if (!busy) addView(chip("Retry") { if (failed || revision == null) readBook() else reload() })
            else addView(text("More for recovery options"))
        }
        middle(box)
        recovery(box)
    } else if (book.active == null && page == Page.HOME) {
        val box = stack(24).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(text("R E F L E C T     /     A R C",14,p.accent,true))
            addView(text("Set up STROKE",31,p.ink,true))
            addView(text("Six seats along the sweep and three for everyday use.",16,p.muted))
            addView(chip("Preview starter apps",true) { previewStarter() })
            addView(chip("Start empty") { save(book.startStroke()) })
            addView(chip("Browse everything") { go(Page.ALL) })
        }
        middle(box)
        recovery(box)
    } else if (page == Page.HOME) {
        root.addView(row().apply {
            setPadding(dp(18),dp(8),dp(16),dp(2))
            grow(stack().apply {
                if (!shape) clockLock(this)
                addView(text("REFLECT    /    STROKE",12,p.accent,true).apply { letterSpacing = .09f })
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
            val previous = undo
            addView(chip("Undo last edit") {
                if (previous != null && undo === previous) save(previous)
            }.apply {
                visibility = if (previous != null && !shape) View.VISIBLE else View.INVISIBLE
                accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            }, FrameLayout.LayoutParams(-2,-2,Gravity.CENTER))
            listOf("Select a seat to move or edit","Tap another to move, same to edit").forEachIndexed { i,label ->
                addView(text(label,14,p.accent).apply {
                    visibility = if (shape && (i == 0) == (selected == null)) View.VISIBLE else View.INVISIBLE
                    accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
                })
            }
        })
        if (revision?.pendingRetirement == true) {
            root.addView(chip("Layout unchanged on disk · Review") { retirementHelp() })
        }
        middle(homeField())
        bar(chip("Everything",true) { go(Page.ALL) },
            chip("Add") { capture() },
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
        inventory?.let { homeLayers = HomeLayers(root,requireNotNull(revision),it.unlocked) }
    }
    setContentView(root)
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

fun HomeActivity.exposure(item:Item) = book.exposure(item, inventory?.unlocked ?:
    if (page == Page.HOME && item.refs.none { it.kind == Kind.SHORTCUT })
        setOfNotNull(previewProfile) else emptySet(), authenticated)
fun HomeActivity.available(ref:Ref?) = when(ref?.kind) {
    Kind.APP -> inventory?.apps.orEmpty().any { it.ref.key == ref.key }
    Kind.SHORTCUT -> inventory?.shortcuts.orEmpty().any { it.ref.key == ref.key }
    else -> true
}

private fun HomeActivity.homeField():View {
    val layout = book.layout
    val items = layout.seats.map { book.items[it] }
    val seats = items.mapIndexed { i,item ->
        val selectedHere = selected == i
        if (item == null) Seat(i,"Add",null,null,null,true,selectedHere)
        else when (exposure(item)) {
            Exposure.PRIVATE -> Seat(i,"Private",null,null,"Private",false,false)
            Exposure.LOCKED -> Seat(i,if (inventory == null) "Checking" else "Locked",null,null,null,false,false)
            Exposure.HIDDEN -> Seat(i,"Hidden",null,null,null,false,false)
            Exposure.VISIBLE -> Seat(i,item.label,item.kind,icon(item.primary),when {
                inventory != null && !available(item.primary) -> "Repair"
                item.kind == Kind.COLLECTION -> "Collection"
                else -> null
            },false,selectedHere)
        }
    }
    val token = pageSerial
    val field = strokeView(this,layout.left,seats,colors,shape,{ index ->
        if (token == pageSerial && readyForInput()) {
            val item = items[index]
            val from = selected
            focusTag = "seat-$index"
            when {
                inventory == null && (shape || item == null || exposure(item) != Exposure.VISIBLE ||
                    item.kind != Kind.APP) -> message("Checking apps. Try again shortly.")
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
        if (token == pageSerial && inventory != null && readyForInput()) items[index]?.let { details(it,index) }
    })
    seats.forEach { seat ->
        if (inventory != null && seat.icon == null && seat.kind in setOf(Kind.APP,Kind.SHORTCUT)) {
            items[seat.index]?.primary?.let { ref ->
                loadIcon(ref) { applySeatIcon(field,seat.index,it) }
            }
        }
    }
    return field
}

private fun HomeActivity.retirementHelp() {
    panel("STROKE in memory") {
        note("Your saved data is intact. The new layout could not be saved. Storage or the configuration may be full. You can still open apps and browse Everything.")
        option("Retry saving STROKE",true) { readBook() }
        option("Change default Home") { stock() }
        option("System settings") { external(Intent(Settings.ACTION_SETTINGS)) }
    }
}

private fun HomeActivity.previewStarter() {
    if (book.active != null) return
    val starter = inventory?.apps.orEmpty().filter { book.restrictions(it.ref).isEmpty() }.take(6)
    panel("Starter apps") {
        if (starter.isEmpty()) note("No starter apps available. You can add apps later.")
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
                save(next.startStroke(layout))
            }
        }
        option("Start empty") { save(book.startStroke()) }
    }
}

fun HomeActivity.more() {
    panel("REFLECT") {
        option("Add to library or Home") { capture() }
        option("Everything · actions and editing") { go(Page.ALL) }
        if (revision?.pendingRetirement == true) option("Review unsaved layout") { retirementHelp() }
        else option("Widgets") { go(Page.WIDGETS) }
        undo?.let { option("Undo last edit") { save(it) } }
        if (book.active != null) option("Hand · " + if (book.layout.left) "Left" else "Right") {
            save(book.edit(book.layout.copy(left = !book.layout.left)),true)
        }
        option("Appearance · ${book.appearance.name.lowercase()}") {
            panel("Appearance") {
                note("Your positions stay the same.")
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
