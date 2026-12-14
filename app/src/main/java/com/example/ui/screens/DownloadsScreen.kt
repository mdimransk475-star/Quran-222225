package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.audio.formatFileSizeLabel
import com.example.data.DownloadedEpisodeRecord
import com.example.data.DownloadedSurahRecord
import com.example.data.ManualSurah
import com.example.data.PlayableSurahTrack
import com.example.data.PlaybackSource
import com.example.data.PlayerUiState
import com.example.data.Reciter
import com.example.data.SeriesEpisode
import com.example.data.StoryEpisode
import com.example.data.StorySeries
import com.example.data.UserFavorite
import com.example.ui.components.GlassCard
import com.example.ui.theme.LocalSakinahPalette
import com.example.ui.theme.LocalSakinahStrings

private enum class OfflineSubTab {
    OFFLINE,
    SAVED
}

@Composable
fun DownloadsScreen(
    downloads: List<DownloadedSurahRecord>,
    downloadedEpisodes: List<DownloadedEpisodeRecord>,
    favorites: List<UserFavorite>,
    reciters: List<Reciter>,
    manualSurahs: List<ManualSurah>,
    downloadProgress: Map<String, Int>,
    playerState: PlayerUiState,
    isAdmin: Boolean = false,
    onPlayOfflineRecord: (DownloadedSurahRecord) -> Unit,
    onExportRecordToDevice: (DownloadedSurahRecord) -> Unit,
    onDeleteRecord: (DownloadedSurahRecord) -> Unit,
    onClearAll: () -> Unit,
    onPlayOfflineEpisode: (DownloadedEpisodeRecord) -> Unit,
    onDeleteOfflineEpisode: (String) -> Unit,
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
    onBackToHome: () -> Unit = {}
) {
    val palette = LocalSakinahPalette.current
    val strings = LocalSakinahStrings.current
    var activeSubTab by remember { mutableStateOf(OfflineSubTab.OFFLINE) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Segmented sub-tab toggle: Offline | Saved
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = palette.glassSurfaceElevated.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, palette.glassBorder),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val offlineSelected = activeSubTab == OfflineSubTab.OFFLINE
                val savedSelected = activeSubTab == OfflineSubTab.SAVED

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (offlineSelected) palette.accent.copy(alpha = 0.22f) else Color.Transparent,
                    border = if (offlineSelected) BorderStroke(1.dp, palette.accent.copy(alpha = 0.5f)) else null,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { activeSubTab = OfflineSubTab.OFFLINE }
                        .testTag("offline_subtab_offline")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OfflinePin,
                            contentDescription = null,
                            tint = if (offlineSelected) palette.accent else palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${strings.navDownloads} (${downloads.size + downloadedEpisodes.size})",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (offlineSelected) palette.accent else palette.textSecondary,
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (savedSelected) palette.accent.copy(alpha = 0.22f) else Color.Transparent,
                    border = if (savedSelected) BorderStroke(1.dp, palette.accent.copy(alpha = 0.5f)) else null,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { activeSubTab = OfflineSubTab.SAVED }
                        .testTag("offline_subtab_saved")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = if (savedSelected) palette.accent else palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${strings.navFavorites} (${favorites.size})",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (savedSelected) palette.accent else palette.textSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        if (activeSubTab == OfflineSubTab.SAVED) {
            FavoritesScreen(
                favorites = favorites,
                reciters = reciters,
                manualSurahs = manualSurahs,
                offlineDownloads = downloads,
                downloadProgress = downloadProgress,
                onOpenReciter = onOpenReciter,
                onPlayFavoriteSurah = onPlayFavoriteSurah,
                onDownloadInApp = onDownloadInApp,
                onRemoveFavoriteReciter = onRemoveFavoriteReciter,
                bottomContentPadding = bottomContentPadding,
                storySeries = storySeries,
                seriesEpisodes = seriesEpisodes,
                stories = stories,
                onPlayFavoriteSeriesEpisode = onPlayFavoriteSeriesEpisode,
                onPlayFavoriteAudioStory = onPlayFavoriteAudioStory,
                onRemoveFavorite = onRemoveFavorite,
                onBack = {
                    activeSubTab = OfflineSubTab.OFFLINE
                    onBackToHome()
                }
            )
        } else {
            OfflineDownloadsBody(
                downloads = downloads,
                downloadedEpisodes = downloadedEpisodes,
                playerState = playerState,
                isAdmin = isAdmin,
                onPlayOfflineRecord = onPlayOfflineRecord,
                onExportRecordToDevice = onExportRecordToDevice,
                onDeleteRecord = onDeleteRecord,
                onClearAll = onClearAll,
                onPlayOfflineEpisode = onPlayOfflineEpisode,
                onDeleteOfflineEpisode = onDeleteOfflineEpisode,
                bottomContentPadding = bottomContentPadding
            )
        }
    }
}

@Composable
private fun OfflineDownloadsBody(
    downloads: List<DownloadedSurahRecord>,
    downloadedEpisodes: List<DownloadedEpisodeRecord>,
    playerState: PlayerUiState,
    isAdmin: Boolean = false,
    onPlayOfflineRecord: (DownloadedSurahRecord) -> Unit,
    onExportRecordToDevice: (DownloadedSurahRecord) -> Unit,
    onDeleteRecord: (DownloadedSurahRecord) -> Unit,
    onClearAll: () -> Unit,
    onPlayOfflineEpisode: (DownloadedEpisodeRecord) -> Unit,
    onDeleteOfflineEpisode: (String) -> Unit,
    bottomContentPadding: Dp
) {
    val palette = LocalSakinahPalette.current
    val strings = LocalSakinahStrings.current
    val totalBytes = remember(downloads, downloadedEpisodes) {
        downloads.sumOf { it.fileSizeBytes } + downloadedEpisodes.sumOf { it.fileSizeBytes }
    }
    val activeTrackId = (playerState.currentSource as? PlaybackSource.QuranTrack)?.track?.trackId
    val activeEpisodeId = (playerState.currentSource as? PlaybackSource.SeriesEpisodeTrack)?.episode?.id

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(4.dp))
        Text(strings.offlineLibraryTitle, style = MaterialTheme.typography.headlineMedium, color = palette.textPrimary)
        Text(
            text = strings.offlineLibrarySubtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary
        )
        Spacer(Modifier.height(12.dp))

        // Summary storage card (existing Surah storage logic preserved)
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OfflinePin,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(28.dp)
                    )
                    Column {
                        val summaryLine = buildString {
                            append("${downloads.size} ${strings.offlineSurahsStored}")
                            if (downloadedEpisodes.isNotEmpty()) {
                                append(" • ${downloadedEpisodes.size} ep")
                            }
                        }
                        Text(
                            text = summaryLine,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Text(
                            text = formatFileSizeLabel(totalBytes),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
                if (downloads.isNotEmpty()) {
                    OutlinedButton(
                        onClick = onClearAll,
                        border = BorderStroke(1.dp, palette.danger.copy(alpha = 0.5f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.danger),
                        modifier = Modifier.testTag("downloads_clear_all_button")
                    ) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.clearAllDownloads)
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        if (downloads.isEmpty() && downloadedEpisodes.isEmpty()) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OfflinePin,
                        contentDescription = null,
                        tint = palette.textMuted,
                        modifier = Modifier.size(42.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(strings.noOfflineSurahsTitle, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = strings.noOfflineSurahsHint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = bottomContentPadding),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(downloads, key = { it.trackId }) { record ->
                    val isCurrent = record.trackId == activeTrackId
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("offline_surah_${record.trackId}"),
                        borderColor = if (isCurrent) palette.glassBorderAccent else palette.glassBorder,
                        onClick = { onPlayOfflineRecord(record) },
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isCurrent) palette.accent.copy(alpha = 0.22f) else palette.accentSecondary.copy(alpha = 0.14f),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    if (isCurrent && playerState.isPlaying) {
                                        Icon(
                                            imageVector = Icons.Rounded.GraphicEq,
                                            contentDescription = strings.playingLabel,
                                            tint = palette.accent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    } else {
                                        Text(
                                            text = "${record.surahNumber}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (isCurrent) palette.accent else palette.accentSecondary
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = record.customTitle ?: record.surahEnglishName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (isCurrent) palette.accent else palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = strings.downloadedBadge,
                                        tint = palette.accent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                Text(
                                    text = "${record.reciterName} • ${formatFileSizeLabel(record.fileSizeBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            IconButton(
                                onClick = { onPlayOfflineRecord(record) },
                                modifier = Modifier.size(42.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = strings.playOffline,
                                    tint = palette.accent
                                )
                            }
                            if (isAdmin) {
                                IconButton(
                                    onClick = { onExportRecordToDevice(record) },
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = strings.saveMp3ToDevice,
                                        tint = palette.accentSecondary
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onDeleteRecord(record) },
                                modifier = Modifier.size(42.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = strings.removeOffline,
                                    tint = palette.danger
                                )
                            }
                        }
                    }
                }

                if (downloadedEpisodes.isNotEmpty()) {
                    item(key = "offline_episodes_header") {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Offline Stories & Podcasts",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.accentSecondary
                        )
                    }
                    items(downloadedEpisodes, key = { "offline_ep_${it.episodeId}" }) { ep ->
                        val isCurrent = ep.episodeId == activeEpisodeId
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("offline_episode_${ep.episodeId}"),
                            borderColor = if (isCurrent) palette.glassBorderAccent else palette.glassBorder,
                            onClick = { onPlayOfflineEpisode(ep) },
                            contentPadding = PaddingValues(14.dp)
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
                                    if (!ep.coverUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = ep.coverUrl,
                                            contentDescription = ep.episodeTitle,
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
                                        text = ep.episodeTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (isCurrent) palette.accent else palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${ep.seriesTitle} • Ep ${ep.episodeNumber} • ${formatFileSizeLabel(ep.fileSizeBytes)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onPlayOfflineEpisode(ep) },
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = strings.playOffline,
                                        tint = palette.accent
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteOfflineEpisode(ep.episodeId) },
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = strings.removeOffline,
                                        tint = palette.danger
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
