package com.rock.app.core

/**
 * Persistent lock policy. Expiry values are in [TrustedClock] time,
 * so changing the system clock does not end a lock.
 */
class LockStore(
    private val store: KeyValueStore,
    private val clock: TrustedClock
) {
    fun setLock(packageName: String, durationMillis: Long) {
        require(packageName.isNotBlank())
        require(durationMillis > 0L)
        store.write(puts = mapOf(key(packageName) to clock.now() + durationMillis))
    }

    fun unlock(packageName: String) {
        store.write(removes = setOf(key(packageName)))
    }

    fun remainingMillis(packageName: String): Long {
        val expiry = store.getLong(key(packageName), 0L)
        if (expiry == 0L) return 0L
        val remaining = expiry - clock.now()
        if (remaining <= 0L) {
            unlock(packageName)
            return 0L
        }
        return remaining
    }

    fun isLocked(packageName: String): Boolean = remainingMillis(packageName) > 0L

    fun lockedPackages(): Set<String> {
        val now = clock.now()
        return store.allLongs()
            .filter { (k, v) -> k.startsWith(PREFIX) && v > now }
            .keys
            .map { it.removePrefix(PREFIX) }
            .toSet()
    }

    private fun key(packageName: String) = PREFIX + packageName

    companion object {
        private const val PREFIX = "lock:"
    }
}
