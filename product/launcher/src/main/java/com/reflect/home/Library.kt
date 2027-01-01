package com.reflect.home

import android.text.Editable
import android.text.TextWatcher
import android.view.*
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.widget.*
import java.text.Collator

fun HomeActivity.itemFor(entry:Entry):Item =
    book.items.values.firstOrNull { it.primary?.key == entry.ref.key } ?:
        Item(entry.label.take(256),listOf(entry.ref))

fun HomeActivity.everything():List<Item> {
    val items = book.items.values.toMutableList()
    val keys = book.refs.mapTo(hashSetOf()) { it.key }
    for (app in inventory?.apps.orEmpty()) {
        if (app.ref.key !in keys) items += Item(app.label.take(256),listOf(app.ref))
    }
    val order = Collator.getInstance()
    return items.filter { exposure(it)==Exposure.VISIBLE }.sortedWith { a,b -> order.compare(a.label,b.label) }
}

private class LibraryRow(val holder:LinearLayout, val target:Button, val more:Button) {
    var bound:Item? = null
    var filter = ""
}

fun HomeActivity.library():View {
    val all = everything()
    val root = stack(12)
    val input = field("Search names and aliases",query,120)
    input.imeOptions = EditorInfo.IME_ACTION_GO or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
    input.background = rounded(colors.surface,14)
    val list = ListView(this)
    val empty = text("Nothing found. Try another name.",16,colors.muted)
    val token = pageSerial
    val scan = inventory
    var moving = false
    fun current() = token == pageSerial && page == Page.ALL && scan === inventory &&
        readyForInput() && panel == null
    fun createRow():LibraryRow {
        val target = chip("") {}.apply {
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            compoundDrawablePadding = dp(12)
        }
        val more = chip("•••") {}
        val holder = row().apply {
            descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
            grow(target)
            addView(more)
        }
        return LibraryRow(holder,target,more).also { holder.tag = it }
    }
    val adapter = object : BaseAdapter() {
        var rows = all.filter { it.matches(query) }
        override fun getCount() = rows.size
        override fun getItem(position:Int) = rows[position]
        override fun getItemId(position:Int) = position.toLong()
        override fun getView(position:Int,old:View?,parent:ViewGroup):View {
            val item = rows[position]
            val ref = item.primary
            val row = old?.tag as? LibraryRow ?: createRow()
            val target = row.target
            row.bound = item
            row.filter = query
            val usable = available(ref)
            val first = position == 0 && query.isNotBlank()
            val label = if (usable) item.label else "${item.label} · Repair"
            target.text = if (first) "↵  $label" else label
            target.contentDescription = if (first) "Enter for $label" else label
            target.setCompoundDrawablesRelative(null,null,null,null)
            row.more.contentDescription = "Actions for ${item.label}"
            fun valid() = current() && row.filter == query && rows.getOrNull(position) === item &&
                row.bound === item && row.holder.isAttachedToWindow
            target.setOnClickListener { if (valid()) activate(item) }
            target.setOnLongClickListener { if (valid()) details(item); true }
            row.more.setOnClickListener { if (valid()) details(item) }
            fun applyIcon(icon:android.graphics.drawable.Drawable) {
                if (row.bound !== item) return
                icon.setBounds(0,0,dp(34),dp(34))
                target.setCompoundDrawablesRelative(icon,null,null,null)
            }
            if (ref?.kind == Kind.APP || ref?.kind == Kind.SHORTCUT) {
                icon(ref)?.let(::applyIcon) ?: loadIcon(ref,::applyIcon)
            }
            return row.holder
        }
    }
    list.adapter = adapter
    list.itemsCanFocus = true
    list.divider = null
    list.dividerHeight = dp(4)
    root.addView(row().apply {
        grow(input)
        addView(chip("Clear") { input.setText("") })
    })
    root.addView(row().apply {
        grow(chip("A–Z") {
            val initials = adapter.rows.map { it.label.take(1).uppercase() }.distinct()
            panel("Jump to") {
                initials.forEach { ch ->
                    option(ch) { list.setSelection(adapter.rows.indexOfFirst { it.label.take(1).uppercase() == ch }) }
                }
                if (initials.isEmpty()) note("No matches")
            }
        })
        grow(chip("Add") { capture() })
        if (inventory?.warning != null) grow(chip("Status") {
            panel("Apps") { note(inventory?.warning.orEmpty()); option("Refresh") { reload(refreshResources = true) } }
        })
    })
    root.addView(empty)
    list.emptyView = empty
    root.addView(list,LinearLayout.LayoutParams(-1,0,1f))
    fun indicated():Item? {
        if (!current() || !input.hasFocus() || !surfaceFocused() || input.text.toString() != query) return null
        val view = list.getChildAt(0) ?: return null
        val row = view.tag as? LibraryRow ?: return null
        if (!view.isShown || view.top < 0 || view.bottom > list.height || row.filter != query) return null
        return keyboardTarget(adapter.rows,query,row.bound,list.firstVisiblePosition,
            BaseInputConnection.getComposingSpanStart(input.text) >= 0,moving)
            ?.takeIf { exposure(it) == Exposure.VISIBLE }
    }
    // Require a complete, unmodified key press on the same indicated result.
    var pressed:Item? = null
    input.setOnKeyListener { _,code,event ->
        if (code != KeyEvent.KEYCODE_ENTER && code != KeyEvent.KEYCODE_NUMPAD_ENTER) false
        else {
            if (event.action == KeyEvent.ACTION_DOWN) {
                pressed = if (event.repeatCount == 0 && event.hasNoModifiers()) indicated() else null
            } else {
                val item = pressed
                pressed = null
                if (event.action == KeyEvent.ACTION_UP && !event.isCanceled && event.hasNoModifiers() &&
                    item != null && item === indicated()) activate(item)
            }
            true
        }
    }
    input.setOnEditorActionListener { _,action,event ->
        if (event == null && action == EditorInfo.IME_ACTION_GO) indicated()?.let { activate(it) }
        true
    }
    input.addTextChangedListener(object:TextWatcher {
        override fun afterTextChanged(s:Editable) {
            if (token != pageSerial || !foreground) return
            pressed = null
            query = s.toString()
            adapter.rows = all.filter { it.matches(query) }
            adapter.notifyDataSetChanged()
            list.setSelection(0)
        }
        override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int) {}
        override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int) {}
    })
    list.setSelection(scroll)
    list.setOnScrollListener(object:AbsListView.OnScrollListener {
        override fun onScroll(view:AbsListView,first:Int,count:Int,total:Int) {
            if (token==pageSerial && count>0) scroll = first
        }
        override fun onScrollStateChanged(view:AbsListView,state:Int) {
            moving = state != AbsListView.OnScrollListener.SCROLL_STATE_IDLE
            if (moving) pressed = null
        }
    })
    return root
}

fun HomeActivity.collectionPage() = stack(16).apply {
    val group = book.items[collection] ?: return@apply
    addView(chip("Edit collection") { details(group) })
    if (group.members.isEmpty()) addView(text("Add an item from your library."))
    group.members.mapNotNull(book.items::get).forEach { item ->
        when (exposure(item)) {
            Exposure.VISIBLE -> addView(row().apply {
                grow(chip(item.label) { activate(item) })
                addView(chip("Actions") { details(item) }.apply {
                    contentDescription = "Actions for ${item.label}"
                })
            })
            Exposure.HIDDEN -> Unit
            else -> addView(chip("Protected item") { concealed(item) })
        }
    }
}

fun HomeActivity.membership(group:Item) {
    val selected = group.members.toMutableSet()
    val candidates = everything().filter { it.kind != Kind.COLLECTION }
    panel("Members · ${group.label}") {
        note("Your changes apply everywhere this collection appears.")
        option("Save members",true) {
            var next = book
            candidates.forEach { if (it.id in selected) next = next.save(it) }
            save(next.save(group.copy(members=selected.toList())),true)
        }
        candidates.forEach { item ->
            add(CheckBox(this@membership).apply {
                text = item.label
                setTextColor(colors.ink)
                minHeight = dp(48)
                setButtonTintList(android.content.res.ColorStateList.valueOf(colors.accent))
                isChecked = item.id in selected
                setOnCheckedChangeListener { _,checked ->
                    if (checked) selected.add(item.id) else selected.remove(item.id)
                }
            })
        }
    }
}
