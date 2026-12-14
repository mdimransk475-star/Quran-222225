package com.example.ui.screens

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.R
import com.example.data.SeriesEpisode
import com.example.data.StoryEpisode
import com.example.data.StorySeries
import com.example.ui.components.GlassCard
import com.example.ui.theme.LocalSakinahPalette
import com.example.ui.theme.LocalSakinahStrings

@Composable
fun StoriesScreen(
    storySeries: List<StorySeries>,
    seriesEpisodes: List<SeriesEpisode>,
    onOpenSeries: (String) -> Unit,
    onPlaySeries: (StorySeries) -> Unit,
    bottomContentPadding: Dp
) {
    val palette = LocalSakinahPalette.current
    val strings = LocalSakinahStrings.current
    val publishedSeries = remember(storySeries) { storySeries.filter { it.published } }
    val episodeCountBySeries = remember(seriesEpisodes) {
        seriesEpisodes
            .filter { it.published }
            .groupingBy { it.seriesId }
            .eachCount()
    }
    var selectedType by remember { mutableStateOf("All") }

    val filtered = remember(publishedSeries, selectedType) {
        when (selectedType) {
            "Story" -> publishedSeries.filter { it.seriesType.equals("Story", ignoreCase = true) }
            "Podcast" -> publishedSeries.filter { it.seriesType.equals("Podcast", ignoreCase = true) }
            else -> publishedSeries
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(10.dp))
        Text(strings.storiesTitle, style = MaterialTheme.typography.headlineMedium, color = palette.textPrimary)
        Text(
            text = strings.storiesSubtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary
        )

        Spacer(Modifier.height(12.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("All", "Story", "Podcast")) { type ->
                val selected = type == selectedType
                val label = when (type) {
                    "Story" -> "Stories"
                    "Podcast" -> "Podcasts"
                    else -> strings.allLabel
                }
                FilterChip(
                    selected = selected,
                    onClick = { selectedType = type },
                    label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.accent.copy(alpha = 0.2f),
                        selectedLabelColor = palette.accent,
                        containerColor = palette.glassSurface,
                        labelColor = palette.textSecondary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = palette.glassBorder,
                        selectedBorderColor = palette.accent.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier.testTag("stories_filter_${type.lowercase()}")
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        if (filtered.isEmpty()) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = strings.noEpisodesYet,
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.textSecondary
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = bottomContentPadding),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(filtered, key = { it.id }) { series ->
                    val epCount = episodeCountBySeries[series.id] ?: 0
                    val isPodcast = series.seriesType.equals("Podcast", ignoreCase = true)

                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("story_series_card_${series.id}"),
                        contentPadding = PaddingValues(14.dp),
                        onClick = { onOpenSeries(series.id) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(92.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(palette.bgTop)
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
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f))
                                            )
                                        )
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(6.dp)
                                        .size(28.dp),
                                    onClick = { onPlaySeries(series) }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = "Play ${series.title}",
                                            tint = Color(0xFF0A0D12),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.width(14.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (isPodcast) palette.accentSecondary.copy(alpha = 0.18f) else palette.accent.copy(alpha = 0.18f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isPodcast) Icons.Rounded.Podcasts else Icons.Rounded.NightsStay,
                                                contentDescription = null,
                                                tint = if (isPodcast) palette.accentSecondary else palette.accent,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = series.seriesType,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isPodcast) palette.accentSecondary else palette.accent
                                            )
                                        }
                                    }

                                    Text(
                                        text = "$epCount ${if (epCount == 1) "Episode" else "Episodes"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary
                                    )
                                }

                                Spacer(Modifier.height(6.dp))

                                Text(
                                    text = series.title,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Text(
                                    text = series.narrator.ifBlank { "Sakinah Reflections" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                if (series.description.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = series.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = "Open Series",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VideoStoryPlayerScreen(
    episode: StoryEpisode,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val palette = LocalSakinahPalette.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bgTop)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("video_player_close")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to Stories",
                        tint = palette.textPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = episode.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accentSecondary
                    )
                    Text(
                        text = episode.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.bgTop)
            ) {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            val controller = MediaController(ctx)
                            controller.setAnchorView(this)
                            setMediaController(controller)
                            setVideoURI(Uri.parse(episode.mediaUrl))
                            setOnPreparedListener { mp ->
                                mp.setVolume(1f, 1f)
                                start()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(Modifier.height(18.dp))

            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(episode.title, style = MaterialTheme.typography.headlineSmall, color = palette.textPrimary)
                Spacer(Modifier.height(4.dp))
                Text(episode.speaker, style = MaterialTheme.typography.titleMedium, color = palette.accent)
                if (episode.description.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(episode.description, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                }
            }
        }
    }
}
