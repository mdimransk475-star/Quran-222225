package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.PlaybackSource
import com.example.data.QuranReaderLanguage
import com.example.data.QuranReaderMode
import com.example.data.QuranTafsirRepository
import com.example.data.SurahAyahItem
import com.example.data.SurahInfo
import com.example.data.SurahReaderPayload
import com.example.ui.screens.ReciterAvatar
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.ArabicDisplayStyle
import com.example.ui.theme.LocalSakinahPalette
import com.example.ui.theme.SakinahGold
import com.example.ui.theme.SakinahTeal
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

private sealed interface SurahFetchState {
    data object Loading : SurahFetchState
    data class Loaded(val payload: SurahReaderPayload) : SurahFetchState
    data class Error(val message: String) : SurahFetchState
}

/**
 * Full-screen Portrait Quran & Tafsir Reader (non-overlapping):
 * - All floating vertical player controls behind this screen are hidden while open.
 * - Uses translucent macOS Smoked Glass so the custom background video remains visible.
 * - Pins ONE compact mini-player bar at the bottom (`bottom = 104.dp` padding on the list).
 * - Preserves proper BiDi order (`286 Ayahs • البقرة`) with explicit RTL isolation on the Arabic Surah name.
 * - Syncs persistent `(readerLanguage, readerMode)` preferences directly with Landscape mode.
 */
@Composable
fun QuranTafsirReaderSheet(
    visible: Boolean,
    source: PlaybackSource?,
    playbackPositionMsFlow: StateFlow<Long> = MutableStateFlow(0L),
    durationMs: Long = 0L,
    isPlaying: Boolean = false,
    isBuffering: Boolean = false,
    canSkipNext: Boolean = true,
    trackTitle: String = "",
    artistName: String = "",
    avatarPhotoUrl: String? = null,
    readerLanguage: QuranReaderLanguage = QuranReaderLanguage.ENGLISH,
    readerMode: QuranReaderMode = QuranReaderMode.TRANSLATION,
    onSetReaderLanguage: (QuranReaderLanguage) -> Unit = {},
    onSetReaderMode: (QuranReaderMode) -> Unit = {},
    repository: QuranTafsirRepository,
    onTogglePlayPause: () -> Unit = {},
    onSkipPrevious: () -> Unit = {},
    onSkipNext: () -> Unit = {},
    onSeekTo: (Long) -> Unit = {},
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (visible) {
        BackHandler(onBack = onClose)
    }

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            animationSpec = tween(durationMillis = 300, easing = SakinahFluidEasing),
            initialOffsetY = { it }
        ) + fadeIn(animationSpec = tween(220)),
        exit = slideOutVertically(
            animationSpec = tween(durationMillis = 250, easing = SakinahFluidEasing),
            targetOffsetY = { it }
        ) + fadeOut(animationSpec = tween(180)),
        modifier = modifier
            .fillMaxSize()
            .zIndex(50f)
    ) {
        val quranSource = source as? PlaybackSource.QuranTrack
        var retryNonce by remember { mutableIntStateOf(0) }
        var fetchState by remember(quranSource?.track?.surahInfo?.number) {
            val cached = quranSource?.track?.surahInfo?.number?.let { repository.getCachedIfAvailable(it) }
            mutableStateOf<SurahFetchState>(
                if (cached != null) SurahFetchState.Loaded(cached) else SurahFetchState.Loading
            )
        }

        LaunchedEffect(quranSource?.track?.surahInfo?.number, retryNonce) {
            val surahNumber = quranSource?.track?.surahInfo?.number ?: return@LaunchedEffect
            val forceRefresh = retryNonce > 0
            if (!forceRefresh) {
                val cached = repository.getCachedIfAvailable(surahNumber)
                if (cached != null) {
                    fetchState = SurahFetchState.Loaded(cached)
                    return@LaunchedEffect
                }
            }
            fetchState = SurahFetchState.Loading
            val result = repository.getSurahReaderData(surahNumber, forceRefresh = forceRefresh)
            fetchState = result.fold(
                onSuccess = { SurahFetchState.Loaded(it) },
                onFailure = { err ->
                    SurahFetchState.Error(
                        err.localizedMessage?.takeIf { it.isNotBlank() }
                            ?: "Unable to load verses while offline."
                    )
                }
            )
        }

        var headerDragTotal by remember { mutableFloatStateOf(0f) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SmokedGlassTranslucentSheetColor)
                .testTag("quran_tafsir_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                // Draggable Top Header + Segmented Quran / Tafsir + EN / বাংলা toggle
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragStart = { headerDragTotal = 0f },
                                onVerticalDrag = { _, dragAmount ->
                                    if (dragAmount > 0f) {
                                        headerDragTotal += dragAmount
                                        if (headerDragTotal > 110f) {
                                            headerDragTotal = 0f
                                            onClose()
                                        }
                                    }
                                },
                                onDragEnd = { headerDragTotal = 0f }
                            )
                        }
                        .padding(horizontal = 20.dp)
                        .padding(top = 10.dp, bottom = 12.dp)
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(42.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.36f))
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            if (quranSource != null) {
                                val surah = quranSource.track.surahInfo
                                Text(
                                    text = "${surah.number}. ${surah.englishName}",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        shadow = SmokedGlassTextShadow
                                    ),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(2.dp))
                                // Explicit RTL isolation so "286 Ayahs • البقرة" always renders in exact visual order
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = "${surah.ayahCount} Ayahs •",
                                        style = MaterialTheme.typography.bodySmall.copy(shadow = SmokedGlassTextShadow),
                                        color = Color.White.copy(alpha = 0.78f),
                                        maxLines = 1
                                    )
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                        Text(
                                            text = surah.arabicName,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontFamily = AmiriFontFamily,
                                                fontSize = 14.sp,
                                                shadow = SmokedGlassTextShadow
                                            ),
                                            color = Color.White.copy(alpha = 0.90f),
                                            maxLines = 1
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = "Quran & Tafsir",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        shadow = SmokedGlassTextShadow
                                    ),
                                    color = Color.White
                                )
                                Text(
                                    text = "Audio continues playing in the background",
                                    style = MaterialTheme.typography.bodySmall.copy(shadow = SmokedGlassTextShadow),
                                    color = Color.White.copy(alpha = 0.72f)
                                )
                            }
                        }

                        Spacer(Modifier.width(12.dp))

                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.20f)),
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onClose)
                                .testTag("quran_tafsir_close_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close Quran & Tafsir",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    if (quranSource != null) {
                        Spacer(Modifier.height(14.dp))

                        // Persistent Segmented Toggle (Quran | Tafsir) + Persistent Language Toggle (EN | বাংলা)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                QuranReaderMode.entries.forEach { mode ->
                                    val isSelected = readerMode == mode
                                    val tabLabel = if (mode == QuranReaderMode.TRANSLATION) "Quran" else "Tafsir"
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(
                                                if (isSelected) Color.White.copy(alpha = 0.20f)
                                                else Color.Transparent
                                            )
                                            .border(
                                                width = if (isSelected) 1.dp else 0.dp,
                                                color = if (isSelected) Color.White.copy(alpha = 0.30f) else Color.Transparent,
                                                shape = RoundedCornerShape(11.dp)
                                            )
                                            .clickable { onSetReaderMode(mode) }
                                            .padding(vertical = 9.dp)
                                            .testTag("quran_reader_tab_${mode.code}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = tabLabel,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                                shadow = SmokedGlassTextShadow
                                            ),
                                            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.68f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            // Persistent EN / বাংলা selector
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                QuranReaderLanguage.entries.forEach { lang ->
                                    val selected = readerLanguage == lang
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (selected) Color.White.copy(alpha = 0.22f)
                                                else Color.Transparent
                                            )
                                            .clickable { onSetReaderLanguage(lang) }
                                            .padding(horizontal = 10.dp, vertical = 9.dp)
                                            .testTag("quran_reader_lang_${lang.code}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = lang.shortLabel,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                shadow = SmokedGlassTextShadow
                                            ),
                                            color = if (selected) Color.White else Color.White.copy(alpha = 0.65f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

                // Body Content
                if (quranSource == null) {
                    NonQuranTafsirNotice(
                        onClose = onClose,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                } else {
                    val surahInfo = quranSource.track.surahInfo
                    when (val state = fetchState) {
                        is SurahFetchState.Loading -> {
                            SurahReaderLoadingSkeleton(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            )
                        }

                        is SurahFetchState.Error -> {
                            SurahReaderOfflineError(
                                surahInfo = surahInfo,
                                errorMessage = state.message,
                                onRetry = { retryNonce++ },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            )
                        }

                        is SurahFetchState.Loaded -> {
                            SurahReaderVersesList(
                                surahInfo = surahInfo,
                                payload = state.payload,
                                repository = repository,
                                playbackPositionMsFlow = playbackPositionMsFlow,
                                durationMs = durationMs,
                                readerLanguage = readerLanguage,
                                readerMode = readerMode,
                                reciterName = quranSource.track.reciterName,
                                onSeekTo = onSeekTo,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            )
                        }
                    }
                }
            }

            // ONE pinned compact mini-player bar cleanly docked at the bottom (zero overlap with verses)
            PortraitTafsirBottomMiniPlayer(
                trackTitle = trackTitle,
                artistName = artistName,
                avatarPhotoUrl = avatarPhotoUrl,
                playbackPositionMsFlow = playbackPositionMsFlow,
                durationMs = durationMs,
                isPlaying = isPlaying,
                isBuffering = isBuffering,
                canSkipNext = canSkipNext,
                onTogglePlayPause = onTogglePlayPause,
                onSkipPrevious = onSkipPrevious,
                onSkipNext = onSkipNext,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            )
        }
    }
}

@Composable
private fun PortraitTafsirBottomMiniPlayer(
    trackTitle: String,
    artistName: String,
    avatarPhotoUrl: String?,
    playbackPositionMsFlow: StateFlow<Long>,
    durationMs: Long,
    isPlaying: Boolean,
    isBuffering: Boolean,
    canSkipNext: Boolean,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSakinahPalette.current
    val positionMs by playbackPositionMsFlow.collectAsStateWithLifecycle()
    val progress = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    Surface(
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        color = Color(0xFF0A0E14).copy(alpha = 0.72f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        shadowElevation = 0.dp,
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(20.dp))
            .testTag("portrait_tafsir_mini_player")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            LinearProgressIndicator(
                progress = { progress },
                color = palette.accent,
                trackColor = Color.White.copy(alpha = 0.14f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ReciterAvatar(
                    photoUrl = avatarPhotoUrl,
                    name = artistName.ifBlank { "Sakinah" },
                    size = 40.dp
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = trackTitle.ifBlank { "Now Playing" },
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            shadow = SmokedGlassTextShadow
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = artistName,
                        style = MaterialTheme.typography.labelSmall.copy(shadow = SmokedGlassTextShadow),
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onSkipPrevious,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("portrait_tafsir_prev")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = Color.White,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("portrait_tafsir_play_pause")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isBuffering) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = Color(0xFF0A0B0E),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color(0xFF0A0B0E),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onSkipNext,
                    enabled = canSkipNext,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("portrait_tafsir_next")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        tint = if (canSkipNext) Color.White else Color.White.copy(alpha = 0.35f),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun NonQuranTafsirNotice(
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.padding(horizontal = 28.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(30.dp)
                )
            }
            Text(
                text = "Tafsir is available during Quran recitation",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    shadow = SmokedGlassTextShadow
                ),
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Play any Surah from a reciter to read Arabic verses, translations, and Tafsir alongside playback.",
                style = MaterialTheme.typography.bodyMedium.copy(shadow = SmokedGlassTextShadow),
                color = Color.White.copy(alpha = 0.72f),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = onClose,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color(0xFF0E0F12)
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Back to Player", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun SurahReaderLoadingSkeleton(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "quran_skeleton")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.06f,
        targetValue = 0.16f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "quran_skeleton_alpha"
    )
    val shimmerColor = Color.White.copy(alpha = pulseAlpha)

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        items(5) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White.copy(alpha = 0.05f))
                    .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 48.dp, height = 22.dp)
                        .clip(CircleShape)
                        .background(shimmerColor)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.76f)
                        .height(22.dp)
                        .align(Alignment.End)
                        .clip(RoundedCornerShape(8.dp))
                        .background(shimmerColor)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(shimmerColor)
                )
            }
        }
    }
}

@Composable
private fun SurahReaderOfflineError(
    surahInfo: SurahInfo,
    errorMessage: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.padding(horizontal = 28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudOff,
                    contentDescription = "Offline",
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(30.dp)
                )
            }
            Text(
                text = "Could not load ${surahInfo.englishName}",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    shadow = SmokedGlassTextShadow
                ),
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Check your internet connection to fetch Arabic verses and Ibn Kathir Tafsir. Once loaded, Surahs are cached for instant offline reading.",
                style = MaterialTheme.typography.bodyMedium.copy(shadow = SmokedGlassTextShadow),
                color = Color.White.copy(alpha = 0.72f),
                textAlign = TextAlign.Center
            )
            if (errorMessage.isNotBlank()) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.50f),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color(0xFF0E0F12)
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("quran_tafsir_retry_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Retry", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun SurahReaderVersesList(
    surahInfo: SurahInfo,
    payload: SurahReaderPayload,
    repository: QuranTafsirRepository,
    playbackPositionMsFlow: StateFlow<Long>,
    durationMs: Long,
    readerLanguage: QuranReaderLanguage,
    readerMode: QuranReaderMode,
    reciterName: String,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSakinahPalette.current
    val accentTint = if (palette.isSmokedGlass) Color.White else SakinahGold
    val secondaryAccent = if (palette.isSmokedGlass) Color.White.copy(alpha = 0.82f) else SakinahTeal

    val positionMs by playbackPositionMsFlow.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val isUserDragging by listState.interactionSource.collectIsDraggedAsState()

    val timings = remember(payload.surahNumber, payload.ayahs) {
        buildProportionalVerseTimings(payload.surahNumber, payload.ayahs)
    }
    val totalArabicChars = remember(payload.surahNumber, payload.ayahs) {
        countTotalArabicChars(payload.ayahs)
    }

    var exactTimestamps by remember(payload.surahNumber, reciterName) {
        mutableStateOf(
            repository.getCachedExactTimestamps(reciterName, payload.surahNumber).orEmpty()
        )
    }
    LaunchedEffect(payload.surahNumber, reciterName) {
        val fetched = repository.getExactTimestampsForReciter(reciterName, payload.surahNumber)
        exactTimestamps = fetched
    }

    val syncResult = remember(positionMs, durationMs, payload, exactTimestamps, timings, totalArabicChars) {
        resolveUnifiedVerseSync(
            positionMs = positionMs,
            durationMs = durationMs,
            payload = payload,
            exactTimestamps = exactTimestamps,
            proportionalTimings = timings,
            totalArabicChars = totalArabicChars
        )
    }
    val isPartialClip = syncResult is ActiveVerseSyncResult.PartialClipFreeRead
    val activeAyahIndex = (syncResult as? ActiveVerseSyncResult.Synced)?.activeIndex

    // Pause auto-scroll for 4 seconds if user manually scrolls
    var lastUserDragEndedMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(isUserDragging) {
        if (isUserDragging) {
            lastUserDragEndedMs = Long.MAX_VALUE
        } else if (lastUserDragEndedMs == Long.MAX_VALUE) {
            lastUserDragEndedMs = System.currentTimeMillis()
        }
    }

    // Reset back to top / Ayah 1 whenever a new Surah auto-advances or opens
    LaunchedEffect(payload.surahNumber) {
        lastUserDragEndedMs = 0L
        listState.scrollToItem(0)
    }

    // Smooth centered auto-scroll (automatically paused for partial/mid-Surah clips)
    LaunchedEffect(activeAyahIndex, isPartialClip, payload.surahNumber, durationMs > 0L, readerMode) {
        if (isPartialClip || activeAyahIndex == null) return@LaunchedEffect
        if (payload.ayahs.isEmpty() || durationMs <= 0L) return@LaunchedEffect
        if (isUserDragging) return@LaunchedEffect
        val now = System.currentTimeMillis()
        if (lastUserDragEndedMs in 1L until Long.MAX_VALUE && now - lastUserDragEndedMs < 4_000L) {
            return@LaunchedEffect
        }
        val targetListIndex = (activeAyahIndex + 1).coerceIn(1, payload.ayahs.size)
        try {
            smoothCenterVerseInList(listState = listState, targetListIndex = targetListIndex)
        } catch (_: Throwable) {
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.testTag("quran_tafsir_scroll_list"),
        // Generous bottom padding (104.dp ~= pb-24) so the pinned mini-player never overlaps verses
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Unnumbered Bismillah / Surah Header Card (all Surahs except Surah 1 & 9 include Bismillah)
        item(key = "surah_header_${payload.surahNumber}_${readerMode.code}_${readerLanguage.code}") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF0A0E14).copy(alpha = 0.28f))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Text(
                        text = payload.arabicName,
                        style = ArabicDisplayStyle.copy(shadow = SmokedGlassTextShadow),
                        color = accentTint,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${payload.englishName} — ${payload.englishMeaning}",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        shadow = SmokedGlassTextShadow
                    ),
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${payload.revelationType} • ${payload.ayahs.size} Ayahs • $reciterName",
                    style = MaterialTheme.typography.labelMedium.copy(shadow = SmokedGlassTextShadow),
                    color = secondaryAccent,
                    textAlign = TextAlign.Center
                )

                if (payload.surahNumber != 9 && payload.surahNumber != 1) {
                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = AmiriFontFamily,
                            fontSize = 24.sp,
                            shadow = SmokedGlassTextShadow
                        ),
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (readerLanguage == QuranReaderLanguage.BENGALI) {
                            "পরম করুণাময় অতি দয়ালু আল্লাহর নামে শুরু করছি।"
                        } else {
                            "In the name of Allah, the Entirely Merciful, the Especially Merciful."
                        },
                        style = MaterialTheme.typography.bodySmall.copy(shadow = SmokedGlassTextShadow),
                        color = Color.White.copy(alpha = 0.78f),
                        textAlign = TextAlign.Center
                    )
                }

                if (readerMode == QuranReaderMode.TAFSIR) {
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                    Spacer(Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoStories,
                            contentDescription = null,
                            tint = secondaryAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        val tafsirSourceLabel = when (readerLanguage) {
                            QuranReaderLanguage.ENGLISH ->
                                if (payload.hasScholarlyTafsirEnglish) "Tafsir Ibn Kathir (English)" else "Tafsir & Commentary (${surahInfo.meaning})"
                            QuranReaderLanguage.BENGALI ->
                                if (payload.hasScholarlyTafsirBengali) "তাফসীর ইবনে কাসীর (বাংলা)" else "বাংলা অনুবাদ ও তাফসীর"
                        }
                        Text(
                            text = tafsirSourceLabel,
                            style = MaterialTheme.typography.labelMedium.copy(shadow = SmokedGlassTextShadow),
                            color = Color.White.copy(alpha = 0.88f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        // Synchronized Verse Cards
        itemsIndexed(
            items = payload.ayahs,
            key = { _, ayah -> "${readerMode.code}_${readerLanguage.code}_${payload.surahNumber}_${ayah.numberInSurah}" }
        ) { index, ayah ->
            val hasTimingSync = durationMs > 0L && !isPartialClip
            val isActive = hasTimingSync && activeAyahIndex == index
            val targetAlpha = if (!hasTimingSync || isActive) 1.0f else 0.48f
            val animatedAlpha by animateFloatAsState(
                targetValue = targetAlpha,
                animationSpec = tween(durationMillis = 280),
                label = "portrait_ayah_focus_alpha"
            )

            val onTapVerse: () -> Unit = {
                val seekMs = resolveVerseTapSeekMs(
                    ayahIndex = index,
                    ayahNumberInSurah = ayah.numberInSurah,
                    durationMs = durationMs,
                    totalArabicChars = totalArabicChars,
                    exactTimestamps = exactTimestamps,
                    proportionalTimings = timings,
                    surahNumber = payload.surahNumber
                )
                if (seekMs != null) {
                    lastUserDragEndedMs = 0L
                    onSeekTo(seekMs)
                }
            }

            PortraitVerseCard(
                surahNumber = payload.surahNumber,
                ayah = ayah,
                isActive = isActive,
                contentAlpha = animatedAlpha,
                readerLanguage = readerLanguage,
                readerMode = readerMode,
                badgeColor = accentTint,
                labelColor = secondaryAccent,
                onClick = onTapVerse
            )
        }
    }
}

@Composable
private fun PortraitVerseCard(
    surahNumber: Int,
    ayah: SurahAyahItem,
    isActive: Boolean,
    contentAlpha: Float,
    readerLanguage: QuranReaderLanguage,
    readerMode: QuranReaderMode,
    badgeColor: Color,
    labelColor: Color,
    onClick: () -> Unit
) {
    val palette = LocalSakinahPalette.current
    val bodyText = remember(ayah, readerLanguage, readerMode) {
        ayah.resolveDisplayText(readerLanguage, readerMode)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (isActive) SmokedGlassActiveVerseFill else SmokedGlassInactiveVerseFill)
            .border(
                width = 1.dp,
                color = if (isActive) palette.accent.copy(alpha = 0.52f) else Color.White.copy(alpha = 0.10f),
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
            .alpha(contentAlpha)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("portrait_ayah_${surahNumber}_${ayah.numberInSurah}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = if (isActive) palette.accent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.10f),
                border = BorderStroke(
                    1.dp,
                    if (isActive) palette.accent.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.16f)
                )
            ) {
                Text(
                    text = "$surahNumber:${ayah.numberInSurah}",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        shadow = SmokedGlassTextShadow
                    ),
                    color = if (isActive) Color.White else badgeColor,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            if (readerMode == QuranReaderMode.TAFSIR) {
                Text(
                    text = if (readerLanguage == QuranReaderLanguage.BENGALI) "তাফসীর ইবনে কাসীর" else "Ibn Kathir",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        shadow = SmokedGlassTextShadow
                    ),
                    color = labelColor
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = ayah.arabicText,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFamily = AmiriFontFamily,
                fontSize = if (readerMode == QuranReaderMode.TRANSLATION) 24.sp else 21.sp,
                lineHeight = if (readerMode == QuranReaderMode.TRANSLATION) 40.sp else 36.sp,
                shadow = SmokedGlassTextShadow
            ),
            color = Color.White,
            textAlign = TextAlign.End,
            modifier = Modifier.fillMaxWidth()
        )

        if (bodyText.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.09f))
            Spacer(Modifier.height(10.dp))
            Text(
                text = bodyText,
                style = MaterialTheme.typography.bodyMedium.copy(
                    lineHeight = 22.sp,
                    shadow = SmokedGlassTextShadow
                ),
                color = Color.White.copy(alpha = 0.92f)
            )
        }
    }
}
