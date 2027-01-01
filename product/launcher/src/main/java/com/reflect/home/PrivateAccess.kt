package com.reflect.home

// Only a matching result can arm a single foreground continuation. A credential
// activity normally pauses Home, so only the outstanding request survives it.
internal class PrivateAccess {
    private var pending:Int? = null
    var granted = false
        private set

    fun begin(code:Int):Boolean {
        if (pending != null || granted) return false
        pending = code
        return true
    }

    // Activity results precede resume. A missing result must not block retries.
    fun resume() { pending = null }

    fun result(code:Int,ok:Boolean):Boolean {
        if (code != pending) return false
        pending = null
        granted = ok
        return true
    }

    fun cancel(keepRequest:Boolean = false) {
        if (!keepRequest) pending = null
        granted = false
    }

    fun consume(ready:Boolean,unlocked:Boolean):Boolean {
        if (!ready || !granted) return false
        granted = false
        return unlocked
    }
}

internal fun needsSecureSurface(authenticated:Boolean,widgets:Boolean) = authenticated || widgets

// Only static navigation menus may opt out, never over a protected parent.
internal fun securePanel(publicMenu:Boolean,protectedParent:Boolean) = !publicMenu || protectedParent
