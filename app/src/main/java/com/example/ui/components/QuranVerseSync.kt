package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import com.example.data.ExactVerseTimestamp
import com.example.data.SurahAyahItem
import com.example.data.SurahReaderPayload
import kotlin.math.abs

/**
 * Shared dark drop shadow for Arabic, translation, and Tafsir text over moving custom video backgrounds.
 * Matches CSS `drop-shadow-[0_2px_6px_rgba(0,0,0,0.85)]`.
 */
val SmokedGlassTextShadow = Shadow(
    color = Color.Black.copy(alpha = 0.85f),
    offset = Offset(0f, 2f),
    blurRadius = 8f
)

/**
 * Soft white glow for Portrait mode single-line centered Arabic lyrics.
 * Matches CSS `drop-shadow-[0_0_16px_rgba(255,255,255,0.4)]`.
 */
val PortraitLyricsGlowShadow = Shadow(
    color = Color.White.copy(alpha = 0.40f),
    offset = Offset.Zero,
    blurRadius = 24f
)

/**
 * Genuine translucent macOS Smoked Glass panel tint (`rgba(10, 14, 20, 0.35)`).
 */
val SmokedGlassTranslucentPanelColor = Color(0xFF0A0E14).copy(alpha = 0.35f)
val SmokedGlassTranslucentSheetColor = Color(0xFF0A0E14).copy(alpha = 0.38f)
val SmokedGlassActiveVerseFill = Color(0xFF0A0E14).copy(alpha = 0.30f)
val SmokedGlassInactiveVerseFill = Color(0xFF0A0E14).copy(alpha = 0.14f)
val SmokedGlassHairlineBorder = Color.White.copy(alpha = 0.12f)

/**
 * Threshold for detecting partial / mid-Surah audio clips:
 * If `totalArabicChars / durationSec > 35`, the audio file is far shorter than a full-Surah recitation.
 */
const val PARTIAL_SURAH_CHARS_PER_SEC_THRESHOLD = 35.0

/**
 * Standard Bismillah recitation lead-in (~5.5 seconds) reserved before Verse 1 on Surahs
 * other than Surah 1 (Al-Fatihah, where Bismillah is Verse 1) and Surah 9 (At-Tawbah, no Bismillah).
 */
const val BISMILLAH_LEAD_IN_MS = 5_500L

const val BISMILLAH_ARABIC_TEXT = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ"

data class VerseTimingWindow(
    val startFraction: Float,
    val endFraction: Float
)

sealed interface ActiveVerseSyncResult {
    data class Synced(
        val activeIndex: Int,
        val verseKey: String,
        val isExactTimestamps: Boolean,
        val isBismillahActive: Boolean = false
    ) : ActiveVerseSyncResult

    /**
     * Detected partial / mid-Surah audio clip (`totalArabicChars / durationSec > 35`):
     * disables forced auto-scroll / dimming so the listener can browse all verses freely.
     */
    data object PartialClipFreeRead : ActiveVerseSyncResult
}

fun countTotalArabicChars(ayahs: List<SurahAyahItem>): Int =
    ayahs.sumOf { it.arabicText.trim().length }

/**
 * Reserves the first ~5.5 seconds of audio for Bismillah on all Surahs except Surah 1 and Surah 9,
 * capped safely at 28% of total duration for very short Surahs.
 */
fun resolveBismillahLeadInMs(
    surahNumber: Int,
    durationMs: Long
): Long {
    if (surahNumber == 1 || surahNumber == 9 || durationMs <= 0L) return 0L
    val maxCap = (durationMs * 0.28).toLong()
    return minOf(BISMILLAH_LEAD_IN_MS, maxCap).coerceAtLeast(0L)
}

/**
 * Detects whether the active audio track is a partial / mid-Surah clip using the exact
 * `totalArabicChars / durationSec > 35` heuristic.
 */
fun isPartialSurahClip(
    totalArabicChars: Int,
    durationMs: Long
): Boolean {
    if (totalArabicChars <= 0 || durationMs <= 0L) return false
    val durationSec = durationMs / 1000.0
    if (durationSec <= 0.0) return false
    return (totalArabicChars / durationSec) > PARTIAL_SURAH_CHARS_PER_SEC_THRESHOLD
}

/**
 * Computes proportional timing windows (`0f..1f` across the Surah's verses after Bismillah)
 * by weighting each verse proportionally according to its Arabic character and word length,
 * including elongated madd marks and a brief end-of-ayah waqf pause.
 */
fun buildProportionalVerseTimings(
    surahNumber: Int,
    ayahs: List<SurahAyahItem>
): List<VerseTimingWindow> {
    if (ayahs.isEmpty()) return emptyList()

    val verseWeights = ayahs.map { ayah ->
        val raw = ayah.arabicText.trim()
        val wordCount = raw.split(Regex("\\s+")).count { it.isNotEmpty() }
        var weightedChars = 0f
        for (ch in raw) {
            when {
                ch.isWhitespace() -> weightedChars += 0.30f
                ch == '\u0653' || ch == '\u0670' -> weightedChars += 2.3f // Madd / superscript alif
                ch in '\u064B'..'\u065F' -> weightedChars += 0.40f // Tashkeel diacritics
                else -> weightedChars += 1.0f // Base Arabic letter
            }
        }
        // Combine character weight + word pacing + brief waqf (breath pause) between verses
        (weightedChars + wordCount * 1.4f).coerceAtLeast(10f) + 12f
    }

    val totalWeight = verseWeights.sum().coerceAtLeast(1f)
    var cursor = 0f
    return verseWeights.mapIndexed { idx, w ->
        val start = cursor
        val end = if (idx == verseWeights.lastIndex) {
            1.0f
        } else {
            (cursor + (w / totalWeight)).coerceAtMost(1.0f)
        }
        cursor = end
        VerseTimingWindow(startFraction = start, endFraction = end)
    }
}

/**
 * Resolves the active verse index safely from proportional timing windows after accounting for
 * the reserved ~5.5s Bismillah lead-in (for Surahs other than 1 and 9).
 */
fun resolveActiveVerseIndex(
    positionMs: Long,
    durationMs: Long,
    timings: List<VerseTimingWindow>,
    surahNumber: Int = 1
): Int {
    if (timings.isEmpty()) return 0
    if (durationMs <= 0L || positionMs <= 0L) return 0

    val bismillahMs = resolveBismillahLeadInMs(surahNumber, durationMs)
    if (positionMs < bismillahMs) return 0

    val versesDurationMs = (durationMs - bismillahMs).coerceAtLeast(1L)
    val versePosMs = (positionMs - bismillahMs).coerceAtLeast(0L)
    val rawFraction = versePosMs.toFloat() / versesDurationMs.toFloat()
    if (!rawFraction.isFinite()) return 0
    val fraction = rawFraction.coerceIn(0f, 0.9999f)
    val found = timings.indexOfFirst { fraction < it.endFraction }
    return if (found == -1) timings.lastIndex else found
}

/**
 * Button-free unified Quran & Tafsir sync resolver:
 * 1) Smart partial / mid-Surah clip detection (`totalArabicChars / durationSec > 35`) -> [ActiveVerseSyncResult.PartialClipFreeRead]
 * 2) Exact Quran.com v4 per-verse millisecond timestamps when available for the active full-Surah reciter
 * 3) Proportional Arabic character/word-length timing with ~5.5s Bismillah lead-in for custom/unmapped full-Surah reciters
 */
fun resolveUnifiedVerseSync(
    positionMs: Long,
    durationMs: Long,
    payload: SurahReaderPayload,
    exactTimestamps: List<ExactVerseTimestamp>,
    proportionalTimings: List<VerseTimingWindow>,
    totalArabicChars: Int = countTotalArabicChars(payload.ayahs)
): ActiveVerseSyncResult {
    val ayahs = payload.ayahs
    if (ayahs.isEmpty()) {
        return ActiveVerseSyncResult.Synced(
            activeIndex = 0,
            verseKey = "${payload.surahNumber}:1",
            isExactTimestamps = false,
            isBismillahActive = false
        )
    }

    if (durationMs > 0L && isPartialSurahClip(totalArabicChars, durationMs)) {
        return ActiveVerseSyncResult.PartialClipFreeRead
    }

    val safePos = positionMs.coerceAtLeast(0L)
    val hasUnnumberedBismillah = payload.surahNumber != 1 && payload.surahNumber != 9

    // Prefer exact millisecond Quran.com v4 timestamps when available for this reciter
    if (exactTimestamps.isNotEmpty()) {
        val firstTs = exactTimestamps.first()
        if (hasUnnumberedBismillah && firstTs.timestampFromMs >= 2_000L && safePos < firstTs.timestampFromMs) {
            return ActiveVerseSyncResult.Synced(
                activeIndex = 0,
                verseKey = "${payload.surahNumber}:1",
                isExactTimestamps = true,
                isBismillahActive = true
            )
        }

        // Find exact verse window containing safePos (or nearest preceding verse)
        val matched = exactTimestamps.firstOrNull { safePos >= it.timestampFromMs && safePos < it.timestampToMs }
            ?: exactTimestamps.lastOrNull { safePos >= it.timestampFromMs }
            ?: firstTs

        val ayahIndex = ayahs.indexOfFirst { it.numberInSurah == matched.numberInSurah }
            .takeIf { it >= 0 }
            ?: (matched.numberInSurah - 1).coerceIn(0, ayahs.lastIndex)

        val ayahNum = ayahs[ayahIndex].numberInSurah
        return ActiveVerseSyncResult.Synced(
            activeIndex = ayahIndex,
            verseKey = "${payload.surahNumber}:$ayahNum",
            isExactTimestamps = true,
            isBismillahActive = false
        )
    }

    // Proportional voice-to-verse sync with ~5.5s Bismillah lead-in before Verse 1
    val bismillahMs = resolveBismillahLeadInMs(payload.surahNumber, durationMs)
    if (hasUnnumberedBismillah && bismillahMs > 0L && safePos < bismillahMs) {
        return ActiveVerseSyncResult.Synced(
            activeIndex = 0,
            verseKey = "${payload.surahNumber}:1",
            isExactTimestamps = false,
            isBismillahActive = true
        )
    }

    val propIdx = resolveActiveVerseIndex(
        positionMs = safePos,
        durationMs = durationMs,
        timings = proportionalTimings,
        surahNumber = payload.surahNumber
    ).coerceIn(0, ayahs.lastIndex)
    val ayahNum = ayahs[propIdx].numberInSurah
    return ActiveVerseSyncResult.Synced(
        activeIndex = propIdx,
        verseKey = "${payload.surahNumber}:$ayahNum",
        isExactTimestamps = false,
        isBismillahActive = false
    )
}

/**
 * Resolves the exact target seek position (in milliseconds) when the user taps a verse.
 * Returns `null` if the track is a partial/mid-Surah clip or if duration is not ready yet.
 */
fun resolveVerseTapSeekMs(
    ayahIndex: Int,
    ayahNumberInSurah: Int,
    durationMs: Long,
    totalArabicChars: Int,
    exactTimestamps: List<ExactVerseTimestamp>,
    proportionalTimings: List<VerseTimingWindow>,
    surahNumber: Int = 1
): Long? {
    if (durationMs <= 0L) return null
    if (isPartialSurahClip(totalArabicChars, durationMs)) return null

    if (exactTimestamps.isNotEmpty()) {
        val exact = exactTimestamps.firstOrNull { it.numberInSurah == ayahNumberInSurah }
        if (exact != null && exact.timestampFromMs in 0L until durationMs) {
            return exact.timestampFromMs
        }
    }

    val window = proportionalTimings.getOrNull(ayahIndex) ?: return null
    val bismillahMs = resolveBismillahLeadInMs(surahNumber, durationMs)
    val versesDurationMs = (durationMs - bismillahMs).coerceAtLeast(1L)
    val targetMs = bismillahMs + (window.startFraction * versesDurationMs).toLong()
    return targetMs.coerceIn(0L, (durationMs - 500L).coerceAtLeast(0L))
}

/**
 * Smoothly scrolls [listState] so that [targetListIndex] rests centered inside the visible viewport
 * (equivalent to container.scrollTo({ top: targetTop, behavior: 'smooth' })), without interfering
 * with touch gestures or cancelling itself.
 */
suspend fun smoothCenterVerseInList(
    listState: LazyListState,
    targetListIndex: Int
) {
    val layoutInfo = listState.layoutInfo
    val totalCount = layoutInfo.totalItemsCount
    if (totalCount <= 0) return
    val safeIndex = targetListIndex.coerceIn(0, totalCount - 1)

    val viewportHeight = (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset).coerceAtLeast(1)
    val viewportCenter = layoutInfo.viewportStartOffset + viewportHeight / 2

    val visibleItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == safeIndex }
    if (visibleItem != null) {
        val itemCenter = visibleItem.offset + visibleItem.size / 2
        val deltaPx = (itemCenter - viewportCenter).toFloat()
        if (abs(deltaPx) > 10f) {
            listState.animateScrollBy(
                value = deltaPx,
                animationSpec = tween(durationMillis = 460, easing = FastOutSlowInEasing)
            )
        }
    } else {
        val approxOffset = -(viewportHeight / 3)
        listState.animateScrollToItem(index = safeIndex, scrollOffset = approxOffset)
        val postVisible = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == safeIndex }
        if (postVisible != null) {
            val postCenter = postVisible.offset + postVisible.size / 2
            val refineDelta = (postCenter - viewportCenter).toFloat()
            if (abs(refineDelta) > 16f) {
                listState.animateScrollBy(
                    value = refineDelta,
                    animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
                )
            }
        }
    }
}
