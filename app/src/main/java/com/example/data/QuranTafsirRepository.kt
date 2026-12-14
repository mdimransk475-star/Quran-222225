package com.example.data

import android.content.Context
import android.os.Build
import android.text.Html
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

enum class QuranReaderLanguage(val code: String, val shortLabel: String) {
    ENGLISH("en", "EN"),
    BENGALI("bn", "বাংলা");

    companion object {
        fun fromCode(code: String?): QuranReaderLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ENGLISH
    }
}

enum class QuranReaderMode(val code: String, val label: String) {
    TRANSLATION("translation", "Quran"),
    TAFSIR("tafsir", "Tafsir");

    companion object {
        fun fromCode(code: String?): QuranReaderMode =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: TRANSLATION
    }
}

data class SurahAyahItem(
    val numberInSurah: Int,
    val arabicText: String,
    val englishTranslation: String,
    val englishMaududi: String? = null,
    val bengaliTranslation: String? = null,
    val tafsirEnglish: String? = null,
    val tafsirBengali: String? = null
) {
    fun resolveDisplayText(language: QuranReaderLanguage, mode: QuranReaderMode): String {
        return when (mode) {
            QuranReaderMode.TRANSLATION -> when (language) {
                QuranReaderLanguage.ENGLISH -> englishTranslation.ifBlank { englishMaududi.orEmpty() }
                QuranReaderLanguage.BENGALI -> bengaliTranslation?.takeIf { it.isNotBlank() }
                    ?: englishTranslation
            }
            QuranReaderMode.TAFSIR -> when (language) {
                QuranReaderLanguage.ENGLISH -> tafsirEnglish?.takeIf { it.isNotBlank() }
                    ?: englishMaududi?.takeIf { it.isNotBlank() }
                    ?: englishTranslation
                QuranReaderLanguage.BENGALI -> tafsirBengali?.takeIf { it.isNotBlank() }
                    ?: bengaliTranslation?.takeIf { it.isNotBlank() }
                    ?: tafsirEnglish?.takeIf { it.isNotBlank() }
                    ?: englishTranslation
            }
        }
    }
}

data class SurahReaderPayload(
    val surahNumber: Int,
    val arabicName: String,
    val englishName: String,
    val englishMeaning: String,
    val revelationType: String,
    val ayahs: List<SurahAyahItem>
) {
    val hasBengali: Boolean
        get() = ayahs.any { !it.bengaliTranslation.isNullOrBlank() || !it.tafsirBengali.isNullOrBlank() }

    val hasScholarlyTafsirEnglish: Boolean
        get() = ayahs.any { !it.tafsirEnglish.isNullOrBlank() }

    val hasScholarlyTafsirBengali: Boolean
        get() = ayahs.any { !it.tafsirBengali.isNullOrBlank() }
}

data class ExactVerseTimestamp(
    val verseKey: String,
    val numberInSurah: Int,
    val timestampFromMs: Long,
    val timestampToMs: Long
)

/**
 * Fetches verified Quran Arabic Uthmani verses and translations strictly from Al-Quran Cloud
 * (`quran-uthmani,bn.bengali,en.sahih,en.maududi`) and authentic scholarly Tafsir Ibn Kathir
 * from Quran.com v4 (`169` English, `164` Bengali), with clean HTML stripping and automatic
 * fallback to `en.maududi` / `bn.bengali`. Never uses AI-generated text.
 */
class QuranTafsirRepository(context: Context) {
    private val cacheDir = File(context.applicationContext.cacheDir, "quran_surah_cache").apply { mkdirs() }
    private val memoryCache = ConcurrentHashMap<Int, SurahReaderPayload>()
    private val exactTimestampsMemoryCache = ConcurrentHashMap<String, List<ExactVerseTimestamp>>()

    fun getCachedIfAvailable(surahNumber: Int): SurahReaderPayload? {
        memoryCache[surahNumber]?.let { return it }
        val file = File(cacheDir, "surah_v2_$surahNumber.json")
        if (!file.exists()) return null
        return runCatching {
            val decoded = decodeCachedJson(file.readText())
            if (decoded != null && decoded.ayahs.isNotEmpty()) {
                memoryCache[surahNumber] = decoded
                decoded
            } else {
                null
            }
        }.getOrNull()
    }

    suspend fun getSurahReaderData(
        surahNumber: Int,
        forceRefresh: Boolean = false
    ): Result<SurahReaderPayload> {
        val safeNumber = surahNumber.coerceIn(1, 114)
        if (!forceRefresh) {
            getCachedIfAvailable(safeNumber)?.let { cached ->
                return Result.success(cached)
            }
        }

        return withContext(Dispatchers.IO) {
            try {
                coroutineScope {
                    val versesDeferred = async { fetchAlQuranCloudSurah(safeNumber) }
                    val tafsirEnDeferred = async {
                        runCatching { fetchQuranComChapterTafsir(tafsirId = 169, surahNumber = safeNumber) }
                            .getOrDefault(emptyMap())
                    }
                    val tafsirBnDeferred = async {
                        runCatching { fetchQuranComChapterTafsir(tafsirId = 164, surahNumber = safeNumber) }
                            .getOrDefault(emptyMap())
                    }

                    val basePayload = versesDeferred.await()
                    val tafsirEnMap = tafsirEnDeferred.await()
                    val tafsirBnMap = tafsirBnDeferred.await()

                    val mergedAyahs = basePayload.ayahs.map { ayah ->
                        val ibnKathirEn = tafsirEnMap[ayah.numberInSurah]?.takeIf { it.isNotBlank() }
                        val ibnKathirBn = tafsirBnMap[ayah.numberInSurah]?.takeIf { it.isNotBlank() }
                        ayah.copy(
                            tafsirEnglish = ibnKathirEn ?: ayah.englishMaududi,
                            tafsirBengali = ibnKathirBn ?: ayah.bengaliTranslation
                        )
                    }
                    val finalPayload = basePayload.copy(ayahs = mergedAyahs)
                    memoryCache[safeNumber] = finalPayload
                    persistToDisk(finalPayload)
                    Result.success(finalPayload)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    private fun fetchAlQuranCloudSurah(surahNumber: Int): SurahReaderPayload {
        val editionAttempts = listOf(
            "quran-uthmani,bn.bengali,en.sahih,en.maududi",
            "quran-uthmani,bn.bengali,en.sahih",
            "quran-uthmani,en.sahih"
        )
        var lastError: Exception? = null
        for (editions in editionAttempts) {
            try {
                val endpoint = "https://api.alquran.cloud/v1/surah/$surahNumber/editions/$editions"
                val rawJson = fetchUrlText(endpoint)
                val parsed = parseAlQuranCloudResponse(surahNumber, rawJson)
                if (parsed != null && parsed.ayahs.isNotEmpty()) {
                    return parsed
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw (lastError ?: IllegalStateException("Unable to load Surah verses."))
    }

    /**
     * Fetches authentic scholarly Tafsir from Quran.com v4 API (`169` = Ibn Kathir English,
     * `164` = Ibn Kathir Bengali), transparently traversing pagination if a chapter spans
     * multiple pages and stripping all HTML tags cleanly.
     */
    private fun fetchQuranComChapterTafsir(
        tafsirId: Int,
        surahNumber: Int
    ): Map<Int, String> {
        val result = HashMap<Int, String>()
        var page = 1
        var guard = 0
        while (guard < 10) {
            guard++
            val endpoint =
                "https://api.quran.com/api/v4/tafsirs/$tafsirId/by_chapter/$surahNumber?per_page=300&page=$page"
            val rawJson = fetchUrlText(endpoint, readTimeoutMs = 10_000)
            val root = JSONObject(rawJson)
            val arr = root.optJSONArray("tafsirs") ?: break
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val rawHtml = item.optString("text", "")
                val cleaned = stripHtmlCleanly(rawHtml)
                if (cleaned.isBlank()) continue

                val verseKey = item.optString("verse_key", "")
                val ayahNum = verseKey.substringAfter(':', "").toIntOrNull()
                if (ayahNum != null && ayahNum > 0) {
                    result[ayahNum] = cleaned
                }
                // Handle grouped verse ranges if Quran.com returns verses map/array
                val versesObj = item.optJSONObject("verses")
                if (versesObj != null) {
                    val keys = versesObj.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val groupedNum = key.substringAfter(':', "").toIntOrNull()
                        if (groupedNum != null && groupedNum > 0 && !result.containsKey(groupedNum)) {
                            result[groupedNum] = cleaned
                        }
                    }
                }
            }
            val pagination = root.optJSONObject("pagination")
            val nextPage = if (pagination != null && !pagination.isNull("next_page")) {
                pagination.optInt("next_page", -1)
            } else {
                -1
            }
            if (nextPage <= page) break
            page = nextPage
        }
        return result
    }

    private fun stripHtmlCleanly(rawHtml: String): String {
        if (rawHtml.isBlank()) return ""
        val withLineBreaks = rawHtml
            .replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("(?i)</p>\\s*<p[^>]*>"), "\n\n")
            .replace(Regex("(?i)</?(?:h[1-6]|div|li|p)[^>]*>"), "\n")

        val decoded = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                Html.fromHtml(withLineBreaks, Html.FROM_HTML_MODE_LEGACY).toString()
            } else {
                @Suppress("DEPRECATION")
                Html.fromHtml(withLineBreaks).toString()
            }
        }.getOrElse {
            withLineBreaks.replace(Regex("<[^>]+>"), " ")
        }

        return decoded
            .replace('\u00A0', ' ')
            .replace(Regex("[ \\t\\x0B\\f\\r]+"), " ")
            .replace(Regex(" *\\n *"), "\n")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    private fun fetchUrlText(endpoint: String, readTimeoutMs: Int = 12_000): String {
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = readTimeoutMs
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "SakinahAndroid/1.1")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code from $endpoint")
            }
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun parseAlQuranCloudResponse(surahNumber: Int, rawJson: String): SurahReaderPayload? {
        val root = JSONObject(rawJson)
        if (root.optInt("code", 0) != 200) return null
        val dataArr = root.optJSONArray("data") ?: return null
        if (dataArr.length() == 0) return null

        var arabicEdition: JSONObject? = null
        var englishSahihEdition: JSONObject? = null
        var englishMaududiEdition: JSONObject? = null
        var bengaliEdition: JSONObject? = null

        for (i in 0 until dataArr.length()) {
            val item = dataArr.optJSONObject(i) ?: continue
            val editionId = item.optJSONObject("edition")?.optString("identifier", "").orEmpty()
            when {
                editionId.startsWith("quran-") -> arabicEdition = item
                editionId == "en.sahih" -> englishSahihEdition = item
                editionId == "en.maududi" -> englishMaududiEdition = item
                editionId.startsWith("en.") && englishSahihEdition == null -> englishSahihEdition = item
                editionId.startsWith("bn.") -> bengaliEdition = item
            }
        }

        val primary = arabicEdition ?: dataArr.optJSONObject(0) ?: return null
        val arabicAyahs = primary.optJSONArray("ayahs") ?: return null
        val englishMap = buildAyahTextMap(englishSahihEdition?.optJSONArray("ayahs"))
        val maududiMap = buildAyahTextMap(englishMaududiEdition?.optJSONArray("ayahs"))
        val bengaliMap = buildAyahTextMap(bengaliEdition?.optJSONArray("ayahs"))

        val fallbackInfo = SurahCatalog.getByNumber(surahNumber)
        val ayahs = buildList {
            for (i in 0 until arabicAyahs.length()) {
                val ayahObj = arabicAyahs.optJSONObject(i) ?: continue
                val numInSurah = ayahObj.optInt("numberInSurah", i + 1)
                val rawArabic = ayahObj.optString("text", "").trim()
                val cleanedArabic = stripLeadingBismillahIfNeeded(
                    surahNumber = surahNumber,
                    ayahNumber = numInSurah,
                    text = rawArabic
                )
                add(
                    SurahAyahItem(
                        numberInSurah = numInSurah,
                        arabicText = cleanedArabic.ifBlank { rawArabic },
                        englishTranslation = (englishMap[numInSurah] ?: maududiMap[numInSurah]).orEmpty().trim(),
                        englishMaududi = maududiMap[numInSurah]?.trim()?.takeIf { it.isNotBlank() },
                        bengaliTranslation = bengaliMap[numInSurah]?.trim()?.takeIf { it.isNotBlank() }
                    )
                )
            }
        }

        return SurahReaderPayload(
            surahNumber = surahNumber,
            arabicName = primary.optString("name").ifBlank { fallbackInfo.arabicName },
            englishName = primary.optString("englishName").ifBlank { fallbackInfo.englishName },
            englishMeaning = primary.optString("englishNameTranslation").ifBlank { fallbackInfo.meaning },
            revelationType = primary.optString("revelationType").ifBlank { fallbackInfo.revelationType },
            ayahs = ayahs
        )
    }

    private fun buildAyahTextMap(arr: JSONArray?): Map<Int, String> {
        if (arr == null) return emptyMap()
        val map = HashMap<Int, String>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val num = obj.optInt("numberInSurah", i + 1)
            val txt = obj.optString("text", "").trim()
            if (txt.isNotBlank()) map[num] = txt
        }
        return map
    }

    /**
     * Strips leading Uthmani Bismillah up to the end of `ٱلرَّحِيمِ` / `الرَّحِيمِ` on Ayah 1
     * for all Surahs except Surah 1 (Al-Fatihah) and Surah 9 (At-Tawbah), only if valid Arabic
     * text remains (e.g., Surah Al-Baqarah 2:1 becomes strictly `الٓمٓ`).
     */
    private fun stripLeadingBismillahIfNeeded(
        surahNumber: Int,
        ayahNumber: Int,
        text: String
    ): String {
        if (surahNumber == 1 || surahNumber == 9 || ayahNumber != 1) return text
        val trimmed = text.trimStart('\uFEFF', ' ', '\t', '\n')
        val match = BISMILLAH_END_REGEX.find(trimmed)
        if (match != null) {
            val remainder = trimmed.substring(match.range.last + 1).trim()
            if (remainder.any { it in '\u0600'..'\u06FF' }) {
                return remainder
            }
        }
        return trimmed
    }

    private fun persistToDisk(payload: SurahReaderPayload) {
        runCatching {
            val root = JSONObject().apply {
                put("surahNumber", payload.surahNumber)
                put("arabicName", payload.arabicName)
                put("englishName", payload.englishName)
                put("englishMeaning", payload.englishMeaning)
                put("revelationType", payload.revelationType)
                put("ayahs", JSONArray().apply {
                    payload.ayahs.forEach { ayah ->
                        put(JSONObject().apply {
                            put("n", ayah.numberInSurah)
                            put("ar", ayah.arabicText)
                            put("en", ayah.englishTranslation)
                            put("md", ayah.englishMaududi.orEmpty())
                            put("bn", ayah.bengaliTranslation.orEmpty())
                            put("tfe", ayah.tafsirEnglish.orEmpty())
                            put("tfb", ayah.tafsirBengali.orEmpty())
                        })
                    }
                })
            }
            File(cacheDir, "surah_v2_${payload.surahNumber}.json").writeText(root.toString())
        }
    }

    private fun decodeCachedJson(raw: String): SurahReaderPayload? {
        if (raw.isBlank()) return null
        val root = JSONObject(raw)
        val surahNumber = root.optInt("surahNumber", 0)
        if (surahNumber !in 1..114) return null
        val arr = root.optJSONArray("ayahs") ?: return null
        val ayahs = buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val numInSurah = o.optInt("n", i + 1)
                val rawAr = o.optString("ar", "")
                add(
                    SurahAyahItem(
                        numberInSurah = numInSurah,
                        arabicText = stripLeadingBismillahIfNeeded(surahNumber, numInSurah, rawAr),
                        englishTranslation = o.optString("en", ""),
                        englishMaududi = o.optString("md", "").takeIf { it.isNotBlank() },
                        bengaliTranslation = o.optString("bn", "").takeIf { it.isNotBlank() },
                        tafsirEnglish = o.optString("tfe", "").takeIf { it.isNotBlank() },
                        tafsirBengali = o.optString("tfb", "").takeIf { it.isNotBlank() }
                    )
                )
            }
        }
        return SurahReaderPayload(
            surahNumber = surahNumber,
            arabicName = root.optString("arabicName"),
            englishName = root.optString("englishName"),
            englishMeaning = root.optString("englishMeaning"),
            revelationType = root.optString("revelationType"),
            ayahs = ayahs
        )
    }

    fun getCachedExactTimestamps(
        reciterName: String,
        surahNumber: Int
    ): List<ExactVerseTimestamp>? {
        val recitationId = resolveQuranComRecitationId(reciterName) ?: return null
        val safeSurah = surahNumber.coerceIn(1, 114)
        val cacheKey = "${recitationId}_$safeSurah"
        exactTimestampsMemoryCache[cacheKey]?.let { return it }

        val file = File(cacheDir, "timings_v1_$cacheKey.json")
        if (!file.exists()) return null
        return runCatching {
            val decoded = decodeCachedTimestamps(file.readText())
            if (decoded.isNotEmpty()) {
                exactTimestampsMemoryCache[cacheKey] = decoded
                decoded
            } else {
                null
            }
        }.getOrNull()
    }

    /**
     * Fetches exact per-verse millisecond timestamps (`timestamp_from`, `timestamp_to`)
     * from Quran.com v4 (`https://api.quran.com/api/v4/chapter_recitations/{recitationId}/{surahNumber}`)
     * for supported full-Surah reciters, caching both in memory and disk for instant reciter switching.
     */
    suspend fun getExactTimestampsForReciter(
        reciterName: String,
        surahNumber: Int
    ): List<ExactVerseTimestamp> {
        val recitationId = resolveQuranComRecitationId(reciterName) ?: return emptyList()
        val safeSurah = surahNumber.coerceIn(1, 114)
        val cacheKey = "${recitationId}_$safeSurah"

        getCachedExactTimestamps(reciterName, safeSurah)?.let { return it }

        return withContext(Dispatchers.IO) {
            try {
                val endpoints = listOf(
                    "https://api.quran.com/api/v4/chapter_recitations/$recitationId/$safeSurah?segments=true",
                    "https://api.quran.com/api/v4/chapter_recitations/$recitationId/$safeSurah"
                )
                for (endpoint in endpoints) {
                    val parsed = runCatching {
                        val raw = fetchUrlText(endpoint, readTimeoutMs = 9_000)
                        parseQuranComChapterTimestamps(safeSurah, raw)
                    }.getOrDefault(emptyList())
                    if (parsed.isNotEmpty()) {
                        exactTimestampsMemoryCache[cacheKey] = parsed
                        persistTimestampsToDisk(cacheKey, parsed)
                        return@withContext parsed
                    }
                }
                emptyList()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                emptyList()
            }
        }
    }

    private fun parseQuranComChapterTimestamps(
        surahNumber: Int,
        rawJson: String
    ): List<ExactVerseTimestamp> {
        if (rawJson.isBlank()) return emptyList()
        val root = JSONObject(rawJson)
        val audioFile = root.optJSONObject("audio_file")
        val arr = audioFile?.optJSONArray("timestamps")
            ?: root.optJSONArray("timestamps")
            ?: return emptyList()

        val result = ArrayList<ExactVerseTimestamp>(arr.length())
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val verseKey = item.optString("verse_key", "").trim()
            val ayahNum = verseKey.substringAfter(':', "").toIntOrNull()
                ?: (i + 1)
            val fromMs = item.optLong("timestamp_from", -1L)
            val toMs = item.optLong("timestamp_to", -1L)
            if (fromMs >= 0L && toMs >= fromMs) {
                val normalizedKey = if (verseKey.contains(':')) verseKey else "$surahNumber:$ayahNum"
                result.add(
                    ExactVerseTimestamp(
                        verseKey = normalizedKey,
                        numberInSurah = ayahNum,
                        timestampFromMs = fromMs,
                        timestampToMs = toMs
                    )
                )
            }
        }
        return result.sortedBy { it.numberInSurah }
    }

    private fun persistTimestampsToDisk(cacheKey: String, items: List<ExactVerseTimestamp>) {
        runCatching {
            val arr = JSONArray().apply {
                items.forEach { ts ->
                    put(JSONObject().apply {
                        put("k", ts.verseKey)
                        put("n", ts.numberInSurah)
                        put("f", ts.timestampFromMs)
                        put("t", ts.timestampToMs)
                    })
                }
            }
            File(cacheDir, "timings_v1_$cacheKey.json").writeText(arr.toString())
        }
    }

    private fun decodeCachedTimestamps(raw: String): List<ExactVerseTimestamp> {
        if (raw.isBlank()) return emptyList()
        val arr = JSONArray(raw)
        val list = ArrayList<ExactVerseTimestamp>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val from = o.optLong("f", -1L)
            val to = o.optLong("t", -1L)
            if (from >= 0L && to >= from) {
                list.add(
                    ExactVerseTimestamp(
                        verseKey = o.optString("k", ""),
                        numberInSurah = o.optInt("n", i + 1),
                        timestampFromMs = from,
                        timestampToMs = to
                    )
                )
            }
        }
        return list
    }

    companion object {
        // Matches Uthmani or standard Bismillah ending with ٱلرَّحِيمِ / الرَّحِيمِ regardless of shadda/fatha ordering
        private val BISMILLAH_END_REGEX = Regex(
            "^[\\s\\S]{0,90}?(?:[ٱا]لر[\\u064B-\\u065F\\u0670]*ح[\\u064B-\\u065F\\u0670]*ي[\\u064B-\\u065F\\u0670]*م[\\u064B-\\u065F\\u0670]*)\\s*"
        )

        /**
         * Matches supported full-Surah reciters by name to Quran.com v4 recitation IDs:
         * Alafasy: 7, Sudais: 3, Shuraim: 10, Ghamdi: 13, Muaiqly: 14,
         * Husary: 6, Minshawi: 9, Abdul Basit: 2, Shatri: 4, Rifai: 5.
         */
        fun resolveQuranComRecitationId(reciterName: String): Int? {
            val norm = reciterName.trim().lowercase()
            if (norm.isEmpty()) return null
            return when {
                norm.contains("alafasy") || norm.contains("afasy") || norm.contains("mishary") -> 7
                norm.contains("sudais") -> 3
                norm.contains("shuraim") -> 10
                norm.contains("ghamdi") || norm.contains("ghamidi") -> 13
                norm.contains("muaiqly") || norm.contains("muayqili") || norm.contains("mueaqly") || norm.contains("maher") -> 14
                norm.contains("husary") || norm.contains("hussary") || norm.contains("hosary") -> 6
                norm.contains("minshawi") || norm.contains("menshawi") -> 9
                norm.contains("abdul basit") || norm.contains("abdulbasit") || norm.contains("abd al-basit") || norm.contains("abdelbasset") || norm.contains("basit") -> 2
                norm.contains("shatri") || norm.contains("shatree") -> 4
                norm.contains("rifai") || norm.contains("rifa'i") || norm.contains("rifaie") -> 5
                else -> null
            }
        }
    }
}
