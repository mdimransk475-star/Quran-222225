package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.DefaultReciters
import com.example.data.DownloadedSurahRecord
import com.example.data.ManualSurah
import com.example.data.PlayableSurahTrack
import com.example.data.Reciter
import com.example.data.SeriesEpisode
import com.example.data.StoryEpisode
import com.example.data.StorySeries
import com.example.data.UserFavorite
import com.example.ui.components.GlassCard
import com.example.ui.theme.LocalSakinahPalette
import com.example.ui.theme.LocalSakinahStrings
import com.example.ui.theme.SakinahGold

@Composable
fun FavoritesScreen(
    favorites: List<UserFavorite>,
    reciters: List<Reciter>,
    manualSurahs: List<ManualSurah>,
    offlineDownloads: List<DownloadedSurahRecord>,
    downloadProgress: Map<String, Int>,
    onOpenReciter: (Reciter) -> Unit,
    onPlayFavoriteSurah: (Reciter, Int) -> Unit,
    onDownloadInApp: (PlayableSurahTrack) -> Unit,
    onRemoveFavoriteReciter: (Reciter) -> Unit,
    bottomContentPadding: Dp,
    storySeries: List<StorySeries> = emptyList(),
    seriesEpisodes: List<SeriesEpisode> = emptyList(),
    stories: List<StoryEpisode> = emptyList(),
    onPlayFavoriteSeriesEpisode: (StorySeries, SeriesEpisode) -> Unit = { _, _ -> },
    onPlayFavoriteAudioStory: (StoryEpisode) -> Unit = {},
    onRemoveFavorite: (UserFavorite) -> Unit = {},
    onBack: (() -> Unit)? = null
) {
    if (onBack != null) {
        BackHandler(onBack = onBack)
    }

    val palette = LocalSakinahPalette.current
    val strings = LocalSakinahStrings.current
    val favReciters = remember(favorites) { favorites.filter { it.favType == "reciter" } }
    val favSurahs = remember(favorites) { favorites.filter { it.favType == "surah" } }
    val favStories = remember(favorites) { favorites.filter { it.favType == "story" } }
    val downloadedIds = remember(offlineDownloads) { offlineDownloads.map { it.trackId }.toSet() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("favorites_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to Home",
                        tint = palette.textPrimary
                    )
                }
                Spacer(Modifier.width(4.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(strings.favoritesTitle, style = MaterialTheme.typography.headlineMedium, color = palette.textPrimary)
                Text(
                    text = strings.favoritesSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            }
        }
        Spacer(Modifier.height(14.dp))

        if (favorites.isEmpty()) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = SakinahGold.copy(alpha = 0.75f),
                        modifier = Modifier.size(38.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(strings.noFavoritesYet, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = strings.noFavoritesHint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = bottomContentPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (favReciters.isNotEmpty()) {
                    item(key = "fav_reciters_hdr") {
                        Text(
                            text = "Favourite Reciters",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.accent,
                            modifier = Modifier.testTag("saved_favourite_reciters_section")
                        )
                    }
                    items(favReciters, key = { it.id }) { fav ->
                        val reciter = reciters.firstOrNull { it.id == fav.targetId }
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("saved_reciter_card_${fav.targetId}"),
                            onClick = { reciter?.let(onOpenReciter) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ReciterAvatar(photoUrl = reciter?.photoUrl, name = fav.title, size = 48.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = reciter?.name ?: fav.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = reciter?.country?.takeIf { it.isNotBlank() } ?: fav.subtitle.orEmpty(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (reciter != null) onRemoveFavoriteReciter(reciter)
                                        else onRemoveFavorite(fav)
                                    },
                                    modifier = Modifier.testTag("saved_reciter_star_${fav.targetId}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = "Remove favourite reciter",
                                        tint = SakinahGold
                                    )
                                }
                            }
                        }
                    }
                }

                if (favSurahs.isNotEmpty()) {
                    item(key = "fav_surahs_hdr") {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Saved Surahs",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.accentSecondary,
                            modifier = Modifier.testTag("saved_surahs_section")
                        )
                    }
                    items(favSurahs, key = { it.id }) { fav ->
                        val reciter = reciters.firstOrNull { it.id == fav.reciterId }
                        val tracks = reciter?.let { DefaultReciters.resolvePlayableTracks(it, manualSurahs) }.orEmpty()
                        val trackIdx = tracks.indexOfFirst { it.surahInfo.number.toLong() == fav.surahNumber }
                        val track = tracks.getOrNull(trackIdx)
                        val isDownloaded = track != null && track.trackId in downloadedIds
                        val pct = track?.let { downloadProgress[it.trackId] }

                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                if (reciter != null && trackIdx >= 0) {
                                    onPlayFavoriteSurah(reciter, trackIdx)
                                }
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = fav.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = fav.subtitle.orEmpty(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (reciter != null && trackIdx >= 0) {
                                    IconButton(onClick = { onPlayFavoriteSurah(reciter, trackIdx) }) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Play Surah", tint = palette.accent)
                                    }
                                }
                                if (track != null) {
                                    when {
                                        pct != null -> {
                                            Box(
                                                modifier = Modifier.size(44.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                CircularProgressIndicator(
                                                    progress = { (pct / 100f).coerceIn(0.05f, 1f) },
                                                    strokeWidth = 2.5.dp,
                                                    color = palette.accent,
                                                    modifier = Modifier.size(30.dp)
                                                )
                                                Text(
                                                    "$pct%",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                                                    color = palette.textPrimary
                                                )
                                            }
                                        }
                                        isDownloaded -> {
                                            IconButton(onClick = { }) {
                                                Icon(Icons.Rounded.CheckCircle, contentDescription = strings.downloadedBadge, tint = palette.accent)
                                            }
                                        }
                                        else -> {
                                            IconButton(onClick = { onDownloadInApp(track) }) {
                                                Icon(Icons.Rounded.DownloadForOffline, contentDescription = strings.downloadInApp, tint = palette.accentSecondary)
                                            }
                                        }
                                    }
                                }
                                IconButton(
                                    onClick = { onRemoveFavorite(fav) },
                                    modifier = Modifier.testTag("saved_surah_star_${fav.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = "Remove saved surah",
                                        tint = SakinahGold
                                    )
                                }
                            }
                        }
                    }
                }

                if (favStories.isNotEmpty()) {
                    item(key = "fav_stories_hdr") {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Saved Stories",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.accent,
                            modifier = Modifier.testTag("saved_stories_section")
                        )
                    }
                    items(favStories, key = { it.id }) { fav ->
                        val seriesEpisode = seriesEpisodes.firstOrNull { it.id == fav.targetId }
                        val parentSeries = storySeries.firstOrNull {
                            it.id == (seriesEpisode?.seriesId ?: fav.reciterId)
                        }
                        val legacyStory = if (seriesEpisode == null) {
                            stories.firstOrNull { it.id == fav.targetId }
                        } else null
                        val coverUrl = seriesEpisode?.effectiveArtworkUrl(parentSeries)
                            ?: parentSeries?.coverUrl?.takeIf { it.isNotBlank() }
                            ?: legacyStory?.coverUrl?.takeIf { it.isNotBlank() }
                        val canPlay = (parentSeries != null && seriesEpisode != null) || legacyStory != null

                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("saved_story_card_${fav.targetId}"),
                            onClick = {
                                when {
                                    parentSeries != null && seriesEpisode != null ->
                                        onPlayFavoriteSeriesEpisode(parentSeries, seriesEpisode)
                                    legacyStory != null ->
                                        onPlayFavoriteAudioStory(legacyStory)
                                }
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(palette.accentSecondary.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (!coverUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = coverUrl,
                                            contentDescription = fav.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Podcasts,
                                            contentDescription = null,
                                            tint = palette.accentSecondary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = seriesEpisode?.title ?: legacyStory?.title ?: fav.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = fav.subtitle?.takeIf { it.isNotBlank() }
                                            ?: parentSeries?.title
                                            ?: legacyStory?.speaker.orEmpty(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (canPlay) {
                                    IconButton(
                                        onClick = {
                                            when {
                                                parentSeries != null && seriesEpisode != null ->
                                                    onPlayFavoriteSeriesEpisode(parentSeries, seriesEpisode)
                                                legacyStory != null ->
                                                    onPlayFavoriteAudioStory(legacyStory)
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = "Play Story",
                                            tint = palette.accent
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onRemoveFavorite(fav) },
                                    modifier = Modifier.testTag("saved_story_star_${fav.targetId}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = "Remove saved story",
                                        tint = SakinahGold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

