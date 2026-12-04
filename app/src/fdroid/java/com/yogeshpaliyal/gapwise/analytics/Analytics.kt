package com.yogeshpaliyal.gapwise.analytics

import android.content.Context

/** The F-Droid build collects nothing: no Firebase, no network. */
object Analytics {
    val available: Boolean get() = false
    fun init(context: Context) = Unit
    fun setEnabled(context: Context, on: Boolean) = Unit
    fun event(name: String, vararg params: Pair<String, Any?>) = Unit
}
