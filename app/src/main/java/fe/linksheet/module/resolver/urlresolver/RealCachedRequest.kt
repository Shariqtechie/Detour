package fe.linksheet.module.resolver.urlresolver

import app.linksheet.api.CachedRequest
import fe.httpkt.Request
import fe.composekit.mozilla.components.support.base.log.logger.Logger
import java.io.IOException
import java.net.HttpURLConnection

interface CachedResponse {}

data class CachedResponseImpl(
    val isSuccess: Boolean,
    val responseCode: Int,
    val contentType: String? = null,
    val content: ByteArray? = null,
) : CachedResponse

data class CacheStatus(
    val current: CachedResponseImpl?,
    val cache: CreateCache,
    val invalidateCache: () -> Unit,
    val send: () -> HttpURLConnection,
)

/**
 * Small LRU cache whose entries expire so a reused connection is never stale
 * for longer than [ttlMillis]. Both bounds keep memory flat across many links.
 */
internal class TtlLruCache<K : Any, V : Any>(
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

class RealCachedRequest(private val request: Request) : CachedRequest {
    private val logger = Logger("RealCachedRequest")
    private val headCache = TtlLruCache<String, HttpURLConnection>()
    private val getCache = TtlLruCache<String, HttpURLConnection>()
    private val getCacheNew = TtlLruCache<String, CachedResponseImpl>()

    @Throws(IOException::class)
    private inline fun TtlLruCache<String, HttpURLConnection>.getOrPut(
        type: String,
        url: String,
        defaultValue: () -> HttpURLConnection,
    ): HttpURLConnection {
        val value = get(url)
        return if (value == null) {
            logger.debug("No cached response found for $type $url, sending request..")
            val answer = defaultValue()
            put(url, answer)
            answer
        } else {
            logger.debug("Cached response found for $type $url!")
            value
        }
    }

    @Throws(IOException::class)
    override fun head(url: String, timeout: Int, followRedirects: Boolean): HttpURLConnection {
        return headCache.getOrPut("HEAD", url) {
            request.head(
                url,
                connectTimeout = timeout * 1000,
                readTimeout = timeout * 1000,
                followRedirects = followRedirects
            )
        }
    }

    @Throws(IOException::class)
    override fun get(url: String, timeout: Int, followRedirects: Boolean): HttpURLConnection {
        return getCache.getOrPut("GET", url) {
            request.get(
                url,
                connectTimeout = timeout * 1000,
                readTimeout = timeout * 1000,
                followRedirects = followRedirects
            )
        }
    }


    @Throws(IOException::class)
    fun getNew(url: String, timeout: Int, followRedirects: Boolean): CacheStatus {
        val cached = getCacheNew.get(url)
        val createCache: CreateCache = { getCacheNew.put(url, it) }
        val invalidateCache: () -> Unit = { getCacheNew.remove(url) }

        val sendRequest: () -> HttpURLConnection = {
            request.get(
                url,
                connectTimeout = timeout * 1000,
                readTimeout = timeout * 1000,
                followRedirects = followRedirects
            )
        }

        return CacheStatus(cached, createCache, invalidateCache, sendRequest)
    }

    fun clear() {
        headCache.clear()
        getCache.clear()
        getCacheNew.clear()
    }
}

typealias CreateCache = (CachedResponseImpl) -> Unit
