package com.rock.app.core

/** Minimal storage abstraction so core logic can be unit-tested without Android. */
interface KeyValueStore {
    fun getLong(key: String, default: Long): Long
    fun allLongs(): Map<String, Long>
    fun write(
        puts: Map<String, Long> = emptyMap(),
        removes: Set<String> = emptySet(),
        sync: Boolean = true
    )
}

/** Time inputs used by [TrustedClock]. */
interface TimeSource {
    /** Monotonic time since boot, unaffected by clock changes. */
    fun elapsedRealtime(): Long
    /** Wall clock (user can change it). */
    fun wallClock(): Long
    /** Boot counter, or -1 if unavailable. */
    fun bootCount(): Int
}
