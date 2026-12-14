package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AmbientChannelState
import com.example.data.PlaybackSource
import com.example.data.PlayerUiState
import com.example.data.Reciter
import com.example.data.SleepTimerOption
import com.example.data.SleepTimerUiState
import com.example.ui.theme.LocalSakinahPalette
import com.example.ui.theme.LocalSakinahStrings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

@Composable
fun MiniPlayerBar(
    playerState: PlayerUiState,
    playbackPositionMsFlow: StateFlow<Long> = MutableStateFlow(playerState.positionMs),
    reciters: List<Reciter> = emptyList(),
    ambientChannels: List<AmbientChannelState>,
    hasCustomAmbientActive: Boolean = false,
    sleepTimerState: SleepTimerUiState = SleepTimerUiState(),
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSakinahPalette.current
    val strings = LocalSakinahStrings.current
    val source = playerState.currentSource ?: return
    val activeAmbientCount = ambientChannels.count { it.enabled } + if (hasCustomAmbientActive) 1 else 0

    val title = when (source) {
        is PlaybackSource.QuranTrack -> {
            source.track.customTitle ?: "${source.track.surahInfo.number}. ${source.track.surahInfo.englishName}"
        }
        is PlaybackSource.AudioStory -> source.episode.title
        is PlaybackSource.SeriesEpisodeTrack -> source.episode.title
    }

    val activeReciterPhotoUrl: String? = when (source) {
        is PlaybackSource.QuranTrack -> reciters
            .firstOrNull { it.id == source.track.reciterId }
            ?.photoUrl
            ?.takeIf { it.isNotBlank() }
        else -> null
    }
    val activeReciterInitials: String = when (source) {
        is PlaybackSource.QuranTrack -> source.track.reciterName
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifEmpty { "Q" }
        else -> "Q"
    }

    val episodeArtworkUrl: String? = when (source) {
        is PlaybackSource.SeriesEpisodeTrack -> source.episode.effectiveArtworkUrl(source.series)
        is PlaybackSource.AudioStory -> source.episode.coverUrl?.takeIf { it.isNotBlank() }
        is PlaybackSource.QuranTrack -> null
    }
    val isStoryOrEpisode = source is PlaybackSource.SeriesEpisodeTrack || source is PlaybackSource.AudioStory

    val canSkipNext = when (source) {
        is PlaybackSource.QuranTrack -> true
        is PlaybackSource.SeriesEpisodeTrack -> playerState.episodeQueueIndex + 1 < playerState.episodeQueue.size
        is PlaybackSource.AudioStory -> false
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onExpand)
            .testTag("mini_player_bar"),
        shape = RoundedCornerShape(22.dp),
        color = if (palette.isSmokedGlass) palette.navBarSurface else palette.glassSurfaceElevated.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, if (palette.isSmokedGlass) palette.glassBorder else palette.glassBorderAccent),
        tonalElevation = if (palette.isSmokedGlass) 0.dp else 8.dp
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    palette.accent.copy(alpha = 0.25f),
                                    palette.accentSecondary.copy(alpha = 0.2f)
                                )
                            )
                        )
                        .testTag("mini_player_artwork"),
                    contentAlignment = Alignment.Center
                ) {
                    if (isStoryOrEpisode) {
                        if (!episodeArtworkUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = episodeArtworkUrl,
                                contentDescription = title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.img_story_cover),
                                contentDescription = title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    } else {
                        Text(
                            text = activeReciterInitials,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        if (!activeReciterPhotoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = activeReciterPhotoUrl,
                                contentDescription = (source as? PlaybackSource.QuranTrack)?.track?.reciterName ?: title,
                                contentScale = ContentScale.Crop,
                                alignment = Alignment.TopCenter,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        when (source) {
                            is PlaybackSource.QuranTrack -> {
                                Text(
                                    text = source.track.reciterName,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .testTag("mini_player_reciter_name")
                                )
                            }
                            is PlaybackSource.AudioStory -> {
                                Text(
                                    text = "${source.episode.speaker} • ${source.episode.category}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                            }
                            is PlaybackSource.SeriesEpisodeTrack -> {
                                Text(
                                    text = "${source.series.title} • ${source.series.narrator.ifBlank { source.series.seriesType }}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                            }
                        }
                        if (activeAmbientCount > 0) {
                            Surface(
                                shape = CircleShape,
                                color = palette.accent.copy(alpha = 0.16f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WaterDrop,
                                        contentDescription = "Ambient active",
                                        tint = palette.accent,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Spacer(Modifier.width(2.dp))
                                    Text(
                                        text = "$activeAmbientCount",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.accent
                                    )
                                }
                            }
                        }
                        if (sleepTimerState.isActive) {
                            Surface(
                                shape = CircleShape,
                                color = palette.accentSecondary.copy(alpha = 0.16f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Bedtime,
                                        contentDescription = "Sleep timer active",
                                        tint = palette.accentSecondary,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Spacer(Modifier.width(2.dp))
                                    Text(
                                        text = if (sleepTimerState.selectedOption == SleepTimerOption.END_OF_SURAH) "End"
                                        else formatZeroPaddedMs(sleepTimerState.remainingMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.accentSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                if (playerState.isBuffering) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .padding(horizontal = 10.dp)
                            .size(22.dp),
                        strokeWidth = 2.dp,
                        color = palette.accent
                    )
                } else {
                    IconButton(
                        onClick = onTogglePlayPause,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("mini_player_play_pause")
                    ) {
                        Icon(
                            imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playerState.isPlaying) strings.pauseLabel else strings.playNow,
                            tint = palette.textPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                if (canSkipNext) {
                    IconButton(
                        onClick = onSkipNext,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("mini_player_next")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = if (source is PlaybackSource.SeriesEpisodeTrack) "Next Episode" else "Next Surah",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            MiniPlayerProgressBar(
                playbackPositionMsFlow = playbackPositionMsFlow,
                durationMs = playerState.durationMs
            )
        }
    }
}

@Composable
private fun MiniPlayerProgressBar(
    playbackPositionMsFlow: StateFlow<Long>,
    durationMs: Long
) {
    val palette = LocalSakinahPalette.current
    val positionMs by playbackPositionMsFlow.collectAsStateWithLifecycle()
    val progress = if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    LinearProgressIndicator(
        progress = { progress },
        modifier = Modifier
            .fillMaxWidth()
            .height(2.5.dp),
        color = palette.accent,
        trackColor = palette.bgTop.copy(alpha = 0.5f)
    )
}
