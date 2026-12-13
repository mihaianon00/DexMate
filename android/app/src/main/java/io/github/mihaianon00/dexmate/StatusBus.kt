package io.github.mihaianon00.dexmate

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** The service's latest status line (Romanian text), shown on the settings screen. */
object StatusBus {
    private val mutable = MutableStateFlow("")
    val status: StateFlow<String> = mutable
    fun set(text: String) { mutable.value = text }
}
