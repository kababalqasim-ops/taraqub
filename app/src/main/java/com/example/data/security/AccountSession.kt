package com.example.data.security

import java.util.concurrent.atomic.AtomicBoolean

internal class AccountSession(private val currentUid: () -> String?) {
    private val uid = requireNotNull(currentUid()?.takeIf { it.isNotBlank() })
    private val closed = AtomicBoolean(false)

    fun isActive(): Boolean {
        if (closed.get()) return false
        if (currentUid() != uid) closed.set(true)
        return !closed.get()
    }
    fun requireUid(): String {
        check(isActive()) { "Account session is no longer active" }
        return uid
    }
    fun close() { closed.set(true) }
}
