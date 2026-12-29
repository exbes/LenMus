package com.lenmus.player

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Pending text shared into LenMus from another app (ACTION_SEND text/plain). */
object SharedTextInbox {
    private val _pending = MutableStateFlow<String?>(null)
    val pending: StateFlow<String?> = _pending.asStateFlow()

    fun offer(text: String?) {
        val clean = text?.trim().orEmpty()
        if (clean.isNotEmpty()) _pending.value = clean
    }

    fun consume() {
        _pending.value = null
    }
}
