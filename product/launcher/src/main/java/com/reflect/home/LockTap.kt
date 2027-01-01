package com.reflect.home

import kotlin.math.abs

/** Two complete, nearby taps on the same clock. Cancellation drops both taps. */
internal class LockTap(private val slop:Int, private val timeout:Long) {
    private var start = -1L
    private var firstUp = -1L
    private var x = 0f
    private var y = 0f

    fun cancel() { start = -1; firstUp = -1 }
    private fun near(px:Float,py:Float) = abs(px-x) <= slop && abs(py-y) <= slop

    fun down(time:Long,px:Float,py:Float) {
        if (start >= 0 || firstUp < 0 || time-firstUp !in 40..timeout || !near(px,py)) cancel()
        start = time
        x = px
        y = py
    }

    fun move(px:Float,py:Float) { if (!near(px,py)) cancel() }

    fun up(time:Long,px:Float,py:Float):Boolean {
        val valid = start >= 0 && time-start in 0..timeout && near(px,py)
        val lock = valid && firstUp >= 0
        cancel()
        if (valid && !lock) firstUp = time
        return lock
    }
}

// A late disconnect from a previous binding cannot clear the current one.
internal class LockConnection<T:Any> {
    private var service:T? = null
    val connected get() = service != null
    fun attach(value:T) { service = value }
    fun detach(value:T) { if (service === value) service = null }
    fun request(action:(T)->Boolean):Boolean = service?.let(action) ?: false
}
