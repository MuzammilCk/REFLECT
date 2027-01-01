package com.reflect.home

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.UserManager
import android.util.SizeF
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.util.concurrent.Executors
import kotlin.math.ceil
import kotlin.math.roundToInt

/** This host belongs to the installation. */
class Widgets(
    private val activity: Activity,
    private val refresh: () -> Unit,
    private val message: (String) -> Unit
) {
    private companion object {
        const val HOST = 5005
        val io = Executors.newSingleThreadExecutor()
        var nextRequest = 0
    }

    private data class Prompt(val slot: WidgetSlot, val configuring: Boolean, val request: Int)
    private data class Provider(val key: WidgetKey, val info: AppWidgetProviderInfo, val label: String)

    private val main = Handler(Looper.getMainLooper())
    private val ledger by lazy { WidgetState(activity.noBackupFilesDir) }
    private val manager by lazy { AppWidgetManager.getInstance(activity) }
    private val users by lazy { activity.getSystemService(UserManager::class.java)!! }
    private val host by lazy { Host() }

    private class HostView(context: Context) : AppWidgetHostView(context) {
        var widthLimit = Int.MAX_VALUE
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val width = minOf(widthLimit, MeasureSpec.getSize(widthMeasureSpec))
            super.onMeasure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), heightMeasureSpec)
        }
    }

    private inner class Host : AppWidgetHost(activity, HOST) {
        fun clear() = clearViews()

        override fun onCreateView(context: Context, appWidgetId: Int, info: AppWidgetProviderInfo) =
            HostView(context).apply { setExecutor(io) }

        override fun onProvidersChanged() { main.post { providersChanged() } }
        override fun onAppWidgetRemoved(appWidgetId: Int) = onProvidersChanged()
        override fun onProviderChanged(appWidgetId: Int, appWidget: AppWidgetProviderInfo) =
            onProvidersChanged()
    }
    private var visible = false
    private var generation = 0
    private var busy = false
    private var failed = false
    private var uncertain = false
    private var waiting: Prompt? = null
    private var returned: Prompt? = null
    private var allowed: ((String, Long) -> Boolean)? = null
    private var container: LinearLayout? = null
    private var slots = emptyList<WidgetSlot>()
    private var bound = emptyMap<Int, Provider>()
    private var choices: List<Provider>? = null
    private var removing: Int? = null
    private var resizing: Int? = null

    private fun WidgetKey.permitted() = allowed?.invoke(pkg, serial) == true
    private fun dp(value: Int) = (value * activity.resources.displayMetrics.density).roundToInt()
    private fun toDp(px: Int) = ceil(px / activity.resources.displayMetrics.density).toInt()

    fun start() {
        if (visible) return
        visible = true
        // A result normally arrives before onResume. Never relaunch a lost prompt.
        waiting = null
        load()
    }

    fun stop() {
        if (!visible) return
        visible = false
        generation++
        allowed = null
        container?.removeAllViews()
        container = null
        host.clear()
        bound = emptyMap()
        choices = null
        removing = null
        resizing = null
        returned = null
        val keep = waiting?.slot
        io.execute {
            runCatching { host.stopListening() }
            // Also catches an allocation whose callback was invalidated by leaving.
            runCatching { reconcile(keep) }
        }
    }

    // Repeated Home and destruction are cancellation, even with a prompt in front.
    fun abandon() {
        stop()
        if (waiting == null && returned == null) return
        waiting = null
        returned = null
        io.execute { runCatching { reconcile(null) } }
    }

    fun result(request: Int, code: Int, data: Intent?): Boolean {
        if (request !in 500..599) return false
        val prompt = waiting?.takeIf { it.request == request } ?: return true
        waiting = null
        val id = runCatching {
            data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, prompt.slot.id) ?: prompt.slot.id
        }.getOrNull()
        if (code == Activity.RESULT_OK && id == prompt.slot.id) {
            returned = prompt
        } else {
            message("Widget setup cancelled")
            io.execute { runCatching { reconcile(null) } }
        }
        if (visible) load()
        return true
    }

    // Platform queries, labels, binding and durable changes never run on the UI thread.
    private fun <T> work(action: () -> T, done: (T) -> Unit) {
        val ticket = ++generation
        busy = true
        failed = false
        io.execute {
            val result = runCatching(action)
            main.post {
                if (!visible || ticket != generation || activity.isDestroyed) return@post
                busy = false
                result.fold(done) { failure() }
            }
        }
    }

    private fun failure() {
        waiting = null
        returned = null
        busy = false
        failed = true
        io.execute { runCatching { reconcile(null) } }
        refresh()
    }

    private fun providersChanged() {
        if (visible && !busy && waiting == null) load()
    }

    private fun reconcile(keep: WidgetSlot?) =
        ledger.reconcile(host.appWidgetIds, keep, host::deleteAppWidgetId)

    private fun load() {
        choices = null
        removing = null
        bound = emptyMap()
        host.clear()
        container?.removeAllViews()
        val resume = returned
        work({
            host.startListening()
            reconcile(resume?.slot)
        }) { inventory ->
            uncertain = inventory.uncertain
            if (uncertain) resizing = null
            slots = inventory.slots.filterNot { it.pending }
            returned = null
            if (resume != null && !uncertain) {
                if (resume.slot in inventory.slots && resume.slot.key.permitted()) {
                    verify(resume.slot, resume.configuring)
                } else {
                    cancel()
                }
            } else {
                val permitted = slots.filter { it.key.permitted() }
                work({
                    permitted.mapNotNull { slot ->
                        val provider = resolve(slot) ?: return@mapNotNull null
                        slot.id to provider
                    }.toMap()
                }) {
                    bound = it
                    refresh()
                }
            }
        }
    }

    private fun key(info: AppWidgetProviderInfo): WidgetKey? {
        val user = info.profile
        if (!users.isUserUnlocked(user) || users.isQuietModeEnabled(user)) return null
        val serial = users.getSerialNumberForUser(user)
        return if (serial < 0L) null else WidgetKey(info.provider.packageName, info.provider.className, serial)
    }

    private fun provider(key: WidgetKey, info: AppWidgetProviderInfo): Provider {
        val label = runCatching { info.loadLabel(activity.packageManager) }.getOrNull()
        return Provider(key, info, label?.takeIf { it.isNotBlank() } ?: key.receiver.substringAfterLast('.'))
    }

    private fun resolve(slot: WidgetSlot): Provider? {
        val info = manager.getAppWidgetInfo(slot.id) ?: return null
        if (key(info) != slot.key) return null
        return provider(slot.key, info)
    }

    private fun pick() {
        resizing = null
        removing = null
        work({
            users.userProfiles.flatMap { profile ->
                runCatching {
                    manager.getInstalledProvidersForProfile(profile).mapNotNull { info ->
                        if (info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_HIDE_FROM_PICKER != 0 ||
                            info.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN == 0
                        ) null else key(info)?.let { it to info }
                    }
                }.getOrDefault(emptyList())
            }
        }) { all ->
            val permitted = all.filter { it.first.permitted() }
            work({
                permitted.map { (key, info) -> provider(key, info) }.sortedBy { it.label.lowercase() }
            }) {
                choices = it
                refresh()
            }
        }
    }

    private fun add(provider: Provider) {
        val info = provider.info
        if (!provider.key.permitted()) return cancel()
        choices = null
        work({
            check(key(info) == provider.key)
            val slot = ledger.reserve(provider.key, host.appWidgetIds, host::allocateAppWidgetId)
            val bound = manager.bindAppWidgetIdIfAllowed(slot.id, info.profile, info.provider, Bundle())
            slot to bound
        }) { (slot, bound) ->
            if (bound) verify(slot, false) else prompt(slot, info, false)
        }
    }

    @Suppress("DEPRECATION")
    private fun prompt(slot: WidgetSlot, info: AppWidgetProviderInfo, configure: Boolean) {
        if (!slot.key.permitted()) return cancel()
        val request = 500 + nextRequest++ % 100
        waiting = Prompt(slot, configure, request)
        try {
            if (configure) {
                host.startAppWidgetConfigureActivityForResult(activity, slot.id, 0, request, null)
            } else {
                val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, slot.id)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)
                activity.startActivityForResult(intent, request)
            }
        } catch (_: RuntimeException) {
            failure()
        }
    }

    private fun verify(slot: WidgetSlot, configured: Boolean) {
        if (!slot.key.permitted()) return cancel()
        work({ resolve(slot) }) { provider ->
            when {
                provider == null || !slot.key.permitted() -> cancel()
                !configured && provider.info.configure != null -> prompt(slot, provider.info, true)
                else -> change(slot, slot.copy(pending = false))
            }
        }
    }

    private fun cancel() {
        waiting = null
        returned = null
        message("Widget unavailable or setup cancelled")
        load()
    }

    private fun change(slot: WidgetSlot, updated: WidgetSlot?) {
        if (!slot.key.permitted()) return cancel()
        work({
            // Keep a durable pending record until the authorized removal succeeds.
            // Reconciliation can retry it without guessing about unknown IDs.
            ledger.change(slot, updated ?: slot.copy(pending = true))
            if (updated == null) reconcile(null)
        }) { load() }
    }

    fun view(palette: Palette, allowed: (String, Long) -> Boolean): View {
        this.allowed = allowed
        host.clear()
        container?.removeAllViews()
        val column = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), 0, dp(16), dp(16))
        }
        container = column

        fun note(text: String, heading: Boolean = false) {
            column.addView(TextView(activity).apply {
                this.text = text
                textSize = if (heading) 18f else 15f
                setTextColor(if (heading) palette.ink else palette.muted)
                isAccessibilityHeading = heading
                setPadding(0, dp(12), 0, dp(8))
            })
        }

        fun button(text: String, primary: Boolean = false, action: () -> Unit) {
            column.addView(Button(activity).apply {
                this.text = text
                isAllCaps = false
                textSize = 15f
                setTextColor(if (primary) palette.onAccent else palette.ink)
                val shape = GradientDrawable().apply {
                    cornerRadius = dp(24).toFloat()
                    setColor(if (primary) palette.accent else palette.surface)
                }
                background = android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf(0x22808080), shape, null
                )
                minHeight = dp(48)
                setPadding(dp(12), dp(8), dp(12), dp(8))
                setOnClickListener {
                    if (visible && container === column && !busy && waiting == null) action()
                }
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(5) })
        }

        val providers = choices
        when {
            !visible || busy || waiting != null -> note("Loading widgets…")
            failed -> {
                note("Couldn’t verify or update widgets. Check storage and retry. Keep existing widget data.")
                button("Retry", true) { load() }
            }
            providers != null -> {
                button("Cancel") { choices = null; refresh() }
                val shown = providers.filter { it.key.permitted() }
                if (shown.isEmpty()) note("No available widget providers.")
                for (provider in shown) {
                    val key = provider.key
                    button("${provider.label}\n${key.pkg} · Profile ${key.serial}") { add(provider) }
                }
            }
            else -> {
                note("Widgets can display content and open actions from their apps.")
                if (uncertain) {
                    note("Some widget records are missing. Existing widgets are kept. Editing is paused until ownership is verified.")
                    button("Retry", true) { load() }
                } else button("Add widget", true) { pick() }
                for (slot in slots) {
                    if (!slot.key.permitted()) continue
                    val provider = bound[slot.id]
                    note(provider?.label ?: "Widget unavailable", true)
                    if (removing == slot.id) {
                        note("Remove this widget from REFLECT? Its app stays installed.")
                        button("Confirm removal", true) { change(slot, null) }
                        button("Cancel") { removing = null; refresh() }
                        continue
                    }
                    if (provider == null) {
                        note("Check the app and profile. If the connection was lost, add a new widget.")
                        button("Retry") { load() }
                    } else {
                        val info = provider.info
                        val vertical = info.resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL != 0
                        val horizontal = info.resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL != 0
                        val preferred = toDp(info.minHeight).coerceIn(48, 1600)
                        val min = if (vertical) toDp(info.minResizeHeight).coerceIn(48, preferred) else preferred
                        val max = if (Build.VERSION.SDK_INT >= 31 && info.maxResizeHeight > 0)
                            toDp(info.maxResizeHeight).coerceIn(preferred, 1600) else 1600
                        val height = if (vertical && slot.height > 0) slot.height.coerceIn(min, max) else preferred
                        val minWidth = minOf(info.minResizeWidth, info.minWidth).coerceAtLeast(dp(48))
                        val maxWidth = if (Build.VERSION.SDK_INT >= 31 && info.maxResizeWidth > 0)
                            maxOf(info.maxResizeWidth, minWidth) else Int.MAX_VALUE
                        val widthLimit = if (slot.width > 0 && horizontal)
                            dp(slot.width).coerceIn(minWidth, maxWidth) else maxWidth
                        val widget = attach(column, slot, info, height, widthLimit)
                        if (widget == null) {
                            note("Couldn’t display this widget.")
                            button("Retry") { load() }
                        } else if (resizing == slot.id) {
                            if (vertical && height > min) button("Shorter") {
                                change(slot, slot.copy(height = maxOf(min, height - 48)))
                            }
                            if (vertical && height < max) button("Taller") {
                                change(slot, slot.copy(height = minOf(max, height + 48)))
                            }
                            if (horizontal) {
                                button("Narrower") {
                                    if (widget.width <= minWidth) message("Already at minimum width")
                                    else change(slot, slot.copy(width = maxOf(toDp(minWidth), toDp(widget.width) - 48)))
                                }
                                if (slot.width > 0) button("Full width") {
                                    change(slot, slot.copy(width = 0))
                                }
                            }
                            button("Done", true) { resizing = null; refresh() }
                        } else if (!uncertain && (vertical || horizontal)) {
                            button("Resize") { resizing = slot.id; refresh() }
                        }
                    }
                    if (!uncertain) button("Remove widget") { resizing = null; removing = slot.id; refresh() }
                }
            }
        }
        return column
    }

    @Suppress("DEPRECATION")
    private fun attach(
        column: LinearLayout, slot: WidgetSlot, info: AppWidgetProviderInfo, height: Int, widthLimit: Int
    ): HostView? = runCatching {
        val widget = host.createView(activity, slot.id, info) as HostView
        widget.widthLimit = widthLimit
        widget.addOnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
            if (column !== container || !visible || !slot.key.permitted() || view.width <= 0) {
                view.visibility = View.INVISIBLE
                return@addOnLayoutChangeListener
            }
            val width = toDp(view.width)
            runCatching {
                if (Build.VERSION.SDK_INT >= 31) {
                    widget.updateAppWidgetSize(Bundle(), listOf(SizeF(width.toFloat(), height.toFloat())))
                } else {
                    widget.updateAppWidgetSize(Bundle(), width, height, width, height)
                }
            }.onFailure { message("Couldn’t update widget size") }
        }
        column.addView(widget, LinearLayout.LayoutParams(-1, dp(height)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
        })
        widget
    }.getOrNull()
}
