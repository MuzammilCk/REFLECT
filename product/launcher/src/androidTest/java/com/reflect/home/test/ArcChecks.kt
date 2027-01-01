package com.reflect.home.test

import android.app.Activity
import android.app.Instrumentation
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import android.graphics.Rect
import android.os.Bundle
import android.view.ContextThemeWrapper
import android.view.View
import android.view.ViewGroup
import com.reflect.home.*
import java.util.UUID
import kotlin.math.roundToInt

// Explicitly invoked on a disposable test installation, before making REFLECT Home.
// No Home launch, device observations, screenshots, network or user records.
class ArcChecks : Instrumentation() {
    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        start()
    }

    override fun onStart() {
        var count = 0
        var stage = "isolated SQLite"
        val result = runCatching {
            storage()
            for (width in listOf(320,360,412)) for (scale in listOf(1f,1.35f,1.7f)) {
                for (left in listOf(true,false)) {
                    stage = "STROKE width=$width scale=$scale left=$left"
                    var error: Throwable? = null
                    runOnMainSync {
                        error = runCatching { field(width,scale,left) }.exceptionOrNull()
                    }
                    error?.let { throw it }
                    count++
                }
            }
        }
        val status = result.exceptionOrNull()?.let {
            val line = it.stackTrace.firstOrNull { trace -> trace.className.startsWith("com.reflect.home") }?.lineNumber
            "FAIL at $stage · ${it.javaClass.simpleName} · line $line"
        } ?: "PASS · $count Android layouts and isolated SQLite recovery"
        finish(if (result.isSuccess) Activity.RESULT_OK else Activity.RESULT_CANCELED,
            Bundle().apply { putString("stream","\n$status\n") })
    }

    private fun field(width:Int, scale:Float, left:Boolean) {
        val cfg = Configuration(targetContext.resources.configuration).apply {
            fontScale = scale
            screenWidthDp = width
        }
        val context = ContextThemeWrapper(targetContext.createConfigurationContext(cfg),
            android.R.style.Theme_Material_Light_NoActionBar)
        val density = context.resources.displayMetrics.density
        val palette = Palette(-1,-2,-3,-4,-5,-6,-7,-8,-9,-10,-11)
        val names = listOf("Family","Evening Mix","Home route","Project notes","Reading list",
            "Weekend","Phone","Messages","Camera")
        val seats = names.mapIndexed { i,label ->
            Seat(i,label,Kind.entries[i % Kind.entries.size],null,
                when(i) { 3 -> "Repair"; 8 -> "Private"; else -> null },false,false)
        }
        val taps = mutableListOf<Int>()
        val holds = mutableListOf<Int>()
        val root = strokeView(context,left,seats,palette,false,{ taps.add(it) },{ holds.add(it) }) as ViewGroup
        root.measure(View.MeasureSpec.makeMeasureSpec((width*density).roundToInt(),View.MeasureSpec.EXACTLY),
            View.MeasureSpec.UNSPECIFIED)
        root.layout(0,0,root.measuredWidth,root.measuredHeight)
        val regions = mutableListOf<Rect>()
        for (i in seats.indices) {
            val v = root.findViewWithTag<View>("seat-$i")
            val bounds = Rect().also { v.getHitRect(it) }
            check(v.isClickable && v.isFocusable && v.visibility == View.VISIBLE && v.isEnabled)
            check(bounds.width() >= (48*density).roundToInt() && bounds.height() >= (48*density).roundToInt())
            check(bounds.left >= 0 && bounds.right <= root.width && bounds.top >= 0 && bounds.bottom <= root.height)
            check(regions.none { Rect.intersects(bounds,it) })
            regions.add(bounds)
            if (i > 0) check(v.accessibilityTraversalAfter == root.getChildAt(i-1).id)
            val label = v.contentDescription.toString()
            if (i == 8) check("Camera" !in label && "Private" in label && !v.isLongClickable)
            else check(names[i] in label)
            check(v.performClick())
        }
        check(taps == seats.indices.toList() && holds.isEmpty())
        check(root.getChildAt(1).performLongClick() && holds == listOf(1))
    }

    private fun storage() {
        val name = "fixture-${UUID.randomUUID()}.db"
        val sandbox = object:ContextWrapper(targetContext) {
            override fun getDatabasePath(ignored:String) = baseContext.getDatabasePath(name)
            override fun openOrCreateDatabase(ignored:String,mode:Int,factory:SQLiteDatabase.CursorFactory?) =
                baseContext.openOrCreateDatabase(name,mode,factory)
            override fun openOrCreateDatabase(ignored:String,mode:Int,factory:SQLiteDatabase.CursorFactory?,
                                              handler:DatabaseErrorHandler?) =
                baseContext.openOrCreateDatabase(name,mode,factory,handler)
        }
        check(!sandbox.getDatabasePath(name).exists())
        try {
            val committed = Store(sandbox).use { store ->
                val initial = store.load()
                val item = Item("Reading", listOf(Ref(Kind.LINK,"https://example.invalid/")))
                val first = initial.book.startStroke(Layout().put(1,item.id)).save(item)
                val a = store.commit(initial,first)
                check(runCatching { store.commit(initial,Book()) }.isFailure)
                val legacy = first.copy(active=Space.CURRENT,
                    layouts=first.layouts + (Space.CURRENT to Layout(left=true).put(6,item.id)))
                val db = store.writableDatabase
                db.execSQL("UPDATE configuration SET bytes=? WHERE part=0",arrayOf(Codec.encode(legacy)))
                db.execSQL("CREATE TRIGGER fail BEFORE INSERT ON configuration BEGIN SELECT RAISE(ABORT,'fixture'); END")
                val pending = store.openHome { error("cleanup during retirement") }
                check(pending.number==a.number && pending.pendingRetirement && pending.home.layout==first.layout)
                check(store.load().book==legacy)
                db.execSQL("DROP TRIGGER fail")
                store.openHome { error("cleanup during retirement") }.also {
                    check(it.book==legacy.startStroke() && it.number==a.number+1)
                }
            }
            Store(sandbox).use { check(it.load()==committed) }
        } finally {
            targetContext.deleteDatabase(name)
        }
    }
}
