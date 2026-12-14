package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.PlaybackSource
import com.example.data.PlayerUiState
import com.example.data.QuranReaderLanguage
import com.example.data.QuranReaderMode
import com.example.data.QuranTafsirRepository
import com.example.data.SleepTimerUiState
import com.example.data.SurahAyahItem
import com.example.data.SurahReaderPayload
import com.example.ui.screens.ReciterAvatar
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.LocalSakinahPalette
import com.example.ui.theme.SakinahGold
import com.example.ui.theme.SakinahTeal
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs

private sealed interface LandscapeSurahLoadState {
    data object Loading : LandscapeSurahLoadState
    data class Loaded(val payload: SurahReaderPayload) : LandscapeSurahLoadState
    data class Error(val message: String) : LandscapeSurahLoadState
}

/**
 * Borderless, immersive cinema Landscape Split-Screen Player:
 * - Zero rounded box containers, zero dark card fills, zero border outlines on either column or verses.
 * - Left column (~55%): pure borderless synchronized verse stream with Surah:Ayah pill, Arabic (Amiri),
 *   and pre-selectable English / বাংলা Translation or Ibn Kathir Tafsir underneath.
 * - Right column (~45%, smoothly centered when ق is OFF): floating minimalist player controls with
 *   unobtrusive borderless glass pill toggles (`EN` / `বাংলা` & `Tafsir`) beside the `+ Rain` pill.
 */
@Composable
fun LandscapeNowPlayingSplitView(
    source: PlaybackSource,
    playerState: PlayerUiState,
    playbackPositionMsFlow: StateFlow<Long>,
    readerLanguage: QuranReaderLanguage,
    readerMode: QuranReaderMode,
    isLandscapeTafsirOpen: Boolean,
    onToggleLandscapeTafsir: () -> Unit,
    onSetReaderLanguage: (QuranReaderLanguage) -> Unit,
    onSetReaderMode: (QuranReaderMode) -> Unit,
    quranTafsirRepository: QuranTafsirRepository,
    trackTitle: String,
    artistName: String,
    avatarPhotoUrl: String?,
    isFav: Boolean,
    canSkipNext: Boolean,
    isStoryOrEpisode: Boolean,
    ambientPillLabel: String,
    ambientPillIcon: ImageVector,
    isAnyAmbientActive: Boolean,
    sleepTimerState: SleepTimerUiState,
    onCollapse: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onCycleSpeed: () -> Unit,
    onToggleFavoriteCurrent: () -> Unit,
    onOpenAmbientMixer: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenMoreOptions: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenReciterSwitcher: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSakinahPalette.current

    val splitProgress by animateFloatAsState(
        targetValue = if (isLandscapeTafsirOpen) 1f else 0f,
        animationSpec = tween(durationMillis = 300, easing = SakinahFluidEasing),
        label = "landscape_tafsir_split_progress"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .displayCutoutPadding()
            .padding(horizontal = 24.dp, vertical = 14.dp)
            .testTag("landscape_split_now_playing")
    ) {
        val gapDp = 22.dp
        val splitUsableWidth = (maxWidth - gapDp).coerceAtLeast(320.dp)
        val fullLeftWidth = splitUsableWidth * 0.55f
        val fullRightWidth = splitUsableWidth * 0.45f
        val centeredRightWidth = (maxWidth * 0.52f).coerceIn(330.dp, 460.dp).coerceAtMost(maxWidth)

        val animatedLeftWidth = fullLeftWidth * splitProgress
        val animatedGap = gapDp * splitProgress
        val animatedRightWidth = lerp(centeredRightWidth, fullRightWidth, splitProgress)

        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // LEFT COLUMN (~55%): Borderless floating Tafsir & Verse stream (smoothly collapses to 0 when ق is OFF)
            if (splitProgress > 0.01f) {
                Box(
                    modifier = Modifier
                        .width(animatedLeftWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            alpha = splitProgress
                        }
                ) {
                    LandscapeBorderlessVerseStream(
                        source = source,
                        playbackPositionMsFlow = playbackPositionMsFlow,
                        durationMs = playerState.durationMs,
                        repository = quranTafsirRepository,
                        readerLanguage = readerLanguage,
                        readerMode = readerMode,
                        onSeekTo = onSeekTo,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(Modifier.width(animatedGap))
            }

            // RIGHT COLUMN (~45% split, smoothly centered in landscape when ق is OFF) — 100% borderless
            Column(
                modifier = Modifier
                    .width(animatedRightWidth)
                    .fillMaxHeight()
                    .padding(horizontal = 6.dp, vertical = 4.dp)
                    .testTag("landscape_right_controls_pane"),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Row: + Rain ambient pill + unobtrusive EN/বাংলা & Tafsir glass pills + Sleep + Minimize
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        val quickAmbientText = if (isAnyAmbientActive) ambientPillLabel else "+ Rain"
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (isAnyAmbientActive) palette.accent.copy(alpha = 0.24f)
                                    else Color.White.copy(alpha = 0.12f)
                                )
                                .clickable(onClick = onOpenAmbientMixer)
                                .padding(horizontal = 11.dp, vertical = 7.dp)
                                .testTag("landscape_ambient_pill")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = ambientPillIcon,
                                    contentDescription = "Ambient Soundscapes",
                                    tint = if (isAnyAmbientActive) palette.accent else Color.White.copy(alpha = 0.92f),
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = quickAmbientText,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        shadow = SmokedGlassTextShadow
                                    ),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Tiny unobtrusive borderless glass pill toggle: EN / বাংলা + Tafsir
                        if (source is PlaybackSource.QuranTrack) {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.11f))
                                    .padding(horizontal = 3.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                val nextLang = if (readerLanguage == QuranReaderLanguage.ENGLISH) {
                                    QuranReaderLanguage.BENGALI
                                } else {
                                    QuranReaderLanguage.ENGLISH
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(
                                            if (readerLanguage == QuranReaderLanguage.BENGALI) {
                                                Color.White.copy(alpha = 0.20f)
                                            } else {
                                                Color.Transparent
                                            }
                                        )
                                        .clickable { onSetReaderLanguage(nextLang) }
                                        .padding(horizontal = 8.dp, vertical = 5.dp)
                                        .testTag("landscape_toggle_language"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = readerLanguage.shortLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 11.sp,
                                            shadow = SmokedGlassTextShadow
                                        ),
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                }

                                val isTafsirActive = readerMode == QuranReaderMode.TAFSIR
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(
                                            if (isTafsirActive) palette.accent.copy(alpha = 0.28f)
                                            else Color.Transparent
                                        )
                                        .clickable {
                                            onSetReaderMode(
                                                if (isTafsirActive) QuranReaderMode.TRANSLATION
                                                else QuranReaderMode.TAFSIR
                                            )
                                        }
                                        .padding(horizontal = 8.dp, vertical = 5.dp)
                                        .testTag("landscape_toggle_tafsir_mode"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Tafsir",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (isTafsirActive) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 11.sp,
                                            shadow = SmokedGlassTextShadow
                                        ),
                                        color = if (isTafsirActive) palette.accent else Color.White.copy(alpha = 0.80f),
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        if (sleepTimerState.isActive) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(palette.accentSecondary.copy(alpha = 0.22f))
                                    .clickable(onClick = onOpenSleepTimer)
                                    .padding(horizontal = 9.dp, vertical = 6.dp)
                                    .testTag("landscape_sleep_badge")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Bedtime,
                                        contentDescription = "Sleep Timer",
                                        tint = palette.accentSecondary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    val sleepBadgeText = if (sleepTimerState.remainingMs > 0L) {
                                        formatCompactTimeMs(sleepTimerState.remainingMs)
                                    } else {
                                        sleepTimerState.selectedOption.label
                                    }
                                    Text(
                                        text = sleepBadgeText,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            shadow = SmokedGlassTextShadow
                                        ),
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.width(6.dp))

                    IconButton(
                        onClick = onCollapse,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                            .testTag("landscape_collapse_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Minimize Player",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Middle Section: Floating Reciter Avatar / Cover + Surah Title + Reciter Name + Star
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isStoryOrEpisode) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(RoundedCornerShape(14.dp))
                        ) {
                            if (!avatarPhotoUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = avatarPhotoUrl,
                                    contentDescription = trackTitle,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Image(
                                    painter = painterResource(id = R.drawable.img_hero_sanctuary),
                                    contentDescription = trackTitle,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    } else {
                        ReciterAvatar(
                            photoUrl = avatarPhotoUrl,
                            name = artistName,
                            size = 58.dp
                        )
                    }

                    Spacer(Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = trackTitle,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                shadow = SmokedGlassTextShadow
                            ),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        if (source is PlaybackSource.QuranTrack) {
                            ClickableReciterButton(
                                reciterName = artistName,
                                textColor = Color.White.copy(alpha = 0.80f),
                                fontSize = 12.sp,
                                chevronSizeDp = 14,
                                onClick = onOpenReciterSwitcher,
                                modifier = Modifier.testTag("landscape_reciter_switcher")
                            )
                        } else {
                            Text(
                                text = artistName,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 12.sp,
                                    shadow = SmokedGlassTextShadow
                                ),
                                color = Color.White.copy(alpha = 0.80f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(Modifier.width(8.dp))

                    IconButton(
                        onClick = onToggleFavoriteCurrent,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (isFav) 0.18f else 0.08f))
                            .testTag("landscape_favorite_button")
                    ) {
                        Icon(
                            imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = "Toggle Favorite",
                            tint = if (isFav) SakinahGold else Color.White,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                // Bottom Section: Speed, Prev, Play/Pause, Next, More + Timeline + Utility Row (incl. ق)
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 46.dp, height = 42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onCycleSpeed)
                                .testTag("landscape_speed_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = formatCompactSpeed(playerState.playbackSpeed),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    shadow = SmokedGlassTextShadow
                                ),
                                color = if (abs(playerState.playbackSpeed - 1.0f) > 0.05f) SakinahTeal else Color.White.copy(alpha = 0.90f)
                            )
                        }

                        IconButton(
                            onClick = onSkipPrevious,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("landscape_prev_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = "Previous Surah",
                                tint = Color.White,
                                modifier = Modifier.size(32.dp)
                            )
                        }

                        Surface(
                            shape = CircleShape,
                            color = Color.White,
                            shadowElevation = 0.dp,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onTogglePlayPause)
                                .testTag("landscape_play_pause_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (playerState.isBuffering) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        color = Color(0xFF0A0B0E),
                                        strokeWidth = 2.5.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                                        tint = Color(0xFF0A0B0E),
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = onSkipNext,
                            enabled = canSkipNext,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("landscape_next_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = "Next Surah",
                                tint = if (canSkipNext) Color.White else Color.White.copy(alpha = 0.35f),
                                modifier = Modifier.size(32.dp)
                            )
                        }

                        IconButton(
                            onClick = onOpenMoreOptions,
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("landscape_more_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreHoriz,
                                contentDescription = "More Options",
                                tint = Color.White.copy(alpha = 0.90f),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    // Isolated Seek Bar + Elapsed / Remaining timestamps
                    LandscapeSeekBarSection(
                        playbackPositionMsFlow = playbackPositionMsFlow,
                        durationMs = playerState.durationMs,
                        onSeekTo = onSeekTo
                    )

                    Spacer(Modifier.height(4.dp))

                    // Bottom Utility Row: Ambient | Circular ق Toggle | Queue
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onOpenAmbientMixer,
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("landscape_util_ambient")
                        ) {
                            Icon(
                                imageVector = if (isAnyAmbientActive) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                                contentDescription = "Ambient Mixer",
                                tint = if (isAnyAmbientActive) palette.accent else Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(21.dp)
                            )
                        }

                        // Circular ق button: toggles left verse stream AND dynamic background blur
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isLandscapeTafsirOpen) Color.White.copy(alpha = 0.22f)
                                    else Color.Transparent
                                )
                                .then(
                                    if (isLandscapeTafsirOpen) {
                                        Modifier.border(
                                            width = 1.25.dp,
                                            color = palette.accent.copy(alpha = 0.85f),
                                            shape = CircleShape
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable(onClick = onToggleLandscapeTafsir)
                                .testTag("landscape_util_quran_tafsir"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "ق",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = AmiriFontFamily,
                                    fontSize = 21.sp,
                                    fontWeight = FontWeight.Bold,
                                    shadow = SmokedGlassTextShadow
                                ),
                                color = if (isLandscapeTafsirOpen) palette.accent else Color.White.copy(alpha = 0.88f)
                            )
                        }

                        IconButton(
                            onClick = onOpenQueue,
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("landscape_util_queue")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                contentDescription = "Surah Queue",
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Pure, 100% borderless left verse stream in Landscape mode:
 * - No Surah header block, no tab bar, no card boxes, no borders.
 */
@Composable
private fun LandscapeBorderlessVerseStream(
    source: PlaybackSource,
    playbackPositionMsFlow: StateFlow<Long>,
    durationMs: Long,
    repository: QuranTafsirRepository,
    readerLanguage: QuranReaderLanguage,
    readerMode: QuranReaderMode,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSakinahPalette.current
    val quranSource = source as? PlaybackSource.QuranTrack
    val surahNumber = quranSource?.track?.surahInfo?.number

    var retryNonce by remember { mutableIntStateOf(0) }
    var loadState by remember(surahNumber) {
        val cached = surahNumber?.let { repository.getCachedIfAvailable(it) }
        mutableStateOf<LandscapeSurahLoadState>(
            if (cached != null) LandscapeSurahLoadState.Loaded(cached) else LandscapeSurahLoadState.Loading
        )
    }

    LaunchedEffect(surahNumber, retryNonce) {
        val num = surahNumber ?: return@LaunchedEffect
        val forceRefresh = retryNonce > 0
        if (!forceRefresh) {
            val cached = repository.getCachedIfAvailable(num)
            if (cached != null) {
                loadState = LandscapeSurahLoadState.Loaded(cached)
                return@LaunchedEffect
            }
        }
        loadState = LandscapeSurahLoadState.Loading
        val result = repository.getSurahReaderData(num, forceRefresh = forceRefresh)
        loadState = result.fold(
            onSuccess = { LandscapeSurahLoadState.Loaded(it) },
            onFailure = { err ->
                LandscapeSurahLoadState.Error(
                    err.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "Unable to load Surah verses offline."
                )
            }
        )
    }

    Box(
        modifier = modifier.testTag("landscape_quran_reader_pane")
    ) {
        if (quranSource == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Tafsir is available during Quran recitation",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            shadow = SmokedGlassTextShadow
                        ),
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Switch to any Quran Surah to view synchronized verses and Tafsir here.",
                        style = MaterialTheme.typography.bodySmall.copy(shadow = SmokedGlassTextShadow),
                        color = Color.White.copy(alpha = 0.72f),
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            when (val state = loadState) {
                LandscapeSurahLoadState.Loading -> {
                    LandscapeBorderlessShimmer()
                }
                is LandscapeSurahLoadState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.CloudOff,
                                contentDescription = null,
                                tint = SakinahGold,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Couldn't Load Verses",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    shadow = SmokedGlassTextShadow
                                ),
                                color = Color.White
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodySmall.copy(shadow = SmokedGlassTextShadow),
                                color = Color.White.copy(alpha = 0.75f),
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(14.dp))
                            Button(
                                onClick = { retryNonce++ },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = Color(0xFF0A0B0E)
                                ),
                                modifier = Modifier.testTag("landscape_tafsir_retry_button")
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Retry", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
                is LandscapeSurahLoadState.Loaded -> {
                    LandscapeSyncedAyahList(
                        payload = state.payload,
                        reciterName = quranSource.track.reciterName,
                        repository = repository,
                        playbackPositionMsFlow = playbackPositionMsFlow,
                        durationMs = durationMs,
                        readerLanguage = readerLanguage,
                        readerMode = readerMode,
                        onSeekTo = onSeekTo
                    )
                }
            }
        }
    }
}

/**
 * Isolated composable observing [playbackPositionMsFlow] so only the verse stream updates
 * active ayah highlights & smooth auto-scroll using exact Quran.com v4 timestamps when supported,
 * proportional character-weighted fallback for custom reciters, and free-read mode for partial clips.
 */
@Composable
private fun LandscapeSyncedAyahList(
    payload: SurahReaderPayload,
    reciterName: String,
    repository: QuranTafsirRepository,
    playbackPositionMsFlow: StateFlow<Long>,
    durationMs: Long,
    readerLanguage: QuranReaderLanguage,
    readerMode: QuranReaderMode,
    onSeekTo: (Long) -> Unit
) {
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
    val synced = syncResult as? ActiveVerseSyncResult.Synced
    val isBismillahActive = synced?.isBismillahActive == true
    val activeAyahIndex = if (isBismillahActive) null else synced?.activeIndex

    val showBismillahHeader = payload.surahNumber != 1 && payload.surahNumber != 9
    val itemOffsetForHeader = if (showBismillahHeader) 1 else 0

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

    // Smooth centered auto-scroll (disabled automatically for partial/mid-Surah clips)
    LaunchedEffect(activeAyahIndex, isPartialClip, payload.surahNumber, durationMs > 0L) {
        if (isPartialClip || activeAyahIndex == null) return@LaunchedEffect
        if (payload.ayahs.isEmpty() || durationMs <= 0L) return@LaunchedEffect
        if (isUserDragging) return@LaunchedEffect
        val now = System.currentTimeMillis()
        if (lastUserDragEndedMs in 1L until Long.MAX_VALUE && now - lastUserDragEndedMs < 4_000L) {
            return@LaunchedEffect
        }
        val targetListIndex = (activeAyahIndex + itemOffsetForHeader)
            .coerceIn(0, payload.ayahs.lastIndex + itemOffsetForHeader)
        try {
            smoothCenterVerseInList(listState = listState, targetListIndex = targetListIndex)
        } catch (_: Throwable) {
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("landscape_verses_lazy_column"),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        if (showBismillahHeader) {
            item(key = "landscape_bismillah_${payload.surahNumber}") {
                val bismillahAlpha by animateFloatAsState(
                    targetValue = if (isPartialClip || isBismillahActive) 1.0f else 0.60f,
                    animationSpec = tween(durationMillis = 280),
                    label = "bismillah_focus_alpha"
                )
                Text(
                    text = BISMILLAH_ARABIC_TEXT,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = AmiriFontFamily,
                        fontSize = 24.sp,
                        shadow = SmokedGlassTextShadow
                    ),
                    color = Color.White.copy(alpha = bismillahAlpha),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                )
            }
        }

        itemsIndexed(
            items = payload.ayahs,
            key = { _, ayah -> "ls_${payload.surahNumber}_${ayah.numberInSurah}" }
        ) { index, ayah ->
            val isActive = !isPartialClip && activeAyahIndex == index
            val targetAlpha = if (isPartialClip || isActive) 1.0f else 0.45f
            val animatedAlpha by animateFloatAsState(
                targetValue = targetAlpha,
                animationSpec = tween(durationMillis = 280),
                label = "ayah_focus_alpha"
            )

            LandscapeBorderlessAyahItem(
                surahNumber = payload.surahNumber,
                ayah = ayah,
                isActive = isActive,
                contentAlpha = animatedAlpha,
                readerLanguage = readerLanguage,
                readerMode = readerMode,
                onClick = {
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
            )
        }

        item(key = "landscape_bottom_breathing_room") {
            Spacer(Modifier.height(64.dp))
        }
    }
}

/**
 * Completely borderless Ayah row floating cleanly over the background:
 * small Surah:Ayah pill badge, crisp Arabic (Amiri), and selected translation or Tafsir directly underneath.
 */
@Composable
private fun LandscapeBorderlessAyahItem(
    surahNumber: Int,
    ayah: SurahAyahItem,
    isActive: Boolean,
    contentAlpha: Float,
    readerLanguage: QuranReaderLanguage,
    readerMode: QuranReaderMode,
    onClick: () -> Unit
) {
    val palette = LocalSakinahPalette.current
    val bodyText = remember(ayah, readerLanguage, readerMode) {
        ayah.resolveDisplayText(readerLanguage, readerMode)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .alpha(contentAlpha)
            .padding(vertical = 4.dp)
            .testTag("landscape_ayah_${surahNumber}_${ayah.numberInSurah}")
    ) {
        // Small Surah:Ayah pill badge (e.g., 2:1, 2:2)
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(
                    if (isActive) palette.accent.copy(alpha = 0.28f)
                    else Color.White.copy(alpha = 0.14f)
                )
                .padding(horizontal = 9.dp, vertical = 2.5.dp)
        ) {
            Text(
                text = "$surahNumber:${ayah.numberInSurah}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    shadow = SmokedGlassTextShadow
                ),
                color = Color.White
            )
        }

        Spacer(Modifier.height(8.dp))

        // Crisp Arabic Verse (Amiri font, bright white with drop shadow)
        Text(
            text = ayah.arabicText,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFamily = AmiriFontFamily,
                fontSize = if (readerMode == QuranReaderMode.TRANSLATION) 26.sp else 22.sp,
                lineHeight = if (readerMode == QuranReaderMode.TRANSLATION) 42.sp else 36.sp,
                shadow = SmokedGlassTextShadow
            ),
            color = Color.White,
            textAlign = TextAlign.End,
            modifier = Modifier.fillMaxWidth()
        )

        if (bodyText.isNotBlank()) {
            Spacer(Modifier.height(7.dp))
            Text(
                text = bodyText,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = if (readerMode == QuranReaderMode.TAFSIR) 13.5.sp else 14.sp,
                    lineHeight = if (readerMode == QuranReaderMode.TAFSIR) 21.sp else 20.sp,
                    fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
                    shadow = SmokedGlassTextShadow
                ),
                color = Color.White.copy(alpha = 0.94f)
            )
        }
    }
}

@Composable
private fun LandscapeSeekBarSection(
    playbackPositionMsFlow: StateFlow<Long>,
    durationMs: Long,
    onSeekTo: (Long) -> Unit
) {
    val positionMs by playbackPositionMsFlow.collectAsStateWithLifecycle()
    val safeDuration = durationMs.coerceAtLeast(1L)
    val progress = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val remaining = (durationMs - positionMs).coerceAtLeast(0L)

    Column(modifier = Modifier.fillMaxWidth()) {
        Slider(
            value = progress,
            onValueChange = { frac -> onSeekTo((frac * safeDuration).toLong()) },
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color.White,
                inactiveTrackColor = Color.White.copy(alpha = 0.26f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .testTag("landscape_seek_slider")
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatCompactTimeMs(positionMs),
                style = MaterialTheme.typography.labelSmall.copy(shadow = SmokedGlassTextShadow),
                color = Color.White.copy(alpha = 0.80f)
            )
            Text(
                text = "-${formatCompactTimeMs(remaining)}",
                style = MaterialTheme.typography.labelSmall.copy(shadow = SmokedGlassTextShadow),
                color = Color.White.copy(alpha = 0.80f)
            )
        }
    }
}

@Composable
private fun LandscapeBorderlessShimmer() {
    val transition = rememberInfiniteTransition(label = "landscape_shimmer")
    val shimmerAlpha by transition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.20f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "landscape_shimmer_alpha"
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 6.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        repeat(4) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(16.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = shimmerAlpha))
                )
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.86f)
                        .height(22.dp)
                        .align(Alignment.End)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = shimmerAlpha))
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.72f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.White.copy(alpha = shimmerAlpha * 0.75f))
                )
            }
        }
    }
}

private fun formatCompactTimeMs(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%02d:%02d", minutes, seconds)
    }
}

private fun formatCompactSpeed(speed: Float): String {
    return if (abs(speed - speed.toInt().toFloat()) < 0.01f) {
        "${speed.toInt()}×"
    } else {
        "${speed}×"
    }
}
