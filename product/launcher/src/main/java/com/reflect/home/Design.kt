package com.reflect.home

import android.app.Dialog
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.InputFilter
import android.text.InputType
import android.view.*
import android.widget.*
import kotlin.math.roundToInt

data class Palette(
    val paper:Int,val ink:Int,val muted:Int,val accent:Int,val surface:Int,val line:Int,
    val onAccent:Int,val person:Int,val media:Int,val document:Int,val app:Int
)

private fun rgb(hex:Int) = hex or Color.BLACK

val HomeActivity.colors: Palette get() {
    val night = when (revision?.home?.appearance) {
        Appearance.NIGHT -> true
        Appearance.PAPER -> false
        else -> resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    }
    return if (night) Palette(
        rgb(0x102029),rgb(0xf1f1e9),rgb(0xadc0c1),rgb(0xa8ccff),rgb(0x20343f),rgb(0x405462),
        rgb(0x112f50),rgb(0x64492f),rgb(0x315047),rgb(0x304864),rgb(0x334753)
    ) else Palette(
        rgb(0xf5f2e9),rgb(0x183940),rgb(0x4f6564),rgb(0x234f9a),rgb(0xfffdf7),rgb(0xd6ddd5),
        Color.WHITE,rgb(0xf2d198),rgb(0xd8e8d5),rgb(0xd8e5fc),rgb(0xe4e9ec)
    )
}

fun HomeActivity.dp(value:Int) = (resources.displayMetrics.density*value).roundToInt()
fun HomeActivity.stack(margin:Int=0) = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    setPadding(dp(margin),0,dp(margin),0)
}
fun HomeActivity.row() = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = Gravity.CENTER_VERTICAL
}
fun LinearLayout.grow(view:View) = addView(view,LinearLayout.LayoutParams(0,-2,1f))
fun HomeActivity.text(value:String,size:Int=15,color:Int=colors.ink,bold:Boolean=false) =
    TextView(this).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(color)
        if (bold) typeface = Typeface.create("sans-serif-medium",Typeface.NORMAL)
        setPadding(0,dp(4),0,dp(4))
    }

fun HomeActivity.rounded(color:Int,radius:Int=20) = GradientDrawable().apply {
    setColor(color)
    cornerRadius = dp(radius).toFloat()
}

fun HomeActivity.chip(title:String,primary:Boolean=false,click:()->Unit) = Button(this).apply {
    isAllCaps = false
    text = title
    textSize = 15f
    typeface = Typeface.create("sans-serif-medium",Typeface.NORMAL)
    setTextColor(if (primary) colors.onAccent else colors.ink)
    background = RippleDrawable(ColorStateList.valueOf(0x22808080),
        rounded(if (primary) colors.accent else colors.surface,26),null)
    stateListAnimator = null
    minimumHeight = dp(48)
    minHeight = dp(48)
    minimumWidth = dp(48)
    minWidth = dp(48)
    setPadding(dp(12),dp(8),dp(12),dp(8))
    setOnClickListener { if (readyForInput()) click() }
}

fun HomeActivity.field(hintText:String,initial:String="",limit:Int=256) = EditText(this).apply {
    hint = hintText
    setSingleLine()
    inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
    textSize = 17f
    minHeight = dp(54)
    setTextColor(colors.ink)
    setHintTextColor(colors.muted)
    background = rounded(colors.paper,12)
    setPadding(dp(12),dp(8),dp(12),dp(8))
    filters = arrayOf(InputFilter.LengthFilter(limit))
    setText(initial)
    setSelection(text.length)
    importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
}

class Panel(private val host:HomeActivity, val box:LinearLayout, private val dialog:Dialog) {
    fun note(message:String) { box.addView(host.text(message,15,host.colors.muted)) }
    fun add(view:View) { box.addView(view) }
    fun option(label:String,primary:Boolean=false,action:()->Unit) {
        val b = host.chip(label,primary) {
            if (dialog.isShowing) {
                dialog.dismiss()
                action()
            }
        }
        if (!primary) {
            b.gravity = Gravity.START or Gravity.CENTER_VERTICAL
            b.background = RippleDrawable(ColorStateList.valueOf(0x22808080),null,ColorDrawable(Color.WHITE))
        }
        box.addView(b,LinearLayout.LayoutParams(-1,-2).apply { topMargin = host.dp(3) })
    }
}

fun HomeActivity.dismissPanel() {
    panel?.dismiss()
    panel = null
}

fun HomeActivity.panel(title:String,publicMenu:Boolean = false,content:Panel.()->Unit) {
    if (!readyForInput()) return
    val secure = WindowManager.LayoutParams.FLAG_SECURE
    val protectedParent = needsSecureSurface(authenticated,page == Page.WIDGETS) ||
        protectedSurface != null || ((panel?.window?.attributes?.flags ?: 0) and secure) != 0
    privateAccess.cancel()
    dismissPanel()
    val dialog = object : Dialog(this) {
        override fun onWindowFocusChanged(hasFocus:Boolean) {
            super.onWindowFocusChanged(hasFocus)
            if (!hasFocus && isShowing && panel === this && authenticated && foreground) {
                interrupt()
                render()
            }
        }
    }
    dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
    val box = stack(20)
    box.setPadding(dp(20),dp(14),dp(20),dp(16))
    box.addView(row().apply {
        grow(text(title,21,colors.ink,true).apply { isAccessibilityHeading = true })
        addView(chip("Close") { dialog.dismiss() })
    })
    Panel(this,box,dialog).content()
    dialog.setContentView(ScrollView(this).apply { addView(box) })
    dialog.setCanceledOnTouchOutside(true)
    dialog.setOnCancelListener {
        if (panel === dialog && authenticated && foreground) {
            interrupt()
            go(Page.HOME)
            reload()
        }
    }
    dialog.setOnDismissListener { if (panel === dialog) panel = null }
    requireNotNull(dialog.window).apply {
        if (securePanel(publicMenu,protectedParent)) addFlags(secure)
        setBackgroundDrawable(rounded(colors.surface,24))
        setGravity(Gravity.BOTTOM)
        setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
    }
    panel = dialog
    dialog.show()
    dialog.window?.setLayout(minOf(resources.displayMetrics.widthPixels,dp(520)),-2)
}

// Keep every protected frame on its own secure surface from first attachment
// through teardown. Never relax protection on a window that held private data.
internal fun HomeActivity.closeProtectedSurface() {
    val old = protectedSurface ?: return
    protectedSurface = null
    old.window?.decorView?.visibility = View.INVISIBLE
    old.dismiss()
}

internal fun HomeActivity.present(root:View) {
    if (!needsSecureSurface(authenticated,page == Page.WIDGETS)) {
        closeProtectedSurface()
        setContentView(root)
        findViewById<View>(android.R.id.content).visibility = View.VISIBLE
        return
    }
    findViewById<View>(android.R.id.content).visibility = View.INVISIBLE
    val surface = protectedSurface ?: object:Dialog(this,R.style.Reflect) {
        @Deprecated("System Back on Android 11")
        override fun onBackPressed() = this@present.onBackPressed()
        override fun onWindowFocusChanged(hasFocus:Boolean) {
            super.onWindowFocusChanged(hasFocus)
            if (!hasFocus) clockTaps?.cancel()
            if (!hasFocus && foreground && protectedSurface === this && panel?.isShowing != true &&
                (authenticated || opening || selected != null)) {
                interrupt()
                render()
            }
        }
    }.also {
        it.setCanceledOnTouchOutside(false)
        requireNotNull(it.window).apply {
            addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            setDecorFitsSystemWindows(false)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            setWindowAnimations(0)
        }
        protectedSurface = it
    }
    surface.setContentView(root)
    if (!surface.isShowing) {
        surface.show()
        surface.window?.setLayout(-1,-1)
    }
}
