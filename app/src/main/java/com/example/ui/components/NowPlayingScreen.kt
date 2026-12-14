package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.SurfaceTexture
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.TextureView
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Water
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.audio.AmbientIconCatalog
import com.example.audio.BackgroundVideoPreloader
import com.example.audio.applyCenterCropMatrix
import com.example.data.AmbientChannel
import com.example.data.AmbientChannelState
import com.example.data.AppLanguage
import com.example.data.BackgroundVideo
import com.example.data.CustomAmbientSound
import com.example.data.DownloadedSurahRecord
import com.example.data.PlaybackSource
import com.example.data.PlayerUiState
import com.example.data.QuranReaderLanguage
import com.example.data.QuranReaderMode
import com.example.data.QuranTafsirRepository
import com.example.data.Reciter
import com.example.data.SleepTimerOption
import com.example.data.SleepTimerUiState
import com.example.data.StoryPlayerBackgroundMode
import com.example.data.UserFavorite
import com.example.ui.screens.ReciterAvatar
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.ArabicDisplayStyle
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.LocalSakinahPalette
import com.example.ui.theme.LocalSakinahStrings
import com.example.ui.theme.MidnightSlate
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SakinahGold
import com.example.ui.theme.SakinahIndigo
import com.example.ui.theme.SakinahRose
import com.example.ui.theme.SakinahTeal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class NowPlayingSheet {
    AMBIENT_MIXER,
    SLEEP_TIMER,
    SETTINGS_MENU,
    MORE_OPTIONS,
    CAST_OUTPUT,
    QUEUE_LIST,
    STORY_BACKGROUND
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
    playerState: PlayerUiState,
    playbackPositionMsFlow: kotlinx.coroutines.flow.StateFlow<Long> = kotlinx.coroutines.flow.MutableStateFlow(playerState.positionMs),
    isAdmin: Boolean = false,
    activeLanguage: AppLanguage = AppLanguage.ENGLISH,
    quranReaderLanguage: QuranReaderLanguage = QuranReaderLanguage.ENGLISH,
    quranReaderMode: QuranReaderMode = QuranReaderMode.TRANSLATION,
    isLandscapeTafsirOpen: Boolean = true,
    onToggleLandscapeTafsir: () -> Unit = {},
    isPortraitLyricsOpen: Boolean = false,
    onTogglePortraitLyrics: () -> Unit = {},
    onClosePortraitLyrics: () -> Unit = {},
    onSetQuranReaderLanguage: (QuranReaderLanguage) -> Unit = {},
    onSetQuranReaderMode: (QuranReaderMode) -> Unit = {},
    quranTafsirRepository: QuranTafsirRepository? = null,
    reciters: List<Reciter>,
    ambientChannels: List<AmbientChannelState>,
    customAmbientSounds: List<CustomAmbientSound>,
    activeCustomAmbient: CustomAmbientSound?,
    customAmbientVolume: Float,
    mainAudioVolume: Float = 1.0f,
    mainAudioMuted: Boolean = false,
    ambientMasterVolume: Float = 1.0f,
    ambientMasterMuted: Boolean = false,
    storyBackgroundMode: StoryPlayerBackgroundMode = StoryPlayerBackgroundMode.ARTWORK_GLOW,
    storyCustomBackgroundUrl: String = "",
    backgroundVideos: List<BackgroundVideo>,
    selectedBackgroundId: String,
    isBackgroundBuffering: Boolean = false,
    favorites: List<UserFavorite>,
    sleepTimerState: SleepTimerUiState,
    offlineDownloads: List<DownloadedSurahRecord> = emptyList(),
    downloadProgress: Map<String, Int> = emptyMap(),
    onCollapse: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onCycleSpeed: () -> Unit,
    onSetSpeed: (Float) -> Unit,
    onDownloadCurrentInApp: () -> Unit,
    onExportCurrentToDevice: () -> Unit = {},
    onToggleFavoriteCurrent: () -> Unit,
    onSetMainAudioVolume: (Float) -> Unit = {},
    onToggleMainAudioMute: () -> Unit = {},
    onSetAmbientMasterVolume: (Float) -> Unit = {},
    onToggleAmbientMasterMute: () -> Unit = {},
    onToggleAmbient: (AmbientChannel) -> Unit,
    onSetAmbientVolume: (AmbientChannel, Float) -> Unit,
    onToggleCustomAmbient: (CustomAmbientSound) -> Unit,
    onSetCustomAmbientVolume: (Float) -> Unit,
    onTurnOffAllAmbient: () -> Unit,
    onSelectBackground: (String) -> Unit,
    onSetStoryBackgroundMode: (StoryPlayerBackgroundMode) -> Unit = {},
    onSetStoryCustomBackgroundUrl: (String) -> Unit = {},
    onSelectSleepTimer: (SleepTimerOption) -> Unit,
    onPlayQueueIndex: (Int) -> Unit,
    onPlayEpisodeQueueIndex: (Int) -> Unit = {},
    onOpenReciterSwitcher: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val resolvedTafsirRepository = remember(quranTafsirRepository, context) {
        quranTafsirRepository ?: QuranTafsirRepository(context.applicationContext)
    }

    val palette = LocalSakinahPalette.current
    val strings = LocalSakinahStrings.current
    val source = playerState.currentSource ?: return

    var activeSheet by remember { mutableStateOf<NowPlayingSheet?>(null) }

    BackHandler(enabled = isPortraitLyricsOpen, onBack = onClosePortraitLyrics)
    BackHandler(enabled = !isPortraitLyricsOpen, onBack = onCollapse)

    val activeChannels = remember(ambientChannels) {
        ambientChannels.filter { it.enabled && it.volume > 0.01f }
    }
    val ambientPillLabel = remember(activeCustomAmbient, activeChannels, strings) {
        when {
            activeCustomAmbient != null -> activeCustomAmbient.title
            activeChannels.size == 1 -> activeChannels.first().channel.shortLabel
            activeChannels.size > 1 -> "${activeChannels.first().channel.shortLabel} +${activeChannels.size - 1}"
            else -> strings.ambientOff
        }
    }
    val ambientPillIcon = remember(activeCustomAmbient, activeChannels) {
        when {
            activeCustomAmbient != null -> AmbientIconCatalog.resolveIcon(activeCustomAmbient.iconName)
            activeChannels.isEmpty() -> Icons.Rounded.WaterDrop
            else -> when (activeChannels.first().channel) {
                AmbientChannel.RAIN -> Icons.Rounded.WaterDrop
                AmbientChannel.OCEAN -> Icons.Rounded.Waves
                AmbientChannel.WIND -> Icons.Rounded.Air
                AmbientChannel.STREAM -> Icons.Rounded.Water
            }
        }
    }
    val isAnyAmbientActive = activeCustomAmbient != null || activeChannels.isNotEmpty()
    val isStoryOrEpisode = source is PlaybackSource.SeriesEpisodeTrack || source is PlaybackSource.AudioStory

    val (trackTitle, artistName, avatarPhotoUrl) = when (source) {
        is PlaybackSource.QuranTrack -> {
            val reciter = reciters.firstOrNull { it.id == source.track.reciterId }
            val title = source.track.customTitle ?: "${source.track.surahInfo.number}. ${source.track.surahInfo.englishName}"
            Triple(title, source.track.reciterName, reciter?.photoUrl)
        }
        is PlaybackSource.AudioStory -> {
            Triple(source.episode.title, source.episode.speaker, source.episode.coverUrl)
        }
        is PlaybackSource.SeriesEpisodeTrack -> {
            Triple(
                source.episode.title,
                "${source.series.title} · ${source.series.narrator.ifBlank { source.series.seriesType }}",
                source.episode.effectiveArtworkUrl(source.series)
            )
        }
    }

    val canSkipNext = when (source) {
        is PlaybackSource.QuranTrack -> true
        is PlaybackSource.SeriesEpisodeTrack -> playerState.episodeQueueIndex + 1 < playerState.episodeQueue.size
        is PlaybackSource.AudioStory -> false
    }

    val isFav = when (source) {
        is PlaybackSource.QuranTrack -> favorites.any {
            it.favType == "surah" &&
                it.reciterId == source.track.reciterId &&
                it.surahNumber == source.track.surahInfo.number.toLong()
        }
        is PlaybackSource.SeriesEpisodeTrack -> favorites.any {
            it.favType == "story" && it.targetId == source.episode.id
        }
        is PlaybackSource.AudioStory -> favorites.any {
            it.favType == "story" && it.targetId == source.episode.id
        }
    }

    var verticalDragTotal by remember { mutableFloatStateOf(0f) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        val isLandscapeSplit = maxWidth > maxHeight && maxWidth >= 520.dp
        androidx.compose.runtime.LaunchedEffect(isLandscapeSplit) {
            if (isLandscapeSplit && isPortraitLyricsOpen) {
                onClosePortraitLyrics()
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(isPortraitLyricsOpen, isLandscapeSplit) {
                    if (isPortraitLyricsOpen || isLandscapeSplit) return@pointerInput
                    detectVerticalDragGestures(
                        onDragStart = { verticalDragTotal = 0f },
                        onVerticalDrag = { _, dragAmount ->
                            if (dragAmount > 0f) {
                                verticalDragTotal += dragAmount
                                if (verticalDragTotal > 140f) {
                                    verticalDragTotal = 0f
                                    onCollapse()
                                }
                            }
                        },
                        onDragEnd = { verticalDragTotal = 0f }
                    )
                }
        ) {
        // Customizable Story / Episode Background Layer
        if (isStoryOrEpisode) {
            val episodeArtUrl = when (source) {
                is PlaybackSource.SeriesEpisodeTrack -> source.episode.effectiveArtworkUrl(source.series)
                is PlaybackSource.AudioStory -> source.episode.coverUrl
                else -> null
            }
            val seriesDefaultBgUrl = (source as? PlaybackSource.SeriesEpisodeTrack)?.series?.defaultBackgroundUrl
            val isStoryPortraitBlurred = !isLandscapeSplit && isPortraitLyricsOpen
            val isStoryLandscapeBlurred = isLandscapeSplit && isLandscapeTafsirOpen
            val isStoryBlurred = isStoryPortraitBlurred || isStoryLandscapeBlurred
            val storySmokedAlpha by animateFloatAsState(
                targetValue = when {
                    isStoryPortraitBlurred -> 0.40f
                    isStoryLandscapeBlurred -> 0.35f
                    else -> 0f
                },
                animationSpec = tween(durationMillis = 220, easing = SakinahFluidEasing),
                label = "story_bg_smoked_overlay"
            )
            Box(
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (isStoryBlurred) {
                                Modifier.blur(if (isStoryPortraitBlurred) 16.dp else 10.dp)
                            } else {
                                Modifier
                            }
                        )
                ) {
                    StoryPlayerBackgroundLayer(
                        mode = storyBackgroundMode,
                        episodeArtworkUrl = episodeArtUrl,
                        seriesDefaultBackgroundUrl = seriesDefaultBgUrl,
                        customBackgroundUrl = storyCustomBackgroundUrl
                    )
                }
                if (storySmokedAlpha > 0.005f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = storySmokedAlpha))
                    )
                }
            }
        }

        // Atmospheric scrim only in Portrait player mode when Lyrics are closed; Portrait Lyrics and Landscape Tafsir
        // apply a uniform full-background smoked-glass blur overlay inside PersistentCinematicBackgroundHost.
        if (!isLandscapeSplit && !isPortraitLyricsOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.48f),
                            0.22f to Color.Black.copy(alpha = 0.12f),
                            0.52f to Color.Black.copy(alpha = 0.18f),
                            0.76f to Color.Black.copy(alpha = 0.66f),
                            1.0f to Color.Black.copy(alpha = 0.88f)
                        )
                    )
            )
        }

        if (isLandscapeSplit) {
            LandscapeNowPlayingSplitView(
                source = source,
                playerState = playerState,
                playbackPositionMsFlow = playbackPositionMsFlow,
                readerLanguage = quranReaderLanguage,
                readerMode = quranReaderMode,
                isLandscapeTafsirOpen = isLandscapeTafsirOpen,
                onToggleLandscapeTafsir = onToggleLandscapeTafsir,
                onSetReaderLanguage = onSetQuranReaderLanguage,
                onSetReaderMode = onSetQuranReaderMode,
                quranTafsirRepository = resolvedTafsirRepository,
                trackTitle = trackTitle,
                artistName = artistName,
                avatarPhotoUrl = avatarPhotoUrl,
                isFav = isFav,
                canSkipNext = canSkipNext,
                isStoryOrEpisode = isStoryOrEpisode,
                ambientPillLabel = ambientPillLabel,
                ambientPillIcon = ambientPillIcon,
                isAnyAmbientActive = isAnyAmbientActive,
                sleepTimerState = sleepTimerState,
                onCollapse = onCollapse,
                onTogglePlayPause = onTogglePlayPause,
                onSeekTo = onSeekTo,
                onSkipNext = onSkipNext,
                onSkipPrevious = onSkipPrevious,
                onCycleSpeed = onCycleSpeed,
                onToggleFavoriteCurrent = onToggleFavoriteCurrent,
                onOpenAmbientMixer = { activeSheet = NowPlayingSheet.AMBIENT_MIXER },
                onOpenSleepTimer = { activeSheet = NowPlayingSheet.SLEEP_TIMER },
                onOpenMoreOptions = { activeSheet = NowPlayingSheet.MORE_OPTIONS },
                onOpenQueue = { activeSheet = NowPlayingSheet.QUEUE_LIST },
                onOpenReciterSwitcher = onOpenReciterSwitcher,
                modifier = Modifier.fillMaxSize()
            )
        } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Top Center Drag-Handle Pill
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onCollapse)
                    .padding(top = 8.dp, bottom = 10.dp)
                    .testTag("now_playing_collapse_button"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.52f))
                )
            }

            // 2. Top Bar: Left Ambient Pill + Optional Active Sleep Badge + Right Gear Settings Circle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.42f),
                    border = BorderStroke(
                        1.dp,
                        if (isAnyAmbientActive) palette.accent.copy(alpha = if (palette.isSmokedGlass) 0.45f else 0.55f) else Color.White.copy(alpha = 0.16f)
                    ),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { activeSheet = NowPlayingSheet.AMBIENT_MIXER }
                        .testTag("now_playing_ambient_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = ambientPillIcon,
                            contentDescription = "Ambient sound",
                            tint = if (isAnyAmbientActive) palette.accent else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = ambientPillLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (sleepTimerState.isActive) {
                        val badgeLabel = if (sleepTimerState.selectedOption == SleepTimerOption.END_OF_SURAH) {
                            "End of Surah"
                        } else {
                            formatZeroPaddedMs(sleepTimerState.remainingMs)
                        }
                        Surface(
                            shape = CircleShape,
                            color = palette.accentSecondary.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, palette.accentSecondary.copy(alpha = if (palette.isSmokedGlass) 0.35f else 0.55f)),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { activeSheet = NowPlayingSheet.SLEEP_TIMER }
                                .testTag("now_playing_sleep_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bedtime,
                                    contentDescription = "Active sleep timer",
                                    tint = palette.accentSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = badgeLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.accentSecondary
                                )
                            }
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.42f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .clickable { activeSheet = NowPlayingSheet.SETTINGS_MENU }
                            .testTag("now_playing_settings_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Player Settings",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Open cinematic space for background video, single-line centered Portrait Arabic Lyrics, OR Episode Artwork Showcase
            if (isPortraitLyricsOpen) {
                PortraitCenteredActiveVerseDisplay(
                    source = source,
                    playbackPositionMsFlow = playbackPositionMsFlow,
                    durationMs = playerState.durationMs,
                    repository = resolvedTafsirRepository,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            } else if (isStoryOrEpisode) {
                Spacer(Modifier.weight(0.55f))
                val showcaseArtUrl = avatarPhotoUrl
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xFF141A24),
                    shadowElevation = 18.dp,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                    modifier = Modifier
                        .size(220.dp)
                        .graphicsLayer {}
                        .testTag("now_playing_episode_artwork")
                ) {
                    AnimatedContent(
                        targetState = showcaseArtUrl,
                        transitionSpec = {
                            fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(140))
                        },
                        label = "now_playing_episode_artwork_fade"
                    ) { artUrl ->
                        if (!artUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = artUrl,
                                contentDescription = trackTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.img_story_cover),
                                contentDescription = trackTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
                if (isAdmin) {
                    Spacer(Modifier.height(14.dp))
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.46f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { activeSheet = NowPlayingSheet.STORY_BACKGROUND }
                            .testTag("now_playing_change_background_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Wallpaper,
                                contentDescription = "Change Background",
                                tint = SakinahGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Change Background",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                        }
                    }
                }
                Spacer(Modifier.weight(0.65f))
            } else {
                Spacer(Modifier.weight(1f))
            }

            if (playerState.errorMessage != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SakinahRose.copy(alpha = 0.24f),
                    border = BorderStroke(1.dp, SakinahRose.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp)
                ) {
                    Text(
                        text = playerState.errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // 3. Lower-Middle Info Row: Reciter Avatar | Bold White Surah Title + Reciter Name | Favorite Star Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ReciterAvatar(
                    photoUrl = avatarPhotoUrl,
                    name = artistName,
                    size = 50.dp,
                    modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                )

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = trackTitle,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(3.dp))
                    if (source is PlaybackSource.QuranTrack) {
                        ClickableReciterButton(
                            reciterName = artistName,
                            textColor = Color.White.copy(alpha = 0.72f),
                            fontSize = 12.sp,
                            chevronSizeDp = 15,
                            onClick = onOpenReciterSwitcher,
                            modifier = Modifier.testTag("now_playing_reciter_switcher_button")
                        )
                    } else {
                        Text(
                            text = artistName,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.width(10.dp))

                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = if (isFav) 0.22f else 0.12f),
                    border = BorderStroke(
                        1.dp,
                        if (isFav) SakinahGold.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.18f)
                    ),
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onToggleFavoriteCurrent)
                        .testTag("now_playing_favorite_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = if (isStoryOrEpisode) "Favorite Story" else "Favorite Surah",
                            tint = if (isFav) SakinahGold else Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(28.dp))

            // 4. Main Controls Row: Speed ("1×") | Previous | Large White Play/Pause | Next | Three-dots ("•••")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 52.dp, height = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onCycleSpeed)
                        .testTag("now_playing_speed_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = formatSpeedLabel(playerState.playbackSpeed),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (abs(playerState.playbackSpeed - 1.0f) > 0.05f) SakinahTeal else Color.White.copy(alpha = 0.9f)
                    )
                }

                IconButton(
                    onClick = onSkipPrevious,
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("now_playing_prev_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous / Rewind",
                        tint = Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("now_playing_play_pause_button"),
                    contentAlignment = Alignment.Center
                ) {
                    if (playerState.isBuffering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(34.dp),
                            color = Color.White,
                            strokeWidth = 3.dp
                        )
                    } else {
                        Icon(
                            imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(48.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onSkipNext,
                    enabled = canSkipNext,
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("now_playing_next_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = if (source is PlaybackSource.SeriesEpisodeTrack) "Next Episode" else "Next Surah",
                        tint = if (canSkipNext) Color.White else Color.White.copy(alpha = 0.35f),
                        modifier = Modifier.size(34.dp)
                    )
                }

                IconButton(
                    onClick = { activeSheet = NowPlayingSheet.MORE_OPTIONS },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("now_playing_more_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreHoriz,
                        contentDescription = "More options & Sleep Timer",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // 5. Isolated Seek Bar & Timestamps (updates independently without recomposing the full player)
            NowPlayingTimelineSection(
                playbackPositionMsFlow = playbackPositionMsFlow,
                durationMs = playerState.durationMs,
                onSeekTo = onSeekTo
            )

            Spacer(Modifier.height(14.dp))

            // 6. Bottom 4-Icon Utility Bar: Speaker/Volume | Arabic "ق" (Quran text) | Cast | Queue
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { activeSheet = NowPlayingSheet.AMBIENT_MIXER },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("now_playing_util_volume")
                ) {
                    Icon(
                        imageVector = if (isAnyAmbientActive) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = "Ambient Mixer & Volume",
                        tint = if (isAnyAmbientActive) palette.accent else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(23.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (isPortraitLyricsOpen) Color.White.copy(alpha = 0.20f) else Color.Transparent
                        )
                        .then(
                            if (isPortraitLyricsOpen) {
                                Modifier.border(
                                    width = 1.dp,
                                    color = palette.accent.copy(alpha = 0.72f),
                                    shape = CircleShape
                                )
                            } else {
                                Modifier
                            }
                        )
                        .clickable {
                            activeSheet = null
                            onTogglePortraitLyrics()
                        }
                        .testTag("now_playing_util_quran"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "ق",
                        fontFamily = AmiriFontFamily,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            isPortraitLyricsOpen -> palette.accent
                            source is PlaybackSource.QuranTrack -> Color.White.copy(alpha = 0.92f)
                            else -> Color.White.copy(alpha = 0.58f)
                        }
                    )
                }

                IconButton(
                    onClick = { activeSheet = NowPlayingSheet.CAST_OUTPUT },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("now_playing_util_cast")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Cast,
                        contentDescription = "Audio Output & Cast",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(22.dp)
                    )
                }

                IconButton(
                    onClick = { activeSheet = NowPlayingSheet.QUEUE_LIST },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("now_playing_util_queue")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = "Surah Queue",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
        }
        }
    }

    // --- Modal Bottom Sheets ---
    if (activeSheet != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { activeSheet = null },
            sheetState = sheetState,
            containerColor = if (palette.isSmokedGlass) Color(0xF0121214) else MidnightSlate,
            contentColor = palette.textPrimary
        ) {
            AnimatedContent(
                targetState = activeSheet,
                transitionSpec = {
                    (fadeIn(tween(220, easing = SakinahFluidEasing)) +
                        slideInVertically(tween(220, easing = SakinahFluidEasing)) { (it * 0.05f).toInt().coerceAtMost(24) })
                        .togetherWith(fadeOut(tween(150)))
                },
                label = "now_playing_sheet_content"
            ) { sheet ->
                when (sheet) {
                    NowPlayingSheet.AMBIENT_MIXER -> {
                        AmbientSelectorSheetContent(
                            mainAudioVolume = mainAudioVolume,
                            mainAudioMuted = mainAudioMuted,
                            ambientMasterVolume = ambientMasterVolume,
                            ambientMasterMuted = ambientMasterMuted,
                            onSetMainAudioVolume = onSetMainAudioVolume,
                            onToggleMainAudioMute = onToggleMainAudioMute,
                            onSetAmbientMasterVolume = onSetAmbientMasterVolume,
                            onToggleAmbientMasterMute = onToggleAmbientMasterMute,
                            channels = ambientChannels,
                            customSounds = customAmbientSounds,
                            activeCustomSound = activeCustomAmbient,
                            customVolume = customAmbientVolume,
                            isMainPlaying = playerState.isPlaying,
                            onTurnOffAll = onTurnOffAllAmbient,
                            onToggleChannel = onToggleAmbient,
                            onSetChannelVolume = onSetAmbientVolume,
                            onToggleCustomSound = onToggleCustomAmbient,
                            onSetCustomVolume = onSetCustomAmbientVolume,
                            onClose = { activeSheet = null }
                        )
                    }

                    NowPlayingSheet.STORY_BACKGROUND -> {
                        StoryBackgroundSheetContent(
                            currentMode = storyBackgroundMode,
                            customUrl = storyCustomBackgroundUrl,
                            hasSeriesDefaultBg = !(source as? PlaybackSource.SeriesEpisodeTrack)?.series?.defaultBackgroundUrl.isNullOrBlank(),
                            onSelectMode = onSetStoryBackgroundMode,
                            onSetCustomUrl = onSetStoryCustomBackgroundUrl,
                            onClose = { activeSheet = null }
                        )
                    }

                    NowPlayingSheet.SLEEP_TIMER -> {
                        SleepTimerSheetContent(
                            sleepTimerState = sleepTimerState,
                            onSelectOption = { opt ->
                                onSelectSleepTimer(opt)
                                if (opt == SleepTimerOption.OFF) activeSheet = null
                            }
                        )
                    }

                    NowPlayingSheet.MORE_OPTIONS, NowPlayingSheet.SETTINGS_MENU -> {
                        val activeTrackId = (source as? PlaybackSource.QuranTrack)?.track?.trackId
                        val isDownloaded = activeTrackId != null && offlineDownloads.any { it.trackId == activeTrackId }
                        val activeProgressPct = activeTrackId?.let { downloadProgress[it] }
                        MoreAndSettingsSheetContent(
                            source = source,
                            isAdmin = isAdmin,
                            playbackSpeed = playerState.playbackSpeed,
                            sleepTimerState = sleepTimerState,
                            backgroundVideos = backgroundVideos,
                            selectedBackgroundId = selectedBackgroundId,
                            isBackgroundBuffering = isBackgroundBuffering,
                            isCurrentDownloaded = isDownloaded,
                            currentDownloadProgress = activeProgressPct,
                            onOpenSleepTimer = { activeSheet = NowPlayingSheet.SLEEP_TIMER },
                            onSetSpeed = onSetSpeed,
                            onSelectBackground = onSelectBackground,
                            onDownloadCurrentInApp = onDownloadCurrentInApp,
                            onExportCurrentToDevice = {
                                onExportCurrentToDevice()
                                activeSheet = null
                            },
                            onOpenAmbient = { activeSheet = NowPlayingSheet.AMBIENT_MIXER },
                            onOpenStoryBackground = if (isStoryOrEpisode && isAdmin) {
                                { activeSheet = NowPlayingSheet.STORY_BACKGROUND }
                            } else null
                        )
                    }

                    NowPlayingSheet.CAST_OUTPUT -> {
                        CastAndAudioOutputSheet()
                    }

                    NowPlayingSheet.QUEUE_LIST -> {
                        SurahQueueSheetContent(
                            playerState = playerState,
                            onPlayIndex = { idx ->
                                onPlayQueueIndex(idx)
                                activeSheet = null
                            },
                            onPlayEpisodeIndex = { idx ->
                                onPlayEpisodeQueueIndex(idx)
                                activeSheet = null
                            }
                        )
                    }

                    null -> Unit
                }
            }
        }
    }
}

@Composable
private fun NowPlayingTimelineSection(
    playbackPositionMsFlow: kotlinx.coroutines.flow.StateFlow<Long>,
    durationMs: Long,
    onSeekTo: (Long) -> Unit
) {
    val positionMs by playbackPositionMsFlow.collectAsStateWithLifecycle()
    val duration = durationMs.coerceAtLeast(1L)
    val progressFraction = (positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    val remainingMs = (durationMs - positionMs).coerceAtLeast(0L)

    Column(modifier = Modifier.fillMaxWidth()) {
        ThickWhiteSeekBar(
            progress = progressFraction,
            onSeekFraction = { frac -> onSeekTo((frac * duration).toLong()) },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("now_playing_seek_slider")
        )

        Spacer(Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatZeroPaddedMs(positionMs),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.78f)
            )
            Text(
                text = "-${formatZeroPaddedMs(remainingMs)}",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.78f)
            )
        }
    }
}

@Composable
private fun ThickWhiteSeekBar(
    progress: Float,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    BoxWithConstraints(
        modifier = modifier
            .height(28.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    if (size.width > 0) {
                        onSeekFraction((offset.x / size.width.toFloat()).coerceIn(0f, 1f))
                    }
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    if (size.width > 0) {
                        onSeekFraction((change.position.x / size.width.toFloat()).coerceIn(0f, 1f))
                    }
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        val trackWidthPx = with(density) { maxWidth.toPx().coerceAtLeast(1f) }
        val clamped = progress.coerceIn(0f, 1f)

        // Dark translucent track
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.24f))
        )
        // Thick rounded white active bar
        Box(
            modifier = Modifier
                .fillMaxWidth(clamped)
                .height(6.dp)
                .clip(CircleShape)
                .background(Color.White)
        )
        // Subtle crisp white knob aligned on track
        val knobSizePx = with(density) { 12.dp.toPx() }
        val knobX = ((clamped * trackWidthPx) - (knobSizePx / 2f)).coerceIn(0f, (trackWidthPx - knobSizePx).coerceAtLeast(0f))
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = Color.White,
                radius = 6.dp.toPx(),
                center = Offset(x = knobX + knobSizePx / 2f, y = size.height / 2f)
            )
        }
    }
}

@Composable
private fun AmbientSelectorSheetContent(
    mainAudioVolume: Float,
    mainAudioMuted: Boolean,
    ambientMasterVolume: Float,
    ambientMasterMuted: Boolean,
    onSetMainAudioVolume: (Float) -> Unit,
    onToggleMainAudioMute: () -> Unit,
    onSetAmbientMasterVolume: (Float) -> Unit,
    onToggleAmbientMasterMute: () -> Unit,
    channels: List<AmbientChannelState>,
    customSounds: List<CustomAmbientSound>,
    activeCustomSound: CustomAmbientSound?,
    customVolume: Float,
    isMainPlaying: Boolean,
    onTurnOffAll: () -> Unit,
    onToggleChannel: (AmbientChannel) -> Unit,
    onSetChannelVolume: (AmbientChannel, Float) -> Unit,
    onToggleCustomSound: (CustomAmbientSound) -> Unit,
    onSetCustomVolume: (Float) -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalSakinahPalette.current
    val publishedCustom = remember(customSounds) { customSounds.filter { it.published } }
    val anyActive = activeCustomSound != null || channels.any { it.enabled }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Sound & Ambient Mixer", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                Text(
                    text = if (isMainPlaying) "Playing alongside recitation" else "Auto-syncs when audio plays",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (palette.isSmokedGlass) palette.textSecondary else palette.accent
                )
            }
            OutlinedButton(
                onClick = {
                    onTurnOffAll()
                    onClose()
                },
                enabled = anyActive,
                border = BorderStroke(1.dp, if (anyActive) palette.danger.copy(alpha = 0.5f) else palette.glassBorder)
            ) {
                Text("Off", color = if (anyActive) palette.danger else palette.textSecondary)
            }
        }

        Spacer(Modifier.height(14.dp))

        // Dual Independent Volume Sliders at top of Sound / Ambient Mixer
        DualVolumeControlsSection(
            mainAudioVolume = mainAudioVolume,
            mainAudioMuted = mainAudioMuted,
            ambientMasterVolume = ambientMasterVolume,
            ambientMasterMuted = ambientMasterMuted,
            onSetMainAudioVolume = onSetMainAudioVolume,
            onToggleMainAudioMute = onToggleMainAudioMute,
            onSetAmbientMasterVolume = onSetAmbientMasterVolume,
            onToggleAmbientMasterMute = onToggleAmbientMasterMute
        )

        Spacer(Modifier.height(16.dp))

        Text("Soundscapes", style = MaterialTheme.typography.labelLarge, color = palette.accentSecondary)
        Spacer(Modifier.height(8.dp))

        channels.forEach { state ->
            val icon = when (state.channel) {
                AmbientChannel.RAIN -> Icons.Rounded.WaterDrop
                AmbientChannel.OCEAN -> Icons.Rounded.Waves
                AmbientChannel.WIND -> Icons.Rounded.Air
                AmbientChannel.STREAM -> Icons.Rounded.Water
            }
            AmbientRowCard(
                icon = icon,
                title = state.channel.label,
                subtitle = state.channel.subtitle,
                enabled = state.enabled,
                volume = state.volume,
                onToggle = { onToggleChannel(state.channel) },
                onVolumeChange = { onSetChannelVolume(state.channel, it) },
                testTag = "ambient_toggle_${state.channel.name.lowercase()}"
            )
            Spacer(Modifier.height(8.dp))
        }

        publishedCustom.forEach { custom ->
            val isSelected = activeCustomSound?.id == custom.id
            val customIcon = remember(custom.iconName) { AmbientIconCatalog.resolveIcon(custom.iconName) }
            AmbientRowCard(
                icon = customIcon,
                title = custom.title,
                subtitle = custom.displaySubtitle,
                enabled = isSelected,
                volume = customVolume,
                onToggle = { onToggleCustomSound(custom) },
                onVolumeChange = onSetCustomVolume,
                testTag = "custom_ambient_${custom.id}"
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun AmbientRowCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean,
    volume: Float,
    onToggle: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    testTag: String
) {
    val palette = LocalSakinahPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = if (enabled) 0.08f else 0.03f))
            .border(
                1.dp,
                if (enabled) palette.accent.copy(alpha = if (palette.isSmokedGlass) 0.35f else 0.5f) else palette.glassBorder,
                RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (enabled) palette.accent else palette.textSecondary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
            }
            Switch(
                checked = enabled,
                onCheckedChange = { onToggle() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = palette.onAccent,
                    checkedTrackColor = palette.accent
                ),
                modifier = Modifier.testTag(testTag)
            )
        }
        if (enabled) {
            Slider(
                value = volume,
                onValueChange = onVolumeChange,
                colors = SliderDefaults.colors(
                    thumbColor = palette.accent,
                    activeTrackColor = palette.accent,
                    inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
            )
        }
    }
}

@Composable
private fun SleepTimerSheetContent(
    sleepTimerState: SleepTimerUiState,
    onSelectOption: (SleepTimerOption) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Bedtime,
                contentDescription = "Sleep Mode",
                tint = SakinahGold,
                modifier = Modifier.size(26.dp)
            )
            Column {
                Text("Sleep Mode", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                Text(
                    text = if (sleepTimerState.isActive) {
                        if (sleepTimerState.selectedOption == SleepTimerOption.END_OF_SURAH) {
                            "Stops Quran & ambient audio when Surah ends"
                        } else {
                            "Remaining: ${formatZeroPaddedMs(sleepTimerState.remainingMs)}"
                        }
                    } else {
                        "Smoothly pauses both Quran & ambient sound"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (sleepTimerState.isActive) SakinahGold else TextSecondary
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        SleepTimerOption.entries.forEach { option ->
            val selected = sleepTimerState.selectedOption == option
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (selected) SakinahGold.copy(alpha = 0.18f) else GlassSurface,
                border = BorderStroke(1.dp, if (selected) SakinahGold.copy(alpha = 0.6f) else GlassBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectOption(option) }
                    .testTag("sleep_timer_option_${option.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (option == SleepTimerOption.OFF) Icons.Rounded.Close else Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = if (selected) SakinahGold else TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (selected) SakinahGold else TextPrimary
                        )
                    }
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected",
                            tint = SakinahGold,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MoreAndSettingsSheetContent(
    source: PlaybackSource,
    isAdmin: Boolean = false,
    playbackSpeed: Float,
    sleepTimerState: SleepTimerUiState,
    backgroundVideos: List<BackgroundVideo>,
    selectedBackgroundId: String,
    isBackgroundBuffering: Boolean = false,
    isCurrentDownloaded: Boolean,
    currentDownloadProgress: Int?,
    onOpenSleepTimer: () -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSelectBackground: (String) -> Unit,
    onDownloadCurrentInApp: () -> Unit,
    onExportCurrentToDevice: () -> Unit,
    onOpenAmbient: () -> Unit,
    onOpenStoryBackground: (() -> Unit)? = null
) {
    val strings = LocalSakinahStrings.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
    ) {
        Text(strings.settingsAndSleep, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        Spacer(Modifier.height(14.dp))

        // Sleep Mode (Moon/Timer icon)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (sleepTimerState.isActive) SakinahGold.copy(alpha = 0.16f) else GlassSurface,
            border = BorderStroke(1.dp, if (sleepTimerState.isActive) SakinahGold.copy(alpha = 0.5f) else GlassBorder),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onOpenSleepTimer)
                .testTag("more_menu_sleep_timer")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.Bedtime, contentDescription = strings.sleepTimerTitle, tint = SakinahGold)
                    Column {
                        Text(strings.sleepTimerTitle, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            text = if (sleepTimerState.isActive) {
                                if (sleepTimerState.selectedOption == SleepTimerOption.END_OF_SURAH) "Active: End of Current Track"
                                else "Active: ${formatZeroPaddedMs(sleepTimerState.remainingMs)}"
                            } else "Off • Tap to set timer",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (sleepTimerState.isActive) SakinahGold else TextSecondary
                        )
                    }
                }
                Icon(Icons.Rounded.Timer, contentDescription = null, tint = SakinahGold)
            }
        }

        Spacer(Modifier.height(10.dp))

        if (onOpenStoryBackground != null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = GlassSurface,
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenStoryBackground)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.Wallpaper, contentDescription = "Change Background", tint = SakinahGold)
                    Column {
                        Text("Change Background", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text("Customize Story & Podcast player atmosphere", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        // Ambient Sound Mixer shortcut
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = GlassSurface,
            border = BorderStroke(1.dp, GlassBorder),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onOpenAmbient)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Rounded.Tune, contentDescription = strings.ambientMenuTitle, tint = SakinahTeal)
                Column {
                    Text(strings.ambientMenuTitle, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text(strings.ambientMixerSubtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
            }
        }

        if (source is PlaybackSource.QuranTrack) {
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (isCurrentDownloaded) SakinahTeal.copy(alpha = 0.14f) else GlassSurface,
                border = BorderStroke(1.dp, if (isCurrentDownloaded) SakinahTeal.copy(alpha = 0.5f) else GlassBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(enabled = !isCurrentDownloaded && currentDownloadProgress == null, onClick = onDownloadCurrentInApp)
                    .testTag("now_playing_download_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when {
                        currentDownloadProgress != null -> {
                            CircularProgressIndicator(
                                progress = { (currentDownloadProgress / 100f).coerceIn(0.05f, 1f) },
                                strokeWidth = 2.5.dp,
                                color = SakinahTeal,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        isCurrentDownloaded -> {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = strings.downloadedBadge, tint = SakinahTeal)
                        }
                        else -> {
                            Icon(Icons.Rounded.DownloadForOffline, contentDescription = strings.downloadInApp, tint = SakinahGold)
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                currentDownloadProgress != null -> "${strings.downloading} ($currentDownloadProgress%)"
                                isCurrentDownloaded -> strings.downloadedBadge
                                else -> strings.downloadInApp
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "${source.track.surahInfo.englishName} — ${source.track.reciterName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            if (isAdmin) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = GlassSurface,
                    border = BorderStroke(1.dp, GlassBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onExportCurrentToDevice)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = strings.saveMp3ToDevice, tint = SakinahGold)
                        Text(strings.saveMp3ToDevice, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.Speed, contentDescription = null, tint = SakinahTeal, modifier = Modifier.size(18.dp))
            Text("Playback Speed", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { speed ->
                val selected = abs(playbackSpeed - speed) < 0.05f
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) SakinahTeal.copy(alpha = 0.22f) else GlassSurface,
                    border = BorderStroke(1.dp, if (selected) SakinahTeal else GlassBorder),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSetSpeed(speed) }
                ) {
                    Text(
                        text = formatSpeedLabel(speed),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) SakinahTeal else TextPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )
                }
            }
        }

        if (backgroundVideos.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Landscape, contentDescription = null, tint = SakinahGold, modifier = Modifier.size(18.dp))
                Text("Muted Background Scene", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            }
            Spacer(Modifier.height(8.dp))
            backgroundVideos.forEach { bg ->
                val selected = bg.id == selectedBackgroundId
                val isRowBuffering = selected && isBackgroundBuffering && bg.videoUrl.isNotBlank()
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) SakinahTeal.copy(alpha = 0.18f) else GlassSurface,
                    border = BorderStroke(1.dp, if (selected) SakinahTeal else GlassBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectBackground(bg.id) }
                        .testTag("bg_video_option_${bg.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(bg.title, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        when {
                            isRowBuffering -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.testTag("bg_video_loading_indicator")
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(15.dp),
                                        strokeWidth = 2.dp,
                                        color = SakinahTeal
                                    )
                                    Text(
                                        text = "Loading…",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                            selected -> {
                                Icon(Icons.Rounded.Check, contentDescription = "Active", tint = SakinahTeal, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CastAndAudioOutputSheet() {
    val context = LocalContext.current
    val devices = remember(context) {
        try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).toList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
    ) {
        Text("Audio Output & Devices", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        Text(
            text = "Quran recitation and ambient audio route together to your active speaker or wireless device.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
        Spacer(Modifier.height(14.dp))

        devices.take(5).forEach { dev ->
            val label = dev.productName?.toString()?.takeIf { it.isNotBlank() } ?: when (dev.type) {
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth Audio"
                AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Wired Headphones"
                AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Phone Speaker"
                else -> "Audio Output"
            }
            val icon = when (dev.type) {
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> Icons.Rounded.BluetoothAudio
                AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> Icons.Rounded.Headphones
                else -> Icons.Rounded.Speaker
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = GlassSurface,
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(icon, contentDescription = label, tint = SakinahTeal)
                    Text(label, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                try {
                    context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (_: Exception) {
                    context.startActivity(Intent(Settings.ACTION_SOUND_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = SakinahTeal, contentColor = ObsidianVoid),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.Cast, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Switch Bluetooth / Cast Output")
        }
    }
}

@Composable
private fun SurahQueueSheetContent(
    playerState: PlayerUiState,
    onPlayIndex: (Int) -> Unit,
    onPlayEpisodeIndex: (Int) -> Unit = {}
) {
    val isEpisodeQueue = playerState.currentSource is PlaybackSource.SeriesEpisodeTrack && playerState.episodeQueue.isNotEmpty()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp)
    ) {
        if (isEpisodeQueue) {
            val series = playerState.episodeQueueSeries
            Text(
                text = "${series?.title ?: "Series"} Episodes (${playerState.episodeQueue.size})",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
            Spacer(Modifier.height(10.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(playerState.episodeQueue, key = { idx, ep -> "${ep.id}_$idx" }) { index, ep ->
                    val isCurrent = index == playerState.episodeQueueIndex
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isCurrent) SakinahTeal.copy(alpha = 0.16f) else GlassSurface,
                        border = BorderStroke(1.dp, if (isCurrent) SakinahTeal.copy(alpha = 0.55f) else GlassBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onPlayEpisodeIndex(index) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${ep.episodeNumber}",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isCurrent) SakinahTeal else SakinahGold,
                                modifier = Modifier.width(34.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ep.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isCurrent) SakinahTeal else TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = ep.durationLabel ?: (series?.narrator.orEmpty()),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isCurrent) {
                                Icon(Icons.Rounded.GraphicEq, contentDescription = "Now playing", tint = SakinahTeal)
                            }
                        }
                    }
                }
            }
        } else {
            Text("Recitation Queue (${playerState.queue.size})", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            Spacer(Modifier.height(10.dp))

            if (playerState.queue.isEmpty()) {
                Text(
                    text = "Single episode playback is active.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    modifier = Modifier.padding(vertical = 20.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(playerState.queue, key = { idx, t -> "${t.trackId}_$idx" }) { index, track ->
                        val isCurrent = index == playerState.queueIndex
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isCurrent) SakinahTeal.copy(alpha = 0.16f) else GlassSurface,
                            border = BorderStroke(1.dp, if (isCurrent) SakinahTeal.copy(alpha = 0.55f) else GlassBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onPlayIndex(index) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${track.surahInfo.number}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isCurrent) SakinahTeal else SakinahGold,
                                    modifier = Modifier.width(34.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.customTitle ?: track.surahInfo.englishName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (isCurrent) SakinahTeal else TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${track.surahInfo.arabicName} • ${track.reciterName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isCurrent) {
                                    Icon(Icons.Rounded.GraphicEq, contentDescription = "Now playing", tint = SakinahTeal)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StoryPlayerBackgroundLayer(
    mode: StoryPlayerBackgroundMode,
    episodeArtworkUrl: String?,
    seriesDefaultBackgroundUrl: String?,
    customBackgroundUrl: String
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {}
    ) {
        when (mode) {
            StoryPlayerBackgroundMode.VIDEO_SCENE -> {
                // Transparent so the root PersistentCinematicBackgroundHost shines through
            }
            StoryPlayerBackgroundMode.SMOKED_GLASS -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFF0A0D12), Color(0xFF141B26), Color(0xFF07090D))
                            )
                        )
                )
            }
            StoryPlayerBackgroundMode.SERIES_DEFAULT -> {
                val url = seriesDefaultBackgroundUrl?.takeIf { it.isNotBlank() }
                if (url != null) {
                    StoryMediaBackgroundRenderer(url = url)
                } else {
                    BlurredArtworkBackground(artworkUrl = episodeArtworkUrl)
                }
            }
            StoryPlayerBackgroundMode.CUSTOM_MEDIA -> {
                val url = customBackgroundUrl.takeIf { it.isNotBlank() }
                if (url != null) {
                    StoryMediaBackgroundRenderer(url = url)
                } else {
                    BlurredArtworkBackground(artworkUrl = episodeArtworkUrl)
                }
            }
            StoryPlayerBackgroundMode.ARTWORK_GLOW -> {
                BlurredArtworkBackground(artworkUrl = episodeArtworkUrl)
            }
        }
    }
}

@Composable
private fun BlurredArtworkBackground(artworkUrl: String?) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF090C11))
            .graphicsLayer {}
    ) {
        AnimatedContent(
            targetState = artworkUrl,
            transitionSpec = {
                fadeIn(animationSpec = tween(240)) togetherWith fadeOut(animationSpec = tween(180))
            },
            label = "story_blurred_bg_fade"
        ) { targetUrl ->
            if (!targetUrl.isNullOrBlank()) {
                AsyncImage(
                    model = targetUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .blur(32.dp)
                        .alpha(0.58f)
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.img_story_cover),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .blur(32.dp)
                        .alpha(0.50f)
                )
            }
        }
    }
}

@Composable
private fun StoryMediaBackgroundRenderer(url: String) {
    val isVideo = remember(url) {
        val lower = url.lowercase()
        lower.endsWith(".mp4") || lower.endsWith(".webm") || lower.endsWith(".mov") || lower.contains("video")
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF090C11))
            .graphicsLayer {}
    ) {
        if (isVideo) {
            key(url) {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            setOnPreparedListener { mp ->
                                try {
                                    mp.isLooping = true
                                    mp.setVolume(0f, 0f)
                                    start()
                                } catch (_: Throwable) {
                                }
                            }
                            setOnErrorListener { _, _, _ -> true }
                            try {
                                setVideoURI(Uri.parse(url))
                            } catch (_: Throwable) {
                            }
                        }
                    },
                    update = { vv ->
                        try {
                            if (!vv.isPlaying) vv.start()
                        } catch (_: Throwable) {
                        }
                    },
                    onRelease = { vv ->
                        try {
                            vv.pause()
                            vv.stopPlayback()
                            vv.setVideoURI(null)
                        } catch (_: Throwable) {
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            AnimatedContent(
                targetState = url,
                transitionSpec = {
                    fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(160))
                },
                label = "story_media_bg_fade"
            ) { targetUrl ->
                AsyncImage(
                    model = targetUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(0.82f)
                )
            }
        }
    }
}

@Composable
private fun StoryBackgroundSheetContent(
    currentMode: StoryPlayerBackgroundMode,
    customUrl: String,
    hasSeriesDefaultBg: Boolean,
    onSelectMode: (StoryPlayerBackgroundMode) -> Unit,
    onSetCustomUrl: (String) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var urlInput by remember(customUrl) { mutableStateOf(customUrl) }

    val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        try {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: Exception) {
        }
        val storedUri = try {
            val dir = File(context.filesDir, "story_custom_bg").apply { mkdirs() }
            val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
            val ext = if (mime.contains("video") || mime.contains("mp4")) "mp4" else "jpg"
            val dest = File(dir, "custom_bg_${System.currentTimeMillis()}.$ext")
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            }
            Uri.fromFile(dest).toString()
        } catch (_: Exception) {
            uri.toString()
        }
        urlInput = storedUri
        onSetCustomUrl(storedUri)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Change Player Background", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        Text(
            text = "Choose how the Story & Podcast player background looks during playback.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )

        StoryPlayerBackgroundMode.entries.forEach { mode ->
            val selected = mode == currentMode
            val subtitle = if (mode == StoryPlayerBackgroundMode.SERIES_DEFAULT && !hasSeriesDefaultBg) {
                "Falls back to episode artwork glow if series has no custom background"
            } else {
                mode.subtitle
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (selected) SakinahTeal.copy(alpha = 0.18f) else GlassSurface,
                border = BorderStroke(1.dp, if (selected) SakinahTeal else GlassBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        onSelectMode(mode)
                        if (mode != StoryPlayerBackgroundMode.CUSTOM_MEDIA) {
                            onClose()
                        }
                    }
                    .testTag("story_bg_mode_${mode.id}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(mode.label, style = MaterialTheme.typography.titleMedium, color = if (selected) SakinahTeal else TextPrimary)
                        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                    if (selected) {
                        Icon(Icons.Rounded.Check, contentDescription = "Active", tint = SakinahTeal, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        Text("Custom Image or Video", style = MaterialTheme.typography.labelLarge, color = SakinahGold)

        OutlinedButton(
            onClick = {
                mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
            },
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, SakinahGold.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("story_bg_pick_media_button")
        ) {
            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = SakinahGold, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Pick Image or Video from Device", color = SakinahGold)
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = urlInput,
                onValueChange = { urlInput = it },
                label = { Text("Image or MP4 URL", color = TextSecondary) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SakinahTeal,
                    unfocusedBorderColor = GlassBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    if (urlInput.isNotBlank()) {
                        onSetCustomUrl(urlInput.trim())
                        onClose()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = SakinahTeal, contentColor = ObsidianVoid),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Apply", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun DualVolumeControlsSection(
    mainAudioVolume: Float,
    mainAudioMuted: Boolean,
    ambientMasterVolume: Float,
    ambientMasterMuted: Boolean,
    onSetMainAudioVolume: (Float) -> Unit,
    onToggleMainAudioMute: () -> Unit,
    onSetAmbientMasterVolume: (Float) -> Unit,
    onToggleAmbientMasterMute: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSakinahPalette.current
    val mainDisplayVol = if (mainAudioMuted) 0f else mainAudioVolume
    val ambientDisplayVol = if (ambientMasterMuted) 0f else ambientMasterVolume

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, palette.glassBorder, RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Quran / Story Audio Volume (0%–100%)
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggleMainAudioMute,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("main_audio_mute_toggle")
                ) {
                    Icon(
                        imageVector = if (mainAudioMuted || mainAudioVolume <= 0.01f) {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        },
                        contentDescription = if (mainAudioMuted) "Unmute Quran / Story Audio" else "Mute Quran / Story Audio",
                        tint = if (mainAudioMuted) SakinahRose else SakinahTeal,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Quran / Story Audio",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${(mainDisplayVol * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (mainAudioMuted) SakinahRose else SakinahTeal,
                    modifier = Modifier.testTag("main_audio_volume_label")
                )
            }
            Slider(
                value = mainDisplayVol,
                onValueChange = onSetMainAudioVolume,
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = SakinahTeal,
                    activeTrackColor = SakinahTeal,
                    inactiveTrackColor = palette.textPrimary.copy(alpha = 0.16f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .testTag("main_audio_volume_slider")
            )
        }

        HorizontalDivider(color = palette.glassBorder)

        // 2. Background Ambient Sound Volume (0%–100%)
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggleAmbientMasterMute,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("ambient_master_mute_toggle")
                ) {
                    Icon(
                        imageVector = if (ambientMasterMuted || ambientMasterVolume <= 0.01f) {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        } else {
                            Icons.Rounded.WaterDrop
                        },
                        contentDescription = if (ambientMasterMuted) "Unmute Ambient Sound" else "Mute Ambient Sound",
                        tint = if (ambientMasterMuted) SakinahRose else SakinahGold,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Background Ambient Sound",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${(ambientDisplayVol * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (ambientMasterMuted) SakinahRose else SakinahGold,
                    modifier = Modifier.testTag("ambient_master_volume_label")
                )
            }
            Slider(
                value = ambientDisplayVol,
                onValueChange = onSetAmbientMasterVolume,
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = SakinahGold,
                    activeTrackColor = SakinahGold,
                    inactiveTrackColor = palette.textPrimary.copy(alpha = 0.16f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .testTag("ambient_master_volume_slider")
            )
        }
    }
}

private fun formatSpeedLabel(speed: Float): String {
    return when {
        abs(speed - 1.0f) < 0.05f -> "1×"
        abs(speed - 2.0f) < 0.05f -> "2×"
        abs(speed - 1.5f) < 0.05f -> "1.5×"
        else -> "${speed}×"
    }
}

/**
 * Preserved shared AmbientMixerPanel used by HomeScreen.
 */
@Composable
fun AmbientMixerPanel(
    channels: List<AmbientChannelState>,
    onToggle: (AmbientChannel) -> Unit,
    onVolumeChange: (AmbientChannel, Float) -> Unit,
    mainAudioVolume: Float = 1.0f,
    mainAudioMuted: Boolean = false,
    ambientMasterVolume: Float = 1.0f,
    ambientMasterMuted: Boolean = false,
    onSetMainAudioVolume: (Float) -> Unit = {},
    onToggleMainAudioMute: () -> Unit = {},
    onSetAmbientMasterVolume: (Float) -> Unit = {},
    onToggleAmbientMasterMute: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalSakinahPalette.current
    val strings = LocalSakinahStrings.current

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = palette.glassSurface
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = strings.ambientMixer,
                tint = palette.accent,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(
                    text = strings.ambientMixer,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary
                )
                Text(
                    text = strings.ambientSyncNote,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        DualVolumeControlsSection(
            mainAudioVolume = mainAudioVolume,
            mainAudioMuted = mainAudioMuted,
            ambientMasterVolume = ambientMasterVolume,
            ambientMasterMuted = ambientMasterMuted,
            onSetMainAudioVolume = onSetMainAudioVolume,
            onToggleMainAudioMute = onToggleMainAudioMute,
            onSetAmbientMasterVolume = onSetAmbientMasterVolume,
            onToggleAmbientMasterMute = onToggleAmbientMasterMute
        )

        Spacer(Modifier.height(14.dp))

        channels.forEach { state ->
            val icon = when (state.channel) {
                AmbientChannel.RAIN -> Icons.Rounded.WaterDrop
                AmbientChannel.OCEAN -> Icons.Rounded.Waves
                AmbientChannel.WIND -> Icons.Rounded.Air
                AmbientChannel.STREAM -> Icons.Rounded.Water
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.textPrimary.copy(alpha = if (state.enabled) 0.08f else 0.03f))
                    .border(
                        1.dp,
                        if (state.enabled) palette.accent.copy(alpha = 0.45f) else palette.glassBorder,
                        RoundedCornerShape(14.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = state.channel.label,
                        tint = if (state.enabled) palette.accent else palette.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.channel.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Text(
                            text = state.channel.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                    Switch(
                        checked = state.enabled,
                        onCheckedChange = { onToggle(state.channel) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.onAccent,
                            checkedTrackColor = palette.accent
                        ),
                        modifier = Modifier.testTag("ambient_toggle_${state.channel.name.lowercase()}")
                    )
                }

                if (state.enabled) {
                    Slider(
                        value = state.volume,
                        onValueChange = { onVolumeChange(state.channel, it) },
                        colors = SliderDefaults.colors(
                            thumbColor = palette.accentSecondary,
                            activeTrackColor = palette.accentSecondary,
                            inactiveTrackColor = palette.textPrimary.copy(alpha = 0.16f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .testTag("ambient_volume_${state.channel.name.lowercase()}")
                    )
                }
            }
        }
    }
}

/**
 * Persistent double-buffered background host mounted at app root using strictly stable primitive parameters
 * so audio progress ticks never recompose the video layer.
 *
 * Uses TWO persistent GPU TextureView layers (Slot 0 & Slot 1):
 * - The active video stays visible and playing underneath while the newly selected video loads invisibly
 *   (opacity 0) in the standby slot off the main thread.
 * - Only after the new video finishes preparing and renders its first frame does it smoothly crossfade
 *   to opacity 1 over 300ms on GPU while the outgoing video is cleanly paused & released afterward.
 */
/**
 * Borderless single-line centered Portrait Arabic verse display:
 * - Zero verse numbers (no 1:1, 1:2, etc.), zero bordered box or frame.
 * - Shows ONLY the currently active Arabic verse (or Bismillah during the first ~5.5s lead-in)
 *   centered vertically with a soft white glow and smooth 250ms cross-fade.
 * - Isolated composable observing [playbackPositionMsFlow] so audio ticks never recompose
 *   the background video or Portrait player controls.
 */
@Composable
private fun PortraitCenteredActiveVerseDisplay(
    source: PlaybackSource,
    playbackPositionMsFlow: kotlinx.coroutines.flow.StateFlow<Long>,
    durationMs: Long,
    repository: QuranTafsirRepository,
    modifier: Modifier = Modifier
) {
    val quranSource = source as? PlaybackSource.QuranTrack
    if (quranSource == null) {
        Box(
            modifier = modifier
                .padding(horizontal = 24.dp)
                .testTag("portrait_lyrics_non_quran"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Synchronized Arabic verses appear during Quran recitation",
                style = MaterialTheme.typography.bodyMedium.copy(shadow = SmokedGlassTextShadow),
                color = Color.White.copy(alpha = 0.78f),
                textAlign = TextAlign.Center
            )
        }
        return
    }

    val surahNumber = quranSource.track.surahInfo.number
    val reciterName = quranSource.track.reciterName

    var payload by remember(surahNumber) {
        mutableStateOf(repository.getCachedIfAvailable(surahNumber))
    }
    var isLoading by remember(surahNumber) {
        mutableStateOf(payload == null)
    }
    var exactTimestamps by remember(surahNumber, reciterName) {
        mutableStateOf(
            repository.getCachedExactTimestamps(reciterName, surahNumber).orEmpty()
        )
    }

    androidx.compose.runtime.LaunchedEffect(surahNumber) {
        val cached = repository.getCachedIfAvailable(surahNumber)
        if (cached != null) {
            payload = cached
            isLoading = false
        } else {
            isLoading = true
            val res = repository.getSurahReaderData(surahNumber)
            payload = res.getOrNull()
            isLoading = false
        }
    }

    androidx.compose.runtime.LaunchedEffect(surahNumber, reciterName) {
        exactTimestamps = repository.getExactTimestampsForReciter(reciterName, surahNumber)
    }

    val currentPayload = payload
    val timings = remember(currentPayload) {
        if (currentPayload != null) {
            buildProportionalVerseTimings(currentPayload.surahNumber, currentPayload.ayahs)
        } else {
            emptyList()
        }
    }
    val totalArabicChars = remember(currentPayload) {
        if (currentPayload != null) countTotalArabicChars(currentPayload.ayahs) else 0
    }

    val positionMs by playbackPositionMsFlow.collectAsStateWithLifecycle()

    val activeArabicVerse = remember(positionMs, durationMs, currentPayload, exactTimestamps, timings, totalArabicChars) {
        val loaded = currentPayload ?: return@remember ""
        if (loaded.ayahs.isEmpty()) return@remember ""
        when (
            val sync = resolveUnifiedVerseSync(
                positionMs = positionMs,
                durationMs = durationMs,
                payload = loaded,
                exactTimestamps = exactTimestamps,
                proportionalTimings = timings,
                totalArabicChars = totalArabicChars
            )
        ) {
            is ActiveVerseSyncResult.Synced -> {
                if (sync.isBismillahActive) {
                    BISMILLAH_ARABIC_TEXT
                } else {
                    loaded.ayahs.getOrNull(sync.activeIndex)?.arabicText?.trim().orEmpty()
                }
            }
            ActiveVerseSyncResult.PartialClipFreeRead -> {
                loaded.ayahs.firstOrNull()?.arabicText?.trim().orEmpty()
            }
        }
    }

    Box(
        modifier = modifier
            .padding(horizontal = 8.dp, vertical = 12.dp)
            .testTag("portrait_centered_active_verse"),
        contentAlignment = Alignment.Center
    ) {
        when {
            isLoading && activeArabicVerse.isEmpty() -> {
                CircularProgressIndicator(
                    modifier = Modifier.size(26.dp),
                    strokeWidth = 2.2.dp,
                    color = Color.White.copy(alpha = 0.78f)
                )
            }
            activeArabicVerse.isNotEmpty() -> {
                AnimatedContent(
                    targetState = activeArabicVerse,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(durationMillis = 250)) togetherWith
                            fadeOut(animationSpec = tween(durationMillis = 250))
                    },
                    contentAlignment = Alignment.Center,
                    label = "portrait_single_verse_crossfade"
                ) { verseText ->
                    val len = verseText.length
                    val fontSizeSp = when {
                        len <= 85 -> 30.sp
                        len <= 185 -> 25.sp
                        else -> 21.sp
                    }
                    val lineHeightSp = when {
                        len <= 85 -> 52.sp
                        len <= 185 -> 44.sp
                        else -> 36.sp
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        contentAlignment = Alignment.Center
                    ) {
                        androidx.compose.runtime.CompositionLocalProvider(
                            LocalLayoutDirection provides LayoutDirection.Rtl
                        ) {
                            Text(
                                text = verseText,
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = AmiriFontFamily,
                                    fontSize = fontSizeSp,
                                    lineHeight = lineHeightSp,
                                    fontWeight = FontWeight.Normal,
                                    shadow = PortraitLyricsGlowShadow
                                ),
                                color = Color.White,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                                    .testTag("portrait_active_arabic_line")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PersistentCinematicBackgroundHost(
    videoId: String,
    videoUrl: String,
    presetKey: String,
    preloader: BackgroundVideoPreloader,
    isVisible: Boolean = true,
    isBlurred: Boolean = false,
    blurDp: Dp = 10.dp,
    smokedOverlayAlphaTarget: Float = 0.35f,
    modifier: Modifier = Modifier
) {
    val cleanUrl = videoUrl.trim()
    val density = LocalDensity.current
    val hostAlpha by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = SakinahFluidEasing),
        label = "bg_host_alpha"
    )
    // Uniform translucent smoked-glass overlay (bg-black/40 in Portrait Lyrics, bg-black/35 in Landscape Tafsir)
    val smokedOverlayAlpha by animateFloatAsState(
        targetValue = if (isVisible && isBlurred) smokedOverlayAlphaTarget else 0f,
        animationSpec = tween(durationMillis = 220, easing = SakinahFluidEasing),
        label = "bg_smoked_overlay_alpha"
    )
    // Single cached GPU BlurEffect; never re-allocated per frame or applied directly to the video TextureView
    val blurRadiusPx = remember(density, blurDp) { with(density) { blurDp.toPx() } }
    val cachedBackdropBlur = remember(blurRadiusPx) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            BlurEffect(blurRadiusPx, blurRadiusPx, TileMode.Clamp)
        } else {
            null
        }
    }

    androidx.compose.runtime.LaunchedEffect(videoId, cleanUrl, isVisible) {
        if (cleanUrl.isNotEmpty()) {
            preloader.preloadVideo(cleanUrl)
            if (isVisible) {
                preloader.playSynchronously()
            } else {
                preloader.pause()
            }
        } else {
            preloader.preloadVideo("")
            preloader.pause()
        }
    }

    val bufferState by preloader.doubleBufferState.collectAsStateWithLifecycle()
    val hasAnySlotActivity = cleanUrl.isNotEmpty() || bufferState.slot0Url.isNotEmpty() || bufferState.slot1Url.isNotEmpty()
    if (!isVisible && hostAlpha <= 0.01f && !hasAnySlotActivity) return

    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    val slot0TargetAlpha = if (isVisible && bufferState.activeSlot == 0 && bufferState.slot0Ready) 1f else 0f
    val slot1TargetAlpha = if (isVisible && bufferState.activeSlot == 1 && bufferState.slot1Ready) 1f else 0f

    val slot0Alpha by animateFloatAsState(
        targetValue = slot0TargetAlpha,
        animationSpec = tween(durationMillis = 200, easing = SakinahFluidEasing),
        label = "bg_slot0_fade"
    )
    val slot1Alpha by animateFloatAsState(
        targetValue = slot1TargetAlpha,
        animationSpec = tween(durationMillis = 200, easing = SakinahFluidEasing),
        label = "bg_slot1_fade"
    )

    val anyVideoFullyOpaque = (slot0Alpha >= 0.99f) || (slot1Alpha >= 0.99f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = hostAlpha }
            .background(ObsidianVoid)
            .onSizeChanged { newSize -> containerSize = newSize }
    ) {
        // Parent GPU backdrop wrapper applies the single cached blur cleanly when Tafsir is active
        // while keeping the underlying TextureView video nodes filter-free and hardware-composited.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    renderEffect = if (isVisible && isBlurred) cachedBackdropBlur else null
                }
        ) {
            // 1. Lightweight animated poster scene underneath while no video layer is opaque yet
            if (isVisible && !anyVideoFullyOpaque) {
                AmbientPosterScene(presetKey = presetKey)
            }

            // 2. Hardware-composited GPU Video Layer — Slot 0
            DoubleBufferVideoSlotView(
                slotIndex = 0,
                preloader = preloader,
                videoSize = bufferState.slot0VideoSize,
                containerSize = containerSize,
                alpha = slot0Alpha,
                zOrder = if (bufferState.activeSlot == 0) 2f else 1f
            )

            // 3. Hardware-composited GPU Video Layer — Slot 1
            DoubleBufferVideoSlotView(
                slotIndex = 1,
                preloader = preloader,
                videoSize = bufferState.slot1VideoSize,
                containerSize = containerSize,
                alpha = slot1Alpha,
                zOrder = if (bufferState.activeSlot == 1) 2f else 1f
            )
        }

        // 4. Uniform full-screen translucent smoked-glass overlay (bg-black/35) when Landscape Tafsir is active
        if (smokedOverlayAlpha > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(3f)
                    .background(Color.Black.copy(alpha = smokedOverlayAlpha))
                    .testTag("landscape_full_smoked_glass_overlay")
            )
        }

        // 5. Subtle lightweight corner loading indicator while a newly selected video buffers
        if (isVisible && bufferState.isBuffering && cleanUrl.isNotEmpty()) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 12.dp, end = 16.dp)
                    .zIndex(4f)
                    .testTag("bg_video_corner_spinner")
            ) {
                Box(
                    modifier = Modifier.padding(7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 1.8.dp,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }
}

@Composable
private fun DoubleBufferVideoSlotView(
    slotIndex: Int,
    preloader: BackgroundVideoPreloader,
    videoSize: Pair<Int, Int>,
    containerSize: IntSize,
    alpha: Float,
    zOrder: Float
) {
    val latestVideoSize by androidx.compose.runtime.rememberUpdatedState(videoSize)
    var textureViewRef by remember { mutableStateOf<TextureView?>(null) }

    androidx.compose.runtime.LaunchedEffect(containerSize, videoSize) {
        val tv = textureViewRef ?: return@LaunchedEffect
        if (containerSize.width > 0 && containerSize.height > 0 && videoSize.first > 0 && videoSize.second > 0) {
            applyCenterCropMatrix(
                textureView = tv,
                viewWidth = containerSize.width,
                viewHeight = containerSize.height,
                videoWidth = videoSize.first,
                videoHeight = videoSize.second
            )
        }
    }

    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                isOpaque = false
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                        preloader.attachSlotSurfaceTexture(slotIndex, surface)
                        applyCenterCropMatrix(
                            textureView = this@apply,
                            viewWidth = width,
                            viewHeight = height,
                            videoWidth = latestVideoSize.first,
                            videoHeight = latestVideoSize.second
                        )
                    }

                    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
                        applyCenterCropMatrix(
                            textureView = this@apply,
                            viewWidth = width,
                            viewHeight = height,
                            videoWidth = latestVideoSize.first,
                            videoHeight = latestVideoSize.second
                        )
                    }

                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                        preloader.detachSlotSurfaceTexture(slotIndex, surface)
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                }
            }.also { textureViewRef = it }
        },
        update = { view ->
            textureViewRef = view
            if (containerSize.width > 0 && containerSize.height > 0 && videoSize.first > 0 && videoSize.second > 0) {
                applyCenterCropMatrix(
                    textureView = view,
                    viewWidth = containerSize.width,
                    viewHeight = containerSize.height,
                    videoWidth = videoSize.first,
                    videoHeight = videoSize.second
                )
            }
        },
        onRelease = { view ->
            if (textureViewRef === view) {
                textureViewRef = null
            }
            view.surfaceTexture?.let { preloader.detachSlotSurfaceTexture(slotIndex, it) }
        },
        modifier = Modifier
            .fillMaxSize()
            .zIndex(zOrder)
            .graphicsLayer {
                this.alpha = alpha
            }
    )
}

@Composable
private fun AmbientPosterScene(presetKey: String) {
    val transition = rememberInfiniteTransition(label = "bg_loop")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    when (presetKey) {
        "OCEAN_MIST" -> {
            Image(
                painter = painterResource(id = R.drawable.img_bg_ocean_mist),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.88f)
            )
        }
        "AURORA_FLOW" -> {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val shiftX = sin(phase) * size.width * 0.14f
                val shiftY = sin(phase * 0.7f) * size.height * 0.08f
                drawRect(ObsidianVoid)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(SakinahTeal.copy(alpha = 0.34f), Color.Transparent),
                        center = Offset(size.width * 0.5f + shiftX, size.height * 0.32f + shiftY),
                        radius = size.width * 0.85f
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(SakinahIndigo.copy(alpha = 0.32f), Color.Transparent),
                        center = Offset(size.width * 0.45f - shiftX, size.height * 0.68f - shiftY),
                        radius = size.width * 0.9f
                    )
                )
            }
        }
        else -> {
            Image(
                painter = painterResource(id = R.drawable.img_hero_sanctuary),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.84f)
            )
        }
    }
}
