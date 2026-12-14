package com.example.audio

import android.content.Context
import android.net.Uri
import com.example.data.DownloadedSurahRecord
import com.example.data.PlayableSurahTrack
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

class OfflineDownloadsManager(context: Context) {

    private val appContext = context.applicationContext
    private val storageDir = File(appContext.filesDir, "offline_surahs").apply { mkdirs() }
    private val indexFile = File(appContext.filesDir, "offline_surahs_index.json")
    private val mutex = Mutex()

    private val _downloads = MutableStateFlow<List<DownloadedSurahRecord>>(loadIndexSync())
    val downloads: StateFlow<List<DownloadedSurahRecord>> = _downloads.asStateFlow()

    /** Map of trackId -> percentage 0..100 for active downloads */
    private val _activeProgress = MutableStateFlow<Map<String, Int>>(emptyMap())
    val activeProgress: StateFlow<Map<String, Int>> = _activeProgress.asStateFlow()

    fun isDownloaded(trackId: String): Boolean {
        val record = _downloads.value.firstOrNull { it.trackId == trackId } ?: return false
        return File(record.localFilePath).exists()
    }

    fun getLocalUriIfAvailable(trackId: String): String? {
        val record = _downloads.value.firstOrNull { it.trackId == trackId } ?: return null
        val file = File(record.localFilePath)
        return if (file.exists() && file.length() > 0L) Uri.fromFile(file).toString() else null
    }

    suspend fun downloadTrackInApp(track: PlayableSurahTrack): Result<DownloadedSurahRecord> = withContext(Dispatchers.IO) {
        val existing = _downloads.value.firstOrNull { it.trackId == track.trackId }
        if (existing != null && File(existing.localFilePath).exists()) {
            return@withContext Result.success(existing)
        }

        val safeId = track.trackId.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val tempFile = File(storageDir, "$safeId.part")
        val finalFile = File(storageDir, "$safeId.mp3")

        updateProgress(track.trackId, 0)

        try {
            if (track.audioUrl.startsWith("content://") || track.audioUrl.startsWith("file://")) {
                val uri = Uri.parse(track.audioUrl)
                val inputStream = appContext.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("Cannot open local audio source.")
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
                updateProgress(track.trackId, 100)
            } else {
                var connection: HttpURLConnection? = null
                try {
                    var currentUrl = track.audioUrl
                    var redirects = 0
                    while (redirects < 4) {
                        val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                            connectTimeout = 20_000
                            readTimeout = 30_000
                            instanceFollowRedirects = false
                            setRequestProperty("User-Agent", "Sakinah-Android/1.1")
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
                    var lastReportedPct = 0

                    activeConn.inputStream.use { input ->
                        tempFile.outputStream().use { output ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                output.write(buffer, 0, read)
                                downloadedBytes += read
                                if (totalBytes > 0L) {
                                    val pct = ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(1, 99)
                                    if (pct != lastReportedPct) {
                                        lastReportedPct = pct
                                        updateProgress(track.trackId, pct)
                                    }
                                } else {
                                    // Unknown content-length: advance smooth indeterminate scale 10..95
                                    val synthetic = (10 + ((downloadedBytes / 65536L) % 85)).toInt()
                                    if (synthetic != lastReportedPct) {
                                        lastReportedPct = synthetic
                                        updateProgress(track.trackId, synthetic)
                                    }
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

            val record = DownloadedSurahRecord(
                trackId = track.trackId,
                reciterId = track.reciterId,
                reciterName = track.reciterName,
                reciterArabicName = track.reciterArabicName,
                surahNumber = track.surahInfo.number,
                surahEnglishName = track.surahInfo.englishName,
                surahArabicName = track.surahInfo.arabicName,
                customTitle = track.customTitle,
                localFilePath = finalFile.absolutePath,
                fileSizeBytes = finalFile.length(),
                downloadedAtMillis = System.currentTimeMillis()
            )

            mutex.withLock {
                val updated = _downloads.value
                    .filterNot { it.trackId == track.trackId }
                    .toMutableList()
                updated.add(0, record)
                persistIndexSync(updated)
                _downloads.value = updated
            }
            updateProgress(track.trackId, 100)
            clearProgress(track.trackId)
            Result.success(record)
        } catch (e: Exception) {
            try { tempFile.delete() } catch (_: Exception) {}
            clearProgress(track.trackId)
            Result.failure(e)
        }
    }

    suspend fun deleteDownload(trackId: String): Boolean = withContext(Dispatchers.IO) {
        mutex.withLock {
            val target = _downloads.value.firstOrNull { it.trackId == trackId } ?: return@withContext false
            try {
                File(target.localFilePath).delete()
            } catch (_: Exception) {
            }
            val updated = _downloads.value.filterNot { it.trackId == trackId }
            persistIndexSync(updated)
            _downloads.value = updated
            true
        }
    }

    suspend fun clearAllDownloads() = withContext(Dispatchers.IO) {
        mutex.withLock {
            _downloads.value.forEach { record ->
                try { File(record.localFilePath).delete() } catch (_: Exception) {}
            }
            persistIndexSync(emptyList())
            _downloads.value = emptyList()
        }
    }

    private fun updateProgress(trackId: String, pct: Int) {
        val next = _activeProgress.value.toMutableMap()
        next[trackId] = pct.coerceIn(0, 100)
        _activeProgress.value = next
    }

    private fun clearProgress(trackId: String) {
        val next = _activeProgress.value.toMutableMap()
        next.remove(trackId)
        _activeProgress.value = next
    }

    private fun loadIndexSync(): List<DownloadedSurahRecord> {
        if (!indexFile.exists()) return emptyList()
        return try {
            val raw = indexFile.readText()
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val path = o.optString("localFilePath")
                    if (path.isBlank() || !File(path).exists()) continue
                    add(
                        DownloadedSurahRecord(
                            trackId = o.optString("trackId"),
                            reciterId = o.optString("reciterId"),
                            reciterName = o.optString("reciterName"),
                            reciterArabicName = o.optString("reciterArabicName"),
                            surahNumber = o.optInt("surahNumber"),
                            surahEnglishName = o.optString("surahEnglishName"),
                            surahArabicName = o.optString("surahArabicName"),
                            customTitle = o.optString("customTitle").takeIf { it.isNotBlank() },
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

    private fun persistIndexSync(records: List<DownloadedSurahRecord>) {
        try {
            val arr = JSONArray()
            records.forEach { r ->
                arr.put(JSONObject().apply {
                    put("trackId", r.trackId)
                    put("reciterId", r.reciterId)
                    put("reciterName", r.reciterName)
                    put("reciterArabicName", r.reciterArabicName)
                    put("surahNumber", r.surahNumber)
                    put("surahEnglishName", r.surahEnglishName)
                    put("surahArabicName", r.surahArabicName)
                    put("customTitle", r.customTitle ?: "")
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

fun formatFileSizeLabel(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) "%.1f MB".format(mb) else "${(bytes / 1024L).coerceAtLeast(1L)} KB"
}
