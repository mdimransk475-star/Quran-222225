package com.example.audio

import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Detects the exact Surah numbers recorded by a reciter on their server.
 *
 * Strategy:
 * 1. For mp3quran.net servers, queries the official mp3quran.net v3 reciters API
 *    (cached in-memory per session) and parses `moshaf[].surah_list`.
 * 2. For custom/Archive.org/unlisted servers (or if no mp3quran.net entry matches),
 *    performs a fast bounded parallel HTTP HEAD probe (with GET Range fallback for 405)
 *    across 001.mp3..114.mp3.
 */
object SurahAvailabilityScanner {

    private const val MP3QURAN_API_URL = "https://www.mp3quran.net/api/v3/reciters?language=eng"
    private const val PROBE_CONCURRENCY = 12
    private const val API_TIMEOUT_MS = 8000
    private const val PROBE_CONNECT_TIMEOUT_MS = 3500
    private const val PROBE_READ_TIMEOUT_MS = 4000

    private val apiCacheMutex = Mutex()
    @Volatile
    private var mp3QuranServerToSurahs: Map<String, List<Long>>? = null
    @Volatile
    private var mp3QuranPathToSurahs: Map<String, List<Long>>? = null

    suspend fun detectAvailableSurahs(serverBaseUrl: String): Result<List<Long>> = withContext(Dispatchers.IO) {
        val trimmed = serverBaseUrl.trim()
        if (trimmed.isBlank()) {
            return@withContext Result.success(emptyList())
        }

        val normalizedBase = ensureTrailingSlash(trimmed)

        // 1. Official mp3quran.net v3 API lookup
        if (normalizedBase.contains("mp3quran.net", ignoreCase = true)) {
            val apiSurahs = lookupFromMp3QuranApi(normalizedBase)
            if (apiSurahs != null && apiSurahs.isNotEmpty()) {
                return@withContext Result.success(apiSurahs)
            }
        }

        // 2. Direct HTTP HEAD probe fallback for custom, Archive.org, or unlisted servers
        return@withContext try {
            val probed = probeServerParallelHead(normalizedBase)
            Result.success(probed)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun lookupFromMp3QuranApi(normalizedBaseUrl: String): List<Long>? {
        ensureMp3QuranCacheLoaded()
        val exactMap = mp3QuranServerToSurahs ?: return null
        val key = normalizeComparableKey(normalizedBaseUrl)
        exactMap[key]?.let { return it }

        // Fallback: match by normalized path slug (e.g. "/hazza/") if server number migrated
        val slug = extractPathSlug(normalizedBaseUrl)
        if (slug != null) {
            mp3QuranPathToSurahs?.get(slug)?.let { return it }
        }
        return null
    }

    private suspend fun ensureMp3QuranCacheLoaded() {
        if (mp3QuranServerToSurahs != null) return
        apiCacheMutex.withLock {
            if (mp3QuranServerToSurahs != null) return
            try {
                val conn = (URL(MP3QURAN_API_URL).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = API_TIMEOUT_MS
                    readTimeout = API_TIMEOUT_MS
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("User-Agent", "SakinahAndroid/1.1")
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    conn.disconnect()
                    return
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()

                val root = JSONObject(body)
                val recitersArr = root.optJSONArray("reciters") ?: return
                val exactMap = HashMap<String, List<Long>>()
                val pathCounts = HashMap<String, Int>()
                val pathCandidate = HashMap<String, List<Long>>()

                for (i in 0 until recitersArr.length()) {
                    val reciterObj = recitersArr.optJSONObject(i) ?: continue
                    val moshafArr = reciterObj.optJSONArray("moshaf") ?: continue
                    for (j in 0 until moshafArr.length()) {
                        val moshaf = moshafArr.optJSONObject(j) ?: continue
                        val server = moshaf.optString("server", "").trim()
                        val surahListStr = moshaf.optString("surah_list", "").trim()
                        if (server.isBlank() || surahListStr.isBlank()) continue

                        val parsedSurahs = parseCommaSeparatedSurahs(surahListStr)
                        if (parsedSurahs.isEmpty()) continue

                        val comparableKey = normalizeComparableKey(server)
                        exactMap[comparableKey] = parsedSurahs

                        val slug = extractPathSlug(server)
                        if (slug != null) {
                            pathCounts[slug] = (pathCounts[slug] ?: 0) + 1
                            // Prefer the moshaf with the most surahs if same slug appears once
                            val existing = pathCandidate[slug]
                            if (existing == null || parsedSurahs.size > existing.size) {
                                pathCandidate[slug] = parsedSurahs
                            }
                        }
                    }
                }

                // Keep only unambiguous slugs so we never cross-match different reciters
                val uniquePathMap = pathCandidate.filterKeys { (pathCounts[it] ?: 0) == 1 }
                mp3QuranServerToSurahs = exactMap
                mp3QuranPathToSurahs = uniquePathMap
            } catch (_: Exception) {
                // Network or parse failure — fall through gracefully to HEAD probing
            }
        }
    }

    private suspend fun probeServerParallelHead(normalizedBaseUrl: String): List<Long> = coroutineScope {
        val semaphore = Semaphore(PROBE_CONCURRENCY)
        val checks = (1..114).map { surahNumber ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    val fileName = String.format(Locale.US, "%03d.mp3", surahNumber)
                    val targetUrl = "$normalizedBaseUrl$fileName"
                    if (checkAudioUrlExists(targetUrl)) surahNumber.toLong() else null
                }
            }
        }
        checks.awaitAll().filterNotNull().sorted()
    }

    private fun checkAudioUrlExists(urlString: String): Boolean {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "HEAD"
                instanceFollowRedirects = true
                connectTimeout = PROBE_CONNECT_TIMEOUT_MS
                readTimeout = PROBE_READ_TIMEOUT_MS
                setRequestProperty("User-Agent", "SakinahAndroid/1.1")
            }
            val code = conn.responseCode
            if (code in 200..299) {
                val contentType = conn.contentType.orEmpty().lowercase(Locale.US)
                // Guard against servers returning HTML 200 error pages for missing mp3s
                if (contentType.contains("text/html")) return false
                return true
            }
            if (code == HttpURLConnection.HTTP_BAD_METHOD || code == HttpURLConnection.HTTP_NOT_IMPLEMENTED) {
                conn.disconnect()
                conn = null
                return checkWithRangeGet(urlString)
            }
            return false
        } catch (_: Exception) {
            return false
        } finally {
            try {
                conn?.disconnect()
            } catch (_: Exception) {
            }
        }
    }

    private fun checkWithRangeGet(urlString: String): Boolean {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = PROBE_CONNECT_TIMEOUT_MS
                readTimeout = PROBE_READ_TIMEOUT_MS
                setRequestProperty("Range", "bytes=0-0")
                setRequestProperty("User-Agent", "SakinahAndroid/1.1")
            }
            val code = conn.responseCode
            if (code in 200..299 || code == 206) {
                val contentType = conn.contentType.orEmpty().lowercase(Locale.US)
                !contentType.contains("text/html")
            } else {
                false
            }
        } catch (_: Exception) {
            false
        } finally {
            try {
                conn?.disconnect()
            } catch (_: Exception) {
            }
        }
    }

    private fun parseCommaSeparatedSurahs(raw: String): List<Long> =
        raw.split(",")
            .mapNotNull { it.trim().toLongOrNull() }
            .filter { it in 1L..114L }
            .distinct()
            .sorted()

    private fun ensureTrailingSlash(url: String): String =
        if (url.endsWith("/")) url else "$url/"

    private fun normalizeComparableKey(url: String): String {
        val cleaned = ensureTrailingSlash(url.trim())
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .lowercase(Locale.US)
        return cleaned
    }

    private fun extractPathSlug(url: String): String? {
        return try {
            val path = URL(ensureTrailingSlash(url.trim())).path.lowercase(Locale.US).trim('/')
            if (path.isBlank()) null else "/$path/"
        } catch (_: Exception) {
            null
        }
    }
}
