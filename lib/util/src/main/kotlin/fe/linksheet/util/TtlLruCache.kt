package fe.linksheet.util

/**
 * Small LRU cache whose entries expire so a cached value is never stale for
 * longer than [ttlMillis]. Both bounds keep memory flat across many keys.
 */
class TtlLruCache<K : Any, V : Any>(
    private val maxSize: Int = 16,
    private val ttlMillis: Long = 2 * 60 * 1000L,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private data class Entry<V>(val value: V, val storedAt: Long)

    private val entries = object : LinkedHashMap<K, Entry<V>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, Entry<V>>): Boolean {
            return size > maxSize
        }
    }

    @Synchronized
    fun get(key: K): V? {
        val entry = entries[key] ?: return null
        if (now() - entry.storedAt > ttlMillis) {
            entries.remove(key)
            return null
        }

        return entry.value
    }

    @Synchronized
    fun put(key: K, value: V) {
        entries[key] = Entry(value, now())
    }

    @Synchronized
    fun remove(key: K) {
        entries.remove(key)
    }

    @Synchronized
    fun clear() {
        entries.clear()
    }
}
