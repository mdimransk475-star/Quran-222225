package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val role: String = "listener",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminRecord(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Reciter(
    @DocumentId val id: String = "",
    val name: String = "",
    val arabicName: String = "",
    val country: String = "",
    val bio: String = "",
    val photoUrl: String? = null,
    val serverBaseUrl: String = "",
    val availableSurahs: List<Long> = emptyList(),
    val orderIndex: Long = 0L,
    val published: Boolean = true,
    val reciterStatus: String = RECITER_STATUS_STANDARD,
    val upcomingNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val normalizedStatus: String
        get() = when (reciterStatus.trim().uppercase()) {
            RECITER_STATUS_NEW -> RECITER_STATUS_NEW
            RECITER_STATUS_UPCOMING -> RECITER_STATUS_UPCOMING
            else -> RECITER_STATUS_STANDARD
        }

    @get:Exclude
    val isNewReciter: Boolean
        get() = normalizedStatus == RECITER_STATUS_NEW

    @get:Exclude
    val isUpcoming: Boolean
        get() = normalizedStatus == RECITER_STATUS_UPCOMING

    companion object {
        const val RECITER_STATUS_STANDARD = "STANDARD"
        const val RECITER_STATUS_NEW = "NEW"
        const val RECITER_STATUS_UPCOMING = "UPCOMING"
    }
}

object CountryCatalog {
    val quickPickCountries: List<String> = listOf(
        "Saudi Arabia",
        "Kuwait",
        "Egypt",
        "Oman",
        "UAE",
        "Qatar",
        "Iraq",
        "Yemen",
        "Morocco",
        "Sudan",
        "Bangladesh",
        "Pakistan",
        "Indonesia",
        "Turkey",
        "United Kingdom"
    )

    fun flagEmoji(country: String): String {
        return when (country.trim().lowercase()) {
            "kuwait" -> "🇰🇼"
            "saudi arabia", "ksa", "makkah", "madinah" -> "🇸🇦"
            "egypt" -> "🇪🇬"
            "iraq" -> "🇮🇶"
            "yemen" -> "🇾🇪"
            "oman" -> "🇴🇲"
            "uae", "united arab emirates", "dubai" -> "🇦🇪"
            "qatar" -> "🇶🇦"
            "bahrain" -> "🇧🇭"
            "jordan" -> "🇯🇴"
            "palestine" -> "🇵🇸"
            "syria" -> "🇸🇾"
            "lebanon" -> "🇱🇧"
            "morocco" -> "🇲🇦"
            "algeria" -> "🇩🇿"
            "tunisia" -> "🇹🇳"
            "libya" -> "🇱🇾"
            "sudan" -> "🇸🇩"
            "turkey", "türkiye" -> "🇹🇷"
            "pakistan" -> "🇵🇰"
            "bangladesh" -> "🇧🇩"
            "india" -> "🇮🇳"
            "indonesia" -> "🇮🇩"
            "malaysia" -> "🇲🇾"
            "somalia" -> "🇸🇴"
            "nigeria" -> "🇳🇬"
            "south africa" -> "🇿🇦"
            "united kingdom", "uk", "england" -> "🇬🇧"
            "united states", "usa", "us" -> "🇺🇸"
            "canada" -> "🇨🇦"
            "bosnia", "bosnia and herzegovina" -> "🇧🇦"
            else -> "🌍"
        }
    }

    fun formatWithFlag(country: String): String {
        val trimmed = country.trim()
        return if (trimmed.isEmpty()) "" else "${flagEmoji(trimmed)} $trimmed"
    }
}

@Keep
@IgnoreExtraProperties
data class ManualSurah(
    @DocumentId val id: String = "",
    val reciterId: String = "",
    val surahNumber: Long = 1L,
    val title: String = "",
    val audioUrl: String = "",
    val durationLabel: String? = null,
    val published: Boolean = true,
    val uploadedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StoryEpisode(
    @DocumentId val id: String = "",
    val title: String = "",
    val speaker: String = "",
    val category: String = "Prophet Stories",
    val mediaType: String = "AUDIO", // AUDIO or VIDEO
    val mediaUrl: String = "",
    val coverUrl: String? = null,
    val description: String = "",
    val durationLabel: String? = null,
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StorySeries(
    @DocumentId val id: String = "",
    val title: String = "",
    val seriesType: String = "Story", // "Story" or "Podcast"
    val narrator: String = "",
    val coverUrl: String? = null,
    val description: String = "",
    val defaultBackgroundUrl: String? = null,
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SeriesEpisode(
    @DocumentId val id: String = "",
    val seriesId: String = "",
    val episodeNumber: Long = 1L,
    val title: String = "",
    val coverUrl: String? = null,
    val audioUrl: String = "",
    val durationLabel: String? = null,
    val orderIndex: Long = 0L,
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun effectiveArtworkUrl(series: StorySeries?): String? =
        coverUrl?.takeIf { it.isNotBlank() } ?: series?.coverUrl?.takeIf { it.isNotBlank() }
}

data class DownloadedEpisodeRecord(
    val episodeId: String,
    val seriesId: String,
    val seriesTitle: String,
    val episodeNumber: Long,
    val episodeTitle: String,
    val narrator: String,
    val coverUrl: String? = null,
    val durationLabel: String? = null,
    val localFilePath: String,
    val fileSizeBytes: Long = 0L,
    val downloadedAtMillis: Long = 0L
)

enum class StoryPlayerBackgroundMode(val id: String, val label: String, val subtitle: String) {
    ARTWORK_GLOW("artwork_glow", "Blurred Artwork Glow", "Ambient blurred glow from episode artwork"),
    SMOKED_GLASS("smoked_glass", "Dark Smoked Glass", "Minimal obsidian frosted glass atmosphere"),
    SERIES_DEFAULT("series_default", "Series Default Scene", "Use the Series default background image or video"),
    VIDEO_SCENE("video_scene", "App Background Scene", "Use your selected Now Playing video or preset"),
    CUSTOM_MEDIA("custom_media", "Custom Image / Video", "Pick your own background image or URL");

    companion object {
        fun fromId(id: String?): StoryPlayerBackgroundMode =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: ARTWORK_GLOW
    }
}

@Keep
@IgnoreExtraProperties
data class BackgroundVideo(
    @DocumentId val id: String = "",
    val title: String = "",
    val videoUrl: String = "",
    val presetKey: String? = null,
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Broadcast(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserFavorite(
    @DocumentId val id: String = "",
    val userId: String = "",
    val favType: String = "reciter", // reciter or surah
    val targetId: String = "",
    val reciterId: String? = null,
    val surahNumber: Long? = null,
    val title: String = "",
    val subtitle: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminUploadLog(
    @DocumentId val id: String = "",
    val action: String = "",
    val targetName: String = "",
    val adminUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CustomAmbientSound(
    @DocumentId val id: String = "",
    val title: String = "",
    val subtitle: String? = null,
    val audioUrl: String = "",
    val fileExtension: String? = null,
    val iconName: String? = null,
    val published: Boolean = true,
    val uploadedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val displaySubtitle: String
        get() = subtitle?.trim()?.takeIf { it.isNotBlank() } ?: "Ambient background soundscape"
}

@Keep
@IgnoreExtraProperties
data class AppCustomizationSettings(
    @DocumentId val id: String = "global",
    val contactEmail: String = "support@sakinah.app",
    val whatsapp: String = "",
    val telegram: String = "",
    val websiteUrl: String = "",
    val socialLink: String = "",
    val aboutText: String = "Sakinah — Quran recitation, ambient soundscapes, and Prophet stories.",
    val defaultThemeId: String = "smoked_glass",
    val defaultLanguageCode: String = "en",
    val customAppTitle: String = "Sakinah",
    val customAppSubtitle: String = "Quran, Ambient Focus & Reflections",
    val autoPlayBackgroundVideo: Boolean = true,
    val showStoriesSection: Boolean = true,
    val showAmbientMixerOnHome: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class DownloadedSurahRecord(
    val trackId: String,
    val reciterId: String,
    val reciterName: String,
    val reciterArabicName: String,
    val surahNumber: Int,
    val surahEnglishName: String,
    val surahArabicName: String,
    val customTitle: String? = null,
    val localFilePath: String,
    val fileSizeBytes: Long = 0L,
    val downloadedAtMillis: Long = 0L
)

enum class SakinahThemeMode(val id: String, val label: String, val subtitle: String) {
    MACOS_SMOKED_GLASS("smoked_glass", "macOS Smoked Glass", "Smoky charcoal glass with monochrome white controls"),
    MIDNIGHT_OBSIDIAN("obsidian", "Midnight Sanctuary", "Obsidian depth with teal & gold accents"),
    CLASSIC_DARK("dark", "Obsidian Dark", "Minimal high-contrast slate dark mode"),
    DAYLIGHT("light", "Daylight", "Clean bright alabaster reading mode");

    companion object {
        fun fromId(id: String?): SakinahThemeMode =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: MACOS_SMOKED_GLASS
    }
}

enum class AppLanguage(val code: String, val displayName: String, val nativeName: String) {
    ENGLISH("en", "English", "English"),
    BENGALI("bn", "Bengali", "বাংলা"),
    ARABIC("ar", "Arabic", "العربية");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ENGLISH
    }
}

// Domain / UI models
data class SurahInfo(
    val number: Int,
    val englishName: String,
    val arabicName: String,
    val meaning: String,
    val ayahCount: Int,
    val revelationType: String
)

data class PlayableSurahTrack(
    val trackId: String,
    val reciterId: String,
    val reciterName: String,
    val reciterArabicName: String,
    val surahInfo: SurahInfo,
    val audioUrl: String,
    val isManualUpload: Boolean = false,
    val customTitle: String? = null,
    val durationLabel: String? = null
)

enum class AmbientChannel(val label: String, val shortLabel: String, val subtitle: String) {
    RAIN("Gentle Rain", "Rain", "Soft rainfall ambiance"),
    OCEAN("Ocean Waves", "Ocean", "Slow rolling coastal surf"),
    WIND("Soft Night Wind", "Wind", "Tranquil desert breeze"),
    STREAM("Flowing Stream", "Stream", "Babbling sanctuary brook")
}

data class AmbientChannelState(
    val channel: AmbientChannel,
    val enabled: Boolean = false,
    val volume: Float = 0.45f
)

enum class SleepTimerOption(val label: String, val minutes: Int?) {
    OFF("Off", null),
    MIN_10("10 min", 10),
    MIN_15("15 min", 15),
    MIN_30("30 min", 30),
    MIN_45("45 min", 45),
    MIN_60("60 min", 60),
    END_OF_SURAH("End of Current Surah", null)
}

data class SleepTimerUiState(
    val selectedOption: SleepTimerOption = SleepTimerOption.OFF,
    val remainingMs: Long = 0L
) {
    val isActive: Boolean
        get() = selectedOption != SleepTimerOption.OFF
}

sealed interface PlaybackSource {
    data class QuranTrack(val track: PlayableSurahTrack) : PlaybackSource
    data class AudioStory(val episode: StoryEpisode) : PlaybackSource
    data class SeriesEpisodeTrack(
        val series: StorySeries,
        val episode: SeriesEpisode
    ) : PlaybackSource
}

data class PlayerUiState(
    val currentSource: PlaybackSource? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val errorMessage: String? = null,
    val queue: List<PlayableSurahTrack> = emptyList(),
    val queueIndex: Int = -1,
    val episodeQueue: List<SeriesEpisode> = emptyList(),
    val episodeQueueSeries: StorySeries? = null,
    val episodeQueueIndex: Int = -1
)

data class WeekdayListeningStatus(
    val shortLabel: String,
    val dateKey: String,
    val secondsListened: Long = 0L,
    val isToday: Boolean = false,
    val isFuture: Boolean = false
) {
    val hasListened: Boolean get() = secondsListened > 0L
}

data class ListeningInsightsUiState(
    val todaySeconds: Long = 0L,
    val dailyGoalSeconds: Long = 15L * 60L,
    val currentStreakDays: Int = 0,
    val thisWeekSeconds: Long = 0L,
    val recordStreakDays: Int = 0,
    val weekDays: List<WeekdayListeningStatus> = emptyList()
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
