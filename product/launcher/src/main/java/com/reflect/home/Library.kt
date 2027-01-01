package com.reflect.home

import android.text.Editable
import android.text.TextWatcher
import android.view.*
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

fun HomeActivity.library():View {
    val all = everything()
    val root = stack(12)
    val input = field("Search names and aliases",query,120)
    input.background = rounded(colors.surface,14)
    val list = ListView(this)
    val empty = text("Nothing found. Try another name.",16,colors.muted)
    val token = pageSerial
    val adapter = object : BaseAdapter() {
        var rows = all.filter { it.matches(query) }
        override fun getCount() = rows.size
        override fun getItem(position:Int) = rows[position]
        override fun getItemId(position:Int) = position.toLong()
        override fun getView(position:Int,old:View?,parent:ViewGroup):View {
            val item = rows[position]
            val ref = item.primary
            val target = chip(item.label) {
                if (token == pageSerial) activate(item)
            }.apply {
                gravity = Gravity.CENTER_VERTICAL or Gravity.START
                setOnLongClickListener { details(item); true }
                contentDescription = if (available(ref)) item.label else "${item.label}, repair"
                if (!available(ref)) text = "${item.label} · Repair"
                compoundDrawablePadding = dp(12)
            }
            fun applyIcon(icon:android.graphics.drawable.Drawable) {
                icon.setBounds(0,0,dp(34),dp(34))
                target.setCompoundDrawablesRelative(icon,null,null,null)
            }
            if (ref?.kind == Kind.APP || ref?.kind == Kind.SHORTCUT) {
                icon(ref)?.let(::applyIcon) ?: loadIcon(ref) { if (target.isAttachedToWindow) applyIcon(it) }
            }
            val more = chip("•••") { if (token == pageSerial) details(item) }.apply {
                contentDescription = "Actions for ${item.label}"
            }
            return row().apply {
                descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
                grow(target)
                addView(more)
            }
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
    input.addTextChangedListener(object:TextWatcher {
        override fun afterTextChanged(s:Editable) {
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
        override fun onScrollStateChanged(view:AbsListView,state:Int) {}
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
