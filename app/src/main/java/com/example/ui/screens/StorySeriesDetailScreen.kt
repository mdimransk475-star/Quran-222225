package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import com.example.ui.components.pressableScale
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.DownloadedEpisodeRecord
import com.example.data.PlaybackSource
import com.example.data.PlayerUiState
import com.example.data.SeriesEpisode
import com.example.data.StorySeries
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.MidnightSlate
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SakinahGold
import com.example.ui.theme.SakinahRose
import com.example.ui.theme.SakinahTeal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun StorySeriesDetailScreen(
    series: StorySeries,
    episodes: List<SeriesEpisode>,
    playerState: PlayerUiState,
    downloadedEpisodes: List<DownloadedEpisodeRecord>,
    episodeDownloadProgress: Map<String, Int>,
    episodeProgressMs: Map<String, Long>,
    onBack: () -> Unit,
    onPlayPrimary: () -> Unit,
    onPlayEpisode: (SeriesEpisode) -> Unit,
    onOpenNowPlaying: () -> Unit,
    onDownloadSeries: () -> Unit,
    onDownloadEpisode: (SeriesEpisode) -> Unit,
    onDeleteOfflineEpisode: (String) -> Unit,
    bottomContentPadding: Dp
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var descriptionExpanded by remember(series.id) { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }

    val currentEpisodeSource = playerState.currentSource as? PlaybackSource.SeriesEpisodeTrack
    val isThisSeriesActive = currentEpisodeSource?.series?.id == series.id
    val isThisSeriesPlaying = isThisSeriesActive && playerState.isPlaying

    val downloadedIds = remember(downloadedEpisodes) {
        downloadedEpisodes.map { it.episodeId }.toSet()
    }
    val allEpisodesDownloaded = remember(episodes, downloadedIds) {
        episodes.isNotEmpty() && episodes.all { it.id in downloadedIds }
    }
    val isPodcast = series.seriesType.equals("Podcast", ignoreCase = true)

    fun shareText(title: String, body: String) {
        try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, body)
            }
            context.startActivity(Intent.createChooser(intent, "Share $title"))
        } catch (_: Exception) {
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0D12))
    ) {
        // Subtle blurred ambient glow from series artwork at the top
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
        ) {
            if (!series.coverUrl.isNullOrBlank()) {
                AsyncImage(
                    model = series.coverUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .blur(32.dp)
                        .alpha(0.32f)
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.img_story_cover),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .blur(32.dp)
                        .alpha(0.28f)
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color(0xFF0A0D12).copy(alpha = 0.35f),
                            0.65f to Color(0xFF0A0D12).copy(alpha = 0.86f),
                            1.0f to Color(0xFF0A0D12)
                        )
                    )
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 8.dp,
                bottom = bottomContentPadding + 20.dp
            )
        ) {
            // 1. Top Header: Circular dark-glass Back (←) on left & circular Share (↱) on right
            item(key = "detail_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DarkGlassCircleButton(
                        onClick = onBack,
                        testTag = "series_detail_back_button"
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    DarkGlassCircleButton(
                        onClick = {
                            shareText(
                                title = series.title,
                                body = "Listen to ${series.title} by ${series.narrator.ifBlank { "Sakinah" }} (${episodes.size} episodes) on Sakinah."
                            )
                        },
                        testTag = "series_detail_share_button"
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share Series",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // 2. Hero Cover Art + Centered Title + Centered Subtitle with Crescent/Icon
            item(key = "detail_hero") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Color(0xFF151B24),
                        shadowElevation = 18.dp,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier
                            .size(210.dp)
                            .aspectRatio(1f)
                    ) {
                        if (!series.coverUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = series.coverUrl,
                                contentDescription = series.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.img_story_cover),
                                contentDescription = series.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    Text(
                        text = series.title,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp
                        ),
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )

                    Spacer(Modifier.height(6.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (isPodcast) Icons.Rounded.Podcasts else Icons.Rounded.NightsStay,
                            contentDescription = series.seriesType,
                            tint = Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = buildString {
                                append(series.narrator.ifBlank { "Sakinah" })
                                append(" · ")
                                append("${episodes.size} ${if (episodes.size == 1) "Episode" else "Episodes"}")
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.70f),
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(Modifier.height(22.dp))

                    // 3. 3-Button Action Row: Info (i) | White Pill Play/Pause | Download (↓)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DarkGlassCircleButton(
                            onClick = { showInfoDialog = true },
                            size = 48.dp,
                            testTag = "series_detail_info_button"
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = "Series Info",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Surface(
                            shape = CircleShape,
                            color = Color.White,
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .height(50.dp)
                                .widthIn(min = 148.dp)
                                .clip(CircleShape)
                                .pressableScale(onClick = onPlayPrimary)
                                .testTag("series_detail_play_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 26.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (isThisSeriesPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isThisSeriesPlaying) "Pause" else "Play",
                                    tint = Color(0xFF0A0D12),
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isThisSeriesPlaying) "Pause" else "Play",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFF0A0D12)
                                )
                            }
                        }

                        DarkGlassCircleButton(
                            onClick = onDownloadSeries,
                            size = 48.dp,
                            borderColor = if (allEpisodesDownloaded) SakinahTeal.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.16f),
                            testTag = "series_detail_download_button"
                        ) {
                            Icon(
                                imageVector = if (allEpisodesDownloaded) Icons.Rounded.CheckCircle else Icons.Rounded.ArrowDownward,
                                contentDescription = "Download All Episodes",
                                tint = if (allEpisodesDownloaded) SakinahTeal else Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // 4. Expandable Description (2-line summary with interactive "... More" toggle)
            if (series.description.isNotBlank()) {
                item(key = "detail_description") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 22.dp, bottom = 14.dp)
                            .animateContentSize()
                    ) {
                        Text(
                            text = series.description,
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = if (descriptionExpanded) Int.MAX_VALUE else 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (series.description.length > 90) {
                            Text(
                                text = if (descriptionExpanded) "Show less" else "... More",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { descriptionExpanded = !descriptionExpanded }
                                    .padding(vertical = 2.dp)
                                    .testTag("series_description_more_toggle")
                            )
                        }
                    }
                }
            } else {
                item(key = "detail_spacer") {
                    Spacer(Modifier.height(20.dp))
                }
            }

            item(key = "episodes_section_header") {
                Column {
                    HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Episodes",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Text(
                            text = "${episodes.size} ${if (episodes.size == 1) "Episode" else "Episodes"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.55f)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }

            if (episodes.isEmpty()) {
                item(key = "no_episodes_empty") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White.copy(alpha = 0.05f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Episodes for ${series.title} will appear here once published.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.68f),
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }

            // 5. Numbered Episodes List
            items(episodes, key = { it.id }) { episode ->
                val isCurrentEpisode = currentEpisodeSource?.episode?.id == episode.id
                val isEpPlaying = isCurrentEpisode && playerState.isPlaying
                val isDownloaded = episode.id in downloadedIds
                val progressPct = episodeDownloadProgress[episode.id]
                val savedPosMs = episodeProgressMs[episode.id] ?: 0L
                val hasContinue = isCurrentEpisode || savedPosMs > 2000L

                val subtext = buildString {
                    when {
                        isEpPlaying -> append("Playing now")
                        hasContinue -> append("Continue listening")
                        else -> append(series.narrator.ifBlank { series.seriesType })
                    }
                    if (!episode.durationLabel.isNullOrBlank()) {
                        append(" · ${episode.durationLabel}")
                    }
                }

                EpisodeListRow(
                    series = series,
                    episode = episode,
                    subtext = subtext,
                    isCurrent = isCurrentEpisode,
                    isPlaying = isEpPlaying,
                    isDownloaded = isDownloaded,
                    downloadProgressPct = progressPct,
                    onClick = { onPlayEpisode(episode) },
                    onDownloadClick = {
                        if (!isDownloaded && progressPct == null) {
                            onDownloadEpisode(episode)
                        }
                    },
                    onOpenFullPlayer = {
                        if (!isCurrentEpisode) onPlayEpisode(episode)
                        onOpenNowPlaying()
                    },
                    onDeleteOffline = { onDeleteOfflineEpisode(episode.id) },
                    onShareEpisode = {
                        shareText(
                            title = "${series.title} — ${episode.title}",
                            body = "Listen to ${episode.title} from ${series.title} on Sakinah."
                        )
                    }
                )
            }
        }
    }

    if (showInfoDialog) {
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            containerColor = MidnightSlate,
            titleContentColor = Color.White,
            textContentColor = TextSecondary,
            title = {
                Text(series.title, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${series.seriesType} • ${series.narrator.ifBlank { "Sakinah" }}",
                        style = MaterialTheme.typography.labelLarge,
                        color = SakinahTeal
                    )
                    Text(
                        text = "${episodes.size} ${if (episodes.size == 1) "Episode" else "Episodes"} • ${episodes.count { it.id in downloadedIds }} saved offline",
                        style = MaterialTheme.typography.bodySmall,
                        color = SakinahGold
                    )
                    if (series.description.isNotBlank()) {
                        Text(
                            text = series.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showInfoDialog = false }) {
                    Text("Close", color = SakinahTeal)
                }
            }
        )
    }
}

@Composable
private fun EpisodeListRow(
    series: StorySeries,
    episode: SeriesEpisode,
    subtext: String,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isDownloaded: Boolean,
    downloadProgressPct: Int?,
    onClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onOpenFullPlayer: () -> Unit,
    onDeleteOffline: () -> Unit,
    onShareEpisode: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val artworkUrl = episode.effectiveArtworkUrl(series)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (isCurrent) Color.White.copy(alpha = 0.08f) else Color.Transparent)
            .pressableScale(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 6.dp)
            .testTag("series_episode_row_${episode.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left rounded-square number/thumbnail tile with small circular play badge at bottom-right
        Box(
            modifier = Modifier.size(58.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF1F2733), Color(0xFF12171F))
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = if (isCurrent) SakinahTeal.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(14.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (!artworkUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = artworkUrl,
                        contentDescription = episode.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.42f))
                    )
                }
                Text(
                    text = episode.episodeNumber.toString(),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }

            // Small circular play/pause badge at bottom-right corner
            Surface(
                shape = CircleShape,
                color = if (isCurrent) SakinahTeal else Color.White,
                shadowElevation = 2.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(3.dp)
                    .size(20.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Playing" else "Play",
                        tint = ObsidianVoid,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }

        Spacer(Modifier.width(14.dp))

        // Bold episode title + muted progress/duration subtext
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = episode.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = if (isCurrent) SakinahTeal else Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = subtext,
                style = MaterialTheme.typography.bodySmall,
                color = if (isCurrent) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.56f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Right-side offline download icon
        IconButton(
            onClick = onDownloadClick,
            modifier = Modifier
                .size(44.dp)
                .testTag("episode_download_${episode.id}")
        ) {
            when {
                downloadProgressPct != null -> {
                    CircularProgressIndicator(
                        progress = { (downloadProgressPct / 100f).coerceIn(0.08f, 1f) },
                        strokeWidth = 2.dp,
                        color = SakinahTeal,
                        modifier = Modifier.size(20.dp)
                    )
                }
                isDownloaded -> {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Saved Offline",
                        tint = SakinahTeal,
                        modifier = Modifier.size(21.dp)
                    )
                }
                else -> {
                    Icon(
                        imageVector = Icons.Rounded.DownloadForOffline,
                        contentDescription = "Download Episode Offline",
                        tint = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }

        // Three-dot (⋯) options menu
        Box {
            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier
                    .size(44.dp)
                    .testTag("episode_more_${episode.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreHoriz,
                    contentDescription = "Episode Options",
                    tint = Color.White.copy(alpha = 0.72f),
                    modifier = Modifier.size(22.dp)
                )
            }

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = MidnightSlate
            ) {
                DropdownMenuItem(
                    text = { Text(if (isPlaying) "Pause Episode" else "Play Episode", color = TextPrimary) },
                    leadingIcon = {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = SakinahTeal
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onClick()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Open Full Player", color = TextPrimary) },
                    leadingIcon = {
                        Icon(Icons.Rounded.OpenInFull, contentDescription = null, tint = SakinahGold)
                    },
                    onClick = {
                        menuExpanded = false
                        onOpenFullPlayer()
                    }
                )
                if (isDownloaded) {
                    DropdownMenuItem(
                        text = { Text("Remove Offline Copy", color = SakinahRose) },
                        leadingIcon = {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = SakinahRose)
                        },
                        onClick = {
                            menuExpanded = false
                            onDeleteOffline()
                        }
                    )
                } else {
                    DropdownMenuItem(
                        text = { Text("Download Offline", color = TextPrimary) },
                        leadingIcon = {
                            Icon(Icons.Rounded.DownloadForOffline, contentDescription = null, tint = SakinahTeal)
                        },
                        onClick = {
                            menuExpanded = false
                            onDownloadClick()
                        }
                    )
                }
                DropdownMenuItem(
                    text = { Text("Share Episode", color = TextPrimary) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Share, contentDescription = null, tint = TextSecondary)
                    },
                    onClick = {
                        menuExpanded = false
                        onShareEpisode()
                    }
                )
            }
        }
    }
}

@Composable
private fun DarkGlassCircleButton(
    onClick: () -> Unit,
    testTag: String,
    size: Dp = 44.dp,
    borderColor: Color = Color.White.copy(alpha = 0.16f),
    content: @Composable () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}
