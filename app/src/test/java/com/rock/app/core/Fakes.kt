package com.rock.app.core

class MemoryStore : KeyValueStore {
    val data = mutableMapOf<String, Long>()
    override fun getLong(key: String, default: Long): Long = data[key] ?: default
    override fun allLongs(): Map<String, Long> = data.toMap()
    override fun write(puts: Map<String, Long>, removes: Set<String>, sync: Boolean) {
        removes.forEach { data.remove(it) }
        data.putAll(puts)
    }
}

class FakeTime(
    var elapsed: Long = 1_000L,
    var wall: Long = 1_700_000_000_000L,
    var boot: Int = 1
) : TimeSource {
    override fun elapsedRealtime(): Long = elapsed
    override fun wallClock(): Long = wall
    override fun bootCount(): Int = boot

    /** Real time passes: both clocks move. */
    fun advance(ms: Long) { elapsed += ms; wall += ms }

    /** Phone off for [offMs], then boots and runs [uptimeMs]. */
    fun reboot(offMs: Long, uptimeMs: Long = 5_000L) {
        boot += 1
        elapsed = uptimeMs
        wall += offMs + uptimeMs
    }
}

const val MIN = 60_000L
const val HOUR = 60 * MIN
