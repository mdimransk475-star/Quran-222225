package com.example.audio

import android.content.Context
import android.net.Uri
import com.example.data.DownloadedEpisodeRecord
import com.example.data.SeriesEpisode
import com.example.data.StorySeries
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Separate offline episode storage manager for Stories & Podcasts so the existing
 * Surah OfflineDownloadsManager and Surah offline storage remain completely untouched.
 */
class EpisodeOfflineManager(context: Context) {

    private val appContext = context.applicationContext
    private val storageDir = File(appContext.filesDir, "offline_episodes").apply { mkdirs() }
    private val indexFile = File(appContext.filesDir, "offline_episodes_index.json")
    private val mutex = Mutex()

    private val _downloads = MutableStateFlow<List<DownloadedEpisodeRecord>>(loadIndexSync())
    val downloads: StateFlow<List<DownloadedEpisodeRecord>> = _downloads.asStateFlow()

    private val _activeProgress = MutableStateFlow<Map<String, Int>>(emptyMap())
    val activeProgress: StateFlow<Map<String, Int>> = _activeProgress.asStateFlow()

    fun isDownloaded(episodeId: String): Boolean {
        val record = _downloads.value.firstOrNull { it.episodeId == episodeId } ?: return false
        return File(record.localFilePath).exists()
    }

    fun getLocalUriIfAvailable(episodeId: String): String? {
        val record = _downloads.value.firstOrNull { it.episodeId == episodeId } ?: return null
        val file = File(record.localFilePath)
        return if (file.exists() && file.length() > 0L) Uri.fromFile(file).toString() else null
    }

    suspend fun downloadEpisode(series: StorySeries, episode: SeriesEpisode): Result<DownloadedEpisodeRecord> =
        withContext(Dispatchers.IO) {
            val existing = _downloads.value.firstOrNull { it.episodeId == episode.id }
            if (existing != null && File(existing.localFilePath).exists()) {
                return@withContext Result.success(existing)
            }
            if (episode.audioUrl.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Episode has no audio URL."))
            }

            val safeId = episode.id.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val ext = episode.audioUrl.substringAfterLast('.', "mp3")
                .substringBefore('?')
                .lowercase()
                .takeIf { it in setOf("mp3", "m4a", "wav", "ogg", "aac") } ?: "mp3"
            val tempFile = File(storageDir, "$safeId.part")
            val finalFile = File(storageDir, "$safeId.$ext")

            updateProgress(episode.id, 1)

            try {
                if (episode.audioUrl.startsWith("content://") || episode.audioUrl.startsWith("file://")) {
                    val uri = Uri.parse(episode.audioUrl)
                    val inputStream = appContext.contentResolver.openInputStream(uri)
                        ?: throw IllegalStateException("Cannot open local episode audio.")
                    inputStream.use { input ->
                        tempFile.outputStream().use { output ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                output.write(buffer, 0, read)
                            }
                        }
                    }
                    updateProgress(episode.id, 100)
                } else {
                    var connection: HttpURLConnection? = null
                    try {
                        var currentUrl = episode.audioUrl
                        var redirects = 0
                        while (redirects < 4) {
                            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                                connectTimeout = 20_000
                                readTimeout = 30_000
                                instanceFollowRedirects = false
                                setRequestProperty("User-Agent", "Sakinah-Android/1.2")
                            }
                            val code = conn.responseCode
                            if (code in 300..399) {
                                val location = conn.getHeaderField("Location")
                                conn.disconnect()
                                if (location.isNullOrBlank()) throw IllegalStateException("Redirect missing target URL")
                                currentUrl = URL(URL(currentUrl), location).toString()
                                redirects++
                                continue
                            }
                            connection = conn
                            break
                        }
                        val activeConn = connection ?: throw IllegalStateException("Too many HTTP redirects")
                        val status = activeConn.responseCode
                        if (status !in 200..299) {
                            throw IllegalStateException("Server returned HTTP $status")
                        }
                        val totalBytes = activeConn.contentLengthLong.takeIf { it > 0L } ?: -1L
                        var downloadedBytes = 0L
                        var lastPct = 1

                        activeConn.inputStream.use { input ->
                            tempFile.outputStream().use { output ->
                                val buffer = ByteArray(16 * 1024)
                                while (true) {
                                    val read = input.read(buffer)
                                    if (read <= 0) break
                                    output.write(buffer, 0, read)
                                    downloadedBytes += read
                                    val pct = if (totalBytes > 0L) {
                                        ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(1, 99)
                                    } else {
                                        (10 + ((downloadedBytes / 65536L) % 85)).toInt()
                                    }
                                    if (pct != lastPct) {
                                        lastPct = pct
                                        updateProgress(episode.id, pct)
                                    }
                                }
                            }
                        }
                    } finally {
                        connection?.disconnect()
                    }
                }

                if (finalFile.exists()) finalFile.delete()
                if (!tempFile.renameTo(finalFile)) {
                    tempFile.copyTo(finalFile, overwrite = true)
                    tempFile.delete()
                }

                val record = DownloadedEpisodeRecord(
                    episodeId = episode.id,
                    seriesId = series.id,
                    seriesTitle = series.title,
                    episodeNumber = episode.episodeNumber,
                    episodeTitle = episode.title,
                    narrator = series.narrator,
                    coverUrl = episode.effectiveArtworkUrl(series),
                    durationLabel = episode.durationLabel,
                    localFilePath = finalFile.absolutePath,
                    fileSizeBytes = finalFile.length(),
                    downloadedAtMillis = System.currentTimeMillis()
                )

                mutex.withLock {
                    val updated = _downloads.value
                        .filterNot { it.episodeId == episode.id }
                        .toMutableList()
                    updated.add(0, record)
                    persistIndexSync(updated)
                    _downloads.value = updated
                }
                clearProgress(episode.id)
                Result.success(record)
            } catch (e: Exception) {
                try { tempFile.delete() } catch (_: Exception) {}
                clearProgress(episode.id)
                Result.failure(e)
            }
        }

    suspend fun deleteDownload(episodeId: String): Boolean = withContext(Dispatchers.IO) {
        mutex.withLock {
            val target = _downloads.value.firstOrNull { it.episodeId == episodeId } ?: return@withContext false
            try { File(target.localFilePath).delete() } catch (_: Exception) {}
            val updated = _downloads.value.filterNot { it.episodeId == episodeId }
            persistIndexSync(updated)
            _downloads.value = updated
            true
        }
    }

    private fun updateProgress(episodeId: String, pct: Int) {
        val next = _activeProgress.value.toMutableMap()
        next[episodeId] = pct.coerceIn(0, 100)
        _activeProgress.value = next
    }

    private fun clearProgress(episodeId: String) {
        val next = _activeProgress.value.toMutableMap()
        next.remove(episodeId)
        _activeProgress.value = next
    }

    private fun loadIndexSync(): List<DownloadedEpisodeRecord> {
        if (!indexFile.exists()) return emptyList()
        return try {
            val arr = JSONArray(indexFile.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val path = o.optString("localFilePath")
                    if (path.isBlank() || !File(path).exists()) continue
                    add(
                        DownloadedEpisodeRecord(
                            episodeId = o.optString("episodeId"),
                            seriesId = o.optString("seriesId"),
                            seriesTitle = o.optString("seriesTitle"),
                            episodeNumber = o.optLong("episodeNumber", 1L),
                            episodeTitle = o.optString("episodeTitle"),
                            narrator = o.optString("narrator"),
                            coverUrl = o.optString("coverUrl").takeIf { it.isNotBlank() },
                            durationLabel = o.optString("durationLabel").takeIf { it.isNotBlank() },
                            localFilePath = path,
                            fileSizeBytes = o.optLong("fileSizeBytes", File(path).length()),
                            downloadedAtMillis = o.optLong("downloadedAtMillis", 0L)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistIndexSync(records: List<DownloadedEpisodeRecord>) {
        try {
            val arr = JSONArray()
            records.forEach { r ->
                arr.put(JSONObject().apply {
                    put("episodeId", r.episodeId)
                    put("seriesId", r.seriesId)
                    put("seriesTitle", r.seriesTitle)
                    put("episodeNumber", r.episodeNumber)
                    put("episodeTitle", r.episodeTitle)
                    put("narrator", r.narrator)
                    put("coverUrl", r.coverUrl ?: "")
                    put("durationLabel", r.durationLabel ?: "")
                    put("localFilePath", r.localFilePath)
                    put("fileSizeBytes", r.fileSizeBytes)
                    put("downloadedAtMillis", r.downloadedAtMillis)
                })
            }
            indexFile.writeText(arr.toString())
        } catch (_: Exception) {
        }
    }
}
