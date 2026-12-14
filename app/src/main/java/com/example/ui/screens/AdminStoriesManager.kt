package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.data.SeriesEpisode
import com.example.data.StorySeries
import com.example.ui.components.GlassCard
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SakinahGold
import com.example.ui.theme.SakinahRose
import com.example.ui.theme.SakinahTeal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.io.File

@Composable
fun AdminStoriesManagerTab(
    seriesList: List<StorySeries>,
    allEpisodes: List<SeriesEpisode>,
    onSaveSeries: (StorySeries, (StorySeries?) -> Unit) -> Unit,
    onDeleteSeries: (StorySeries) -> Unit,
    onSaveEpisode: (SeriesEpisode, (SeriesEpisode?) -> Unit) -> Unit,
    onDeleteEpisode: (SeriesEpisode) -> Unit,
    onMoveEpisodeOrder: (SeriesEpisode, Int) -> Unit,
    onShowMessage: (String) -> Unit,
    bottomContentPadding: Dp
) {
    var filterType by remember { mutableStateOf("All") }
    var editingSeries by remember { mutableStateOf<StorySeries?>(null) }
    var showSeriesModal by remember { mutableStateOf(false) }

    var episodeModalTargetSeries by remember { mutableStateOf<StorySeries?>(null) }
    var editingEpisode by remember { mutableStateOf<SeriesEpisode?>(null) }
    var expandedSeriesIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingDeleteSeries by remember { mutableStateOf<StorySeries?>(null) }
    var pendingDeleteEpisode by remember { mutableStateOf<SeriesEpisode?>(null) }

    val filteredSeries = remember(seriesList, filterType) {
        when (filterType) {
            "Story" -> seriesList.filter { it.seriesType.equals("Story", ignoreCase = true) }
            "Podcast" -> seriesList.filter { it.seriesType.equals("Podcast", ignoreCase = true) }
            else -> seriesList
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "series_header") {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Stories & Podcasts Studio",
                            style = MaterialTheme.typography.titleLarge,
                            color = SakinahGold,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Create multi-episode Series and add unlimited chapters or podcast episodes.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = {
                            editingSeries = null
                            showSeriesModal = true
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SakinahTeal,
                            contentColor = ObsidianVoid
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("admin_create_series_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Create Series", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New Series", fontWeight = FontWeight.SemiBold)
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("All", "Story", "Podcast").forEach { type ->
                        val selected = filterType == type
                        FilterChip(
                            selected = selected,
                            onClick = { filterType = type },
                            label = { Text(if (type == "All") "All (${seriesList.size})" else type) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SakinahGold.copy(alpha = 0.22f),
                                selectedLabelColor = SakinahGold,
                                containerColor = GlassSurface,
                                labelColor = TextSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = GlassBorder,
                                selectedBorderColor = SakinahGold.copy(alpha = 0.6f)
                            )
                        )
                    }
                }
            }
        }

        if (filteredSeries.isEmpty()) {
            item(key = "empty_series") {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No Series yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Tap '+ New Series' above to create a Story or Podcast show and add multiple episodes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        }

        items(filteredSeries, key = { it.id }) { series ->
            val seriesEpisodes = remember(allEpisodes, series.id) {
                allEpisodes
                    .filter { it.seriesId == series.id }
                    .sortedWith(compareBy({ it.orderIndex }, { it.episodeNumber }))
            }
            val episodeCount = seriesEpisodes.size
            val isExpanded = series.id in expandedSeriesIds

            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_series_card_${series.id}"),
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ObsidianVoid)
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

                    Spacer(Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (series.seriesType.equals("Podcast", ignoreCase = true)) {
                                    SakinahGold.copy(alpha = 0.20f)
                                } else {
                                    SakinahTeal.copy(alpha = 0.20f)
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (series.seriesType.equals("Podcast", ignoreCase = true)) {
                                            Icons.Rounded.Podcasts
                                        } else {
                                            Icons.Rounded.AutoStories
                                        },
                                        contentDescription = null,
                                        tint = if (series.seriesType.equals("Podcast", ignoreCase = true)) SakinahGold else SakinahTeal,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = series.seriesType,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (series.seriesType.equals("Podcast", ignoreCase = true)) SakinahGold else SakinahTeal
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (series.published) Color(0xFF1F6E58).copy(alpha = 0.35f) else Color.White.copy(alpha = 0.10f)
                            ) {
                                Text(
                                    text = if (series.published) "Published" else "Draft",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (series.published) SakinahTeal else TextSecondary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = series.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${series.narrator.ifBlank { "Sakinah" }} • $episodeCount ${if (episodeCount == 1) "Episode" else "Episodes"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = {
                            editingSeries = series
                            showSeriesModal = true
                        },
                        modifier = Modifier.testTag("admin_edit_series_${series.id}")
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit Series", tint = SakinahTeal)
                    }

                    IconButton(
                        onClick = { pendingDeleteSeries = series },
                        modifier = Modifier.testTag("admin_delete_series_${series.id}")
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete Series", tint = SakinahRose)
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Prominent + Add Episode button directly on every Series card + Episodes toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            episodeModalTargetSeries = series
                            editingEpisode = null
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SakinahGold,
                            contentColor = ObsidianVoid
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_card_add_episode_${series.id}")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add Episode", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Episode", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            expandedSeriesIds = if (isExpanded) {
                                expandedSeriesIds - series.id
                            } else {
                                expandedSeriesIds + series.id
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, GlassBorder),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("admin_toggle_episodes_${series.id}")
                    ) {
                        Text(
                            text = "$episodeCount ${if (episodeCount == 1) "Ep" else "Eps"}",
                            color = TextPrimary,
                            style = MaterialTheme.typography.labelMedium
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = "Toggle Episodes",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                if (isExpanded) {
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = GlassBorder)
                    Spacer(Modifier.height(8.dp))

                    if (seriesEpisodes.isEmpty()) {
                        Text(
                            text = "No episodes added yet. Tap '+ Add Episode' to publish Episode 1.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            seriesEpisodes.forEachIndexed { idx, ep ->
                                AdminEpisodeRow(
                                    series = series,
                                    episode = ep,
                                    canMoveUp = idx > 0,
                                    canMoveDown = idx < seriesEpisodes.lastIndex,
                                    onMoveUp = { onMoveEpisodeOrder(ep, -1) },
                                    onMoveDown = { onMoveEpisodeOrder(ep, +1) },
                                    onEdit = {
                                        episodeModalTargetSeries = series
                                        editingEpisode = ep
                                    },
                                    onDelete = { pendingDeleteEpisode = ep }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Step A: Create/Edit Series Modal (also includes + Add Episode button and inline episode management)
    if (showSeriesModal) {
        val currentSeries = editingSeries
        val modalEpisodes = remember(allEpisodes, currentSeries?.id) {
            if (currentSeries == null) emptyList()
            else allEpisodes
                .filter { it.seriesId == currentSeries.id }
                .sortedWith(compareBy({ it.orderIndex }, { it.episodeNumber }))
        }
        SeriesEditorModal(
            initialSeries = currentSeries,
            existingEpisodes = modalEpisodes,
            onDismiss = { showSeriesModal = false },
            onSaveSeries = { draft, openAddEpisodeAfter ->
                onSaveSeries(draft) { saved ->
                    if (saved != null) {
                        editingSeries = saved
                        expandedSeriesIds = expandedSeriesIds + saved.id
                        if (openAddEpisodeAfter) {
                            episodeModalTargetSeries = saved
                            editingEpisode = null
                        } else {
                            showSeriesModal = false
                        }
                    }
                }
            },
            onEditEpisode = { ep ->
                val target = editingSeries ?: return@SeriesEditorModal
                episodeModalTargetSeries = target
                editingEpisode = ep
            },
            onDeleteEpisode = { ep -> pendingDeleteEpisode = ep },
            onMoveEpisodeOrder = onMoveEpisodeOrder,
            onShowMessage = onShowMessage
        )
    }

    // Step B: Add/Edit Episode Modal
    val activeTargetSeries = episodeModalTargetSeries
    if (activeTargetSeries != null) {
        val existingInSeries = remember(allEpisodes, activeTargetSeries.id) {
            allEpisodes
                .filter { it.seriesId == activeTargetSeries.id }
                .sortedWith(compareBy({ it.orderIndex }, { it.episodeNumber }))
        }
        val nextNumber = remember(existingInSeries, editingEpisode) {
            editingEpisode?.episodeNumber
                ?: ((existingInSeries.maxOfOrNull { it.episodeNumber } ?: 0L) + 1L)
        }
        val nextOrderIndex = remember(existingInSeries, editingEpisode) {
            editingEpisode?.orderIndex
                ?: ((existingInSeries.maxOfOrNull { it.orderIndex } ?: -1L) + 1L)
        }
        EpisodeEditorModal(
            series = activeTargetSeries,
            initialEpisode = editingEpisode,
            suggestedEpisodeNumber = nextNumber,
            suggestedOrderIndex = nextOrderIndex,
            onDismiss = {
                episodeModalTargetSeries = null
                editingEpisode = null
            },
            onSaveEpisode = { ep, addAnother ->
                onSaveEpisode(ep) { saved ->
                    if (saved != null) {
                        expandedSeriesIds = expandedSeriesIds + activeTargetSeries.id
                        if (addAnother) {
                            editingEpisode = null
                        } else {
                            episodeModalTargetSeries = null
                            editingEpisode = null
                        }
                    }
                }
            },
            onShowMessage = onShowMessage
        )
    }

    pendingDeleteSeries?.let { target ->
        AdminDeleteConfirmDialog(
            itemTitle = target.title,
            itemCategory = target.seriesType,
            onConfirm = {
                onDeleteSeries(target)
                pendingDeleteSeries = null
            },
            onDismiss = { pendingDeleteSeries = null }
        )
    }

    pendingDeleteEpisode?.let { target ->
        AdminDeleteConfirmDialog(
            itemTitle = target.title,
            itemCategory = "Episode",
            onConfirm = {
                onDeleteEpisode(target)
                pendingDeleteEpisode = null
            },
            onDismiss = { pendingDeleteEpisode = null }
        )
    }
}

@Composable
private fun AdminEpisodeRow(
    series: StorySeries,
    episode: SeriesEpisode,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val thumbUrl = episode.effectiveArtworkUrl(series)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.05f),
        border = BorderStroke(1.dp, GlassBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ObsidianVoid),
                contentAlignment = Alignment.Center
            ) {
                if (!thumbUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = thumbUrl,
                        contentDescription = episode.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.40f))
                    )
                }
                Text(
                    text = episode.episodeNumber.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = episode.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append("Ep ${episode.episodeNumber}")
                        if (!episode.durationLabel.isNullOrBlank()) {
                            append(" • ${episode.durationLabel}")
                        }
                        if (!episode.coverUrl.isNullOrBlank()) {
                            append(" • Custom art")
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(onClick = onMoveUp, enabled = canMoveUp, modifier = Modifier.size(34.dp)) {
                Icon(
                    Icons.Rounded.ArrowUpward,
                    contentDescription = "Move Episode Up",
                    tint = if (canMoveUp) SakinahTeal else TextSecondary.copy(alpha = 0.3f),
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = onMoveDown, enabled = canMoveDown, modifier = Modifier.size(34.dp)) {
                Icon(
                    Icons.Rounded.ArrowDownward,
                    contentDescription = "Move Episode Down",
                    tint = if (canMoveDown) SakinahTeal else TextSecondary.copy(alpha = 0.3f),
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.Edit, contentDescription = "Edit Episode", tint = SakinahGold, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.Delete, contentDescription = "Delete Episode", tint = SakinahRose, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun SeriesEditorModal(
    initialSeries: StorySeries?,
    existingEpisodes: List<SeriesEpisode>,
    onDismiss: () -> Unit,
    onSaveSeries: (StorySeries, openAddEpisodeAfter: Boolean) -> Unit,
    onEditEpisode: (SeriesEpisode) -> Unit,
    onDeleteEpisode: (SeriesEpisode) -> Unit,
    onMoveEpisodeOrder: (SeriesEpisode, Int) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var title by remember(initialSeries?.id) { mutableStateOf(initialSeries?.title.orEmpty()) }
    var seriesType by remember(initialSeries?.id) { mutableStateOf(initialSeries?.seriesType ?: "Story") }
    var narrator by remember(initialSeries?.id) { mutableStateOf(initialSeries?.narrator.orEmpty()) }
    var coverUrl by remember(initialSeries?.id) { mutableStateOf(initialSeries?.coverUrl.orEmpty()) }
    var description by remember(initialSeries?.id) { mutableStateOf(initialSeries?.description.orEmpty()) }
    var defaultBackgroundUrl by remember(initialSeries?.id) { mutableStateOf(initialSeries?.defaultBackgroundUrl.orEmpty()) }

    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            try {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
            }
            coverUrl = copyPickedMediaLocally(context, it, "series_covers", "cover") ?: it.toString()
        }
    }

    val bgPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            try {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
            }
            defaultBackgroundUrl = copyPickedMediaLocally(context, it, "series_backgrounds", "bg") ?: it.toString()
        }
    }

    fun buildSeries(published: Boolean): StorySeries? {
        if (title.isBlank()) {
            onShowMessage("Please enter a Series Title first.")
            return null
        }
        return StorySeries(
            id = initialSeries?.id.orEmpty(),
            title = title.trim(),
            seriesType = seriesType,
            narrator = narrator.trim().ifBlank { "Sakinah" },
            coverUrl = coverUrl.trim().takeIf { it.isNotBlank() },
            description = description.trim(),
            defaultBackgroundUrl = defaultBackgroundUrl.trim().takeIf { it.isNotBlank() },
            published = published
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .clip(RoundedCornerShape(24.dp))
                .border(1.dp, GlassBorder, RoundedCornerShape(24.dp)),
            color = Color(0xFF10151D)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (initialSeries == null) "Create Story / Podcast Series" else "Edit Series",
                        style = MaterialTheme.typography.titleLarge,
                        color = SakinahGold,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close Series Modal", tint = TextSecondary)
                    }
                }

                // Type selector: Story or Podcast
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf("Story", "Podcast").forEach { option ->
                        val selected = seriesType.equals(option, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = { seriesType = option },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (option == "Podcast") Icons.Rounded.Podcasts else Icons.Rounded.AutoStories,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(option) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SakinahTeal.copy(alpha = 0.25f),
                                selectedLabelColor = SakinahTeal,
                                selectedLeadingIconColor = SakinahTeal,
                                containerColor = GlassSurface,
                                labelColor = TextSecondary
                            ),
                            modifier = Modifier.testTag("series_type_${option.lowercase()}")
                        )
                    }
                }

                StudioTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = "Series Title (e.g., Yunus (A.S.))",
                    modifier = Modifier.testTag("series_title_input")
                )

                StudioTextField(
                    value = narrator,
                    onValueChange = { narrator = it },
                    label = "Author / Narrator",
                    modifier = Modifier.testTag("series_narrator_input")
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StudioTextField(
                        value = coverUrl,
                        onValueChange = { coverUrl = it },
                        label = "Series Cover Image URL",
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = "Pick Series Cover", tint = SakinahGold)
                    }
                }

                StudioTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = "Description",
                    singleLine = false
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StudioTextField(
                        value = defaultBackgroundUrl,
                        onValueChange = { defaultBackgroundUrl = it },
                        label = "Default Background Image/Video URL (optional)",
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { bgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Icon(Icons.Rounded.VideoLibrary, contentDescription = "Pick Default Background", tint = SakinahTeal)
                    }
                }

                // Step B inside the Series modal: Episodes section + prominent + Add Episode button
                HorizontalDivider(color = GlassBorder, modifier = Modifier.padding(vertical = 4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Episodes (${existingEpisodes.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Add multiple chapters or podcast episodes to this Series",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Button(
                        onClick = {
                            val draft = buildSeries(published = initialSeries?.published ?: true) ?: return@Button
                            onSaveSeries(draft, true)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SakinahGold,
                            contentColor = ObsidianVoid
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("modal_add_episode_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add Episode", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Episode", fontWeight = FontWeight.Bold)
                    }
                }

                if (existingEpisodes.isNotEmpty() && initialSeries != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        existingEpisodes.forEachIndexed { idx, ep ->
                            AdminEpisodeRow(
                                series = initialSeries,
                                episode = ep,
                                canMoveUp = idx > 0,
                                canMoveDown = idx < existingEpisodes.lastIndex,
                                onMoveUp = { onMoveEpisodeOrder(ep, -1) },
                                onMoveDown = { onMoveEpisodeOrder(ep, +1) },
                                onEdit = { onEditEpisode(ep) },
                                onDelete = { onDeleteEpisode(ep) }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val draft = buildSeries(published = false) ?: return@OutlinedButton
                            onSaveSeries(draft, false)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("series_save_draft_button")
                    ) {
                        Text("Save Draft", color = SakinahGold)
                    }
                    Button(
                        onClick = {
                            val draft = buildSeries(published = true) ?: return@Button
                            onSaveSeries(draft, false)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SakinahTeal,
                            contentColor = ObsidianVoid
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("series_publish_button")
                    ) {
                        Text("Publish Series", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun EpisodeEditorModal(
    series: StorySeries,
    initialEpisode: SeriesEpisode?,
    suggestedEpisodeNumber: Long,
    suggestedOrderIndex: Long,
    onDismiss: () -> Unit,
    onSaveEpisode: (SeriesEpisode, addAnother: Boolean) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var episodeNumberText by remember(initialEpisode?.id, suggestedEpisodeNumber) {
        mutableStateOf(suggestedEpisodeNumber.toString())
    }
    var episodeTitle by remember(initialEpisode?.id, suggestedEpisodeNumber) {
        mutableStateOf(initialEpisode?.title ?: "Episode $suggestedEpisodeNumber")
    }
    var coverUrl by remember(initialEpisode?.id, suggestedEpisodeNumber) {
        mutableStateOf(initialEpisode?.coverUrl.orEmpty())
    }
    var audioUrl by remember(initialEpisode?.id, suggestedEpisodeNumber) {
        mutableStateOf(initialEpisode?.audioUrl.orEmpty())
    }
    var durationLabel by remember(initialEpisode?.id, suggestedEpisodeNumber) {
        mutableStateOf(initialEpisode?.durationLabel.orEmpty())
    }

    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            try {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
            }
            coverUrl = copyPickedMediaLocally(context, it, "episode_covers", "ep_cover") ?: it.toString()
        }
    }

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        try {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: Exception) {
        }
        val displayName = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }.orEmpty()
        audioUrl = copyPickedMediaLocally(context, uri, "episode_audio", "ep_audio") ?: uri.toString()
        if (episodeTitle.isBlank() && displayName.isNotBlank()) {
            episodeTitle = displayName.substringBeforeLast(".")
        }
    }

    fun buildEpisode(): SeriesEpisode? {
        val parsedNum = episodeNumberText.trim().toLongOrNull()?.coerceIn(1L, 1000L) ?: suggestedEpisodeNumber
        val cleanTitle = episodeTitle.trim().ifBlank { "Episode $parsedNum" }
        val cleanAudio = audioUrl.trim()
        if (cleanAudio.isBlank()) {
            onShowMessage("Please enter a Direct Audio URL (.mp3 / .m4a) or pick an audio file.")
            return null
        }
        return SeriesEpisode(
            id = initialEpisode?.id.orEmpty(),
            seriesId = series.id,
            episodeNumber = parsedNum,
            title = cleanTitle,
            coverUrl = coverUrl.trim().takeIf { it.isNotBlank() },
            audioUrl = cleanAudio,
            durationLabel = durationLabel.trim().takeIf { it.isNotBlank() },
            orderIndex = initialEpisode?.orderIndex ?: suggestedOrderIndex,
            published = true
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .clip(RoundedCornerShape(24.dp))
                .border(1.dp, GlassBorder, RoundedCornerShape(24.dp)),
            color = Color(0xFF10151D)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (initialEpisode == null) "Add Episode" else "Edit Episode",
                            style = MaterialTheme.typography.titleLarge,
                            color = SakinahTeal,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Series: ${series.title}",
                            style = MaterialTheme.typography.bodySmall,
                            color = SakinahGold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close Episode Modal", tint = TextSecondary)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StudioTextField(
                        value = episodeNumberText,
                        onValueChange = { input -> episodeNumberText = input.filter { it.isDigit() } },
                        label = "Episode #",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier
                            .width(108.dp)
                            .testTag("episode_number_input")
                    )
                    StudioTextField(
                        value = durationLabel,
                        onValueChange = { durationLabel = it },
                        label = "Duration (e.g., 7 min)",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("episode_duration_input")
                    )
                }

                StudioTextField(
                    value = episodeTitle,
                    onValueChange = { episodeTitle = it },
                    label = "Episode Title (e.g., Episode 1)",
                    modifier = Modifier.testTag("episode_title_input")
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StudioTextField(
                        value = coverUrl,
                        onValueChange = { coverUrl = it },
                        label = "Episode Cover Image URL (specific art)",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("episode_cover_input")
                    )
                    OutlinedButton(
                        onClick = { coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = "Pick Episode Artwork", tint = SakinahGold)
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StudioTextField(
                        value = audioUrl,
                        onValueChange = { audioUrl = it },
                        label = "Direct Audio URL (.mp3 / .m4a)",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("episode_audio_input")
                    )
                    OutlinedButton(
                        onClick = { audioPicker.launch(arrayOf("audio/*")) },
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Icon(Icons.Rounded.AudioFile, contentDescription = "Pick Audio File", tint = SakinahTeal)
                    }
                }

                Spacer(Modifier.height(4.dp))

                if (initialEpisode == null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val ep = buildEpisode() ?: return@OutlinedButton
                                onSaveEpisode(ep, true)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("save_and_add_another_episode_button")
                        ) {
                            Text("Save & +1 More", color = SakinahGold, maxLines = 1)
                        }
                        Button(
                            onClick = {
                                val ep = buildEpisode() ?: return@Button
                                onSaveEpisode(ep, false)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SakinahTeal,
                                contentColor = ObsidianVoid
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("save_episode_button")
                        ) {
                            Text("Save Episode", fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Button(
                        onClick = {
                            val ep = buildEpisode() ?: return@Button
                            onSaveEpisode(ep, false)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SakinahTeal,
                            contentColor = ObsidianVoid
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_episode_button")
                    ) {
                        Text("Update Episode", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = singleLine,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = SakinahTeal,
            unfocusedBorderColor = GlassBorder,
            focusedContainerColor = Color.White.copy(alpha = 0.04f),
            unfocusedContainerColor = Color.White.copy(alpha = 0.03f),
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary
        ),
        modifier = modifier.fillMaxWidth()
    )
}

private fun copyPickedMediaLocally(
    context: android.content.Context,
    uri: Uri,
    folderName: String,
    prefix: String
): String? {
    return try {
        val dir = File(context.filesDir, folderName).apply { mkdirs() }
        val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
        val ext = when {
            mime.contains("png") -> "png"
            mime.contains("webp") -> "webp"
            mime.contains("mp4") -> "mp4"
            mime.contains("mpeg") || mime.contains("mp3") -> "mp3"
            mime.contains("m4a") || mime.contains("aac") -> "m4a"
            mime.contains("wav") -> "wav"
            else -> "jpg"
        }
        val dest = File(dir, "${prefix}_${System.currentTimeMillis()}.$ext")
        context.contentResolver.openInputStream(uri)?.use { input ->
            dest.outputStream().use { output -> input.copyTo(output) }
        }
        Uri.fromFile(dest).toString()
    } catch (_: Exception) {
        null
    }
}
