package com.example.ui.screens

import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import java.io.File
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.audio.AmbientIconCatalog
import com.example.audio.AmbientIconCategory
import com.example.config.FirebaseConfig
import com.example.data.AdminRecord
import com.example.data.AdminUploadLog
import com.example.data.BackgroundVideo
import com.example.data.Broadcast
import com.example.data.CountryCatalog
import com.example.data.CustomAmbientSound
import com.example.data.DefaultReciters
import com.example.data.ManualSurah
import com.example.data.Reciter
import com.example.data.SeriesEpisode
import com.example.data.StoryEpisode
import com.example.data.StorySeries
import com.example.data.SurahCatalog
import com.example.data.UserProfile
import com.example.ui.components.GlassCard
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SakinahGold
import com.example.ui.theme.SakinahRose
import com.example.ui.theme.SakinahTeal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

enum class AdminSubTab(val label: String) {
    RECITERS("Reciters"),
    USERS("Users & Admins"),
    SURAH_UPLOAD("Manual Surah"),
    VIDEOS("Videos"),
    AMBIENT_SOUNDS("Ambient Sounds"),
    STORIES("Stories Studio"),
    BROADCASTS("Broadcasts"),
    VERSIONS("Versions & Backup")
}

@Composable
fun AdminPortalScreen(
    reciters: List<Reciter>,
    manualSurahs: List<ManualSurah>,
    stories: List<StoryEpisode>,
    storySeries: List<StorySeries>,
    seriesEpisodes: List<SeriesEpisode>,
    backgroundVideos: List<BackgroundVideo>,
    customAmbientSounds: List<CustomAmbientSound>,
    broadcasts: List<Broadcast>,
    uploadLogs: List<AdminUploadLog>,
    registeredUsers: List<UserProfile> = emptyList(),
    adminRecords: List<AdminRecord> = emptyList(),
    currentUserUid: String = "",
    onSetUserAdminStatus: (UserProfile, Boolean, (Boolean) -> Unit) -> Unit = { _, _, cb -> cb(false) },
    onSaveReciter: (Reciter, (Boolean) -> Unit) -> Unit,
    onDeleteReciter: (Reciter) -> Unit = {},
    onMoveReciterOrder: (Reciter, Int) -> Unit,
    onAutoDetectSurahs: suspend (String) -> Result<List<Long>> = { Result.success(emptyList()) },
    onPublishManualSurah: (Reciter, Int, String, String, String?, (Boolean) -> Unit) -> Unit,
    onDeleteManualSurah: (ManualSurah) -> Unit = {},
    onSaveStoryEpisode: (StoryEpisode, (Boolean) -> Unit) -> Unit,
    onDeleteStoryEpisode: (String) -> Unit,
    onSaveStorySeries: (StorySeries, (StorySeries?) -> Unit) -> Unit,
    onDeleteStorySeries: (StorySeries) -> Unit,
    onSaveSeriesEpisode: (SeriesEpisode, (SeriesEpisode?) -> Unit) -> Unit,
    onDeleteSeriesEpisode: (SeriesEpisode) -> Unit,
    onMoveSeriesEpisodeOrder: (SeriesEpisode, Int) -> Unit,
    onSaveBackgroundVideo: (String, String, (Boolean) -> Unit) -> Unit,
    onDeleteBackgroundVideo: (BackgroundVideo) -> Unit = {},
    onSaveCustomAmbientSound: (soundId: String, title: String, subtitle: String?, audioUrl: String, fileExtension: String?, iconName: String, onDone: (Boolean) -> Unit) -> Unit,
    onDeleteCustomAmbientSound: (CustomAmbientSound) -> Unit,
    onPublishBroadcast: (String, String, (Boolean) -> Unit) -> Unit,
    onDeleteBroadcast: (Broadcast) -> Unit = {},
    onBuildBackupJson: () -> String,
    onShowMessage: (String) -> Unit,
    onBack: (() -> Unit)? = null,
    bottomContentPadding: Dp
) {
    var activeSubTab by remember { mutableStateOf(AdminSubTab.RECITERS) }

    if (onBack != null) {
        BackHandler(onBack = onBack)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(10.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("admin_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back from Admin Portal",
                        tint = SakinahGold
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Admin Portal", style = MaterialTheme.typography.headlineMedium, color = SakinahGold)
                Text(
                    text = "Manage Reciters, Surahs, Videos, Ambient Sounds & Multi-Episode Series",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(AdminSubTab.entries) { subTab ->
                val selected = subTab == activeSubTab
                FilterChip(
                    selected = selected,
                    onClick = { activeSubTab = subTab },
                    label = { Text(subTab.label) },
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
                    ),
                    modifier = Modifier.testTag("admin_subtab_${subTab.name.lowercase()}")
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        when (activeSubTab) {
            AdminSubTab.RECITERS -> ReciterManagerTab(
                reciters = reciters,
                manualSurahs = manualSurahs,
                onSaveReciter = onSaveReciter,
                onDeleteReciter = onDeleteReciter,
                onMoveReciterOrder = onMoveReciterOrder,
                onAutoDetectSurahs = onAutoDetectSurahs,
                onShowMessage = onShowMessage,
                bottomContentPadding = bottomContentPadding
            )
            AdminSubTab.USERS -> AdminUsersManagerTab(
                users = registeredUsers,
                adminRecords = adminRecords,
                currentUserUid = currentUserUid,
                onSetUserAdminStatus = onSetUserAdminStatus,
                onShowMessage = onShowMessage,
                bottomContentPadding = bottomContentPadding
            )
            AdminSubTab.SURAH_UPLOAD -> ManualSurahStudioTab(
                reciters = reciters,
                manualSurahs = manualSurahs,
                uploadLogs = uploadLogs,
                onPublishManualSurah = onPublishManualSurah,
                onDeleteManualSurah = onDeleteManualSurah,
                onShowMessage = onShowMessage,
                bottomContentPadding = bottomContentPadding
            )
            AdminSubTab.VIDEOS -> BackgroundVideoManagerTab(
                backgroundVideos = backgroundVideos,
                onSaveBackgroundVideo = onSaveBackgroundVideo,
                onDeleteBackgroundVideo = onDeleteBackgroundVideo,
                bottomContentPadding = bottomContentPadding
            )
            AdminSubTab.AMBIENT_SOUNDS -> AmbientSoundManagerTab(
                customAmbientSounds = customAmbientSounds,
                onSaveCustomAmbientSound = onSaveCustomAmbientSound,
                onDeleteCustomAmbientSound = onDeleteCustomAmbientSound,
                onShowMessage = onShowMessage,
                bottomContentPadding = bottomContentPadding
            )
            AdminSubTab.STORIES -> AdminStoriesManagerTab(
                seriesList = storySeries,
                allEpisodes = seriesEpisodes,
                onSaveSeries = onSaveStorySeries,
                onDeleteSeries = onDeleteStorySeries,
                onSaveEpisode = onSaveSeriesEpisode,
                onDeleteEpisode = onDeleteSeriesEpisode,
                onMoveEpisodeOrder = onMoveSeriesEpisodeOrder,
                onShowMessage = onShowMessage,
                bottomContentPadding = bottomContentPadding
            )
            AdminSubTab.BROADCASTS -> BroadcastsManagerTab(
                broadcasts = broadcasts,
                onPublishBroadcast = onPublishBroadcast,
                onDeleteBroadcast = onDeleteBroadcast,
                bottomContentPadding = bottomContentPadding
            )
            AdminSubTab.VERSIONS -> VersionsAndBackupTab(
                reciterCount = reciters.size,
                manualCount = manualSurahs.size,
                storyCount = storySeries.size + seriesEpisodes.size,
                onBuildBackupJson = onBuildBackupJson,
                onShowMessage = onShowMessage,
                bottomContentPadding = bottomContentPadding
            )
        }
    }
}

@Composable
private fun ReciterManagerTab(
    reciters: List<Reciter>,
    manualSurahs: List<ManualSurah>,
    onSaveReciter: (Reciter, (Boolean) -> Unit) -> Unit,
    onDeleteReciter: (Reciter) -> Unit,
    onMoveReciterOrder: (Reciter, Int) -> Unit,
    onAutoDetectSurahs: suspend (String) -> Result<List<Long>>,
    onShowMessage: (String) -> Unit,
    bottomContentPadding: Dp
) {
    var modalOpen by remember { mutableStateOf(false) }
    var editingReciter by remember { mutableStateOf<Reciter?>(null) }
    var pendingDeleteReciter by remember { mutableStateOf<Reciter?>(null) }

    val orderedReciters = remember(reciters) { reciters.sortedBy { it.orderIndex } }
    val missingPhotoCount = remember(orderedReciters) {
        orderedReciters.count { it.photoUrl.isNullOrBlank() }
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Compact Top Action Card strictly for adding a brand-new reciter (no scroll-up editing needed)
        item(key = "reciter_top_actions") {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Reciters Catalog (${orderedReciters.size})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                        Text(
                            text = if (missingPhotoCount > 0) {
                                "$missingPhotoCount ${if (missingPhotoCount == 1) "reciter needs" else "reciters need"} a portrait photo"
                            } else {
                                "Tap the pencil icon on any reciter to edit in place"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (missingPhotoCount > 0) SakinahGold else TextSecondary
                        )
                    }
                    Button(
                        onClick = {
                            editingReciter = null
                            modalOpen = true
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SakinahTeal,
                            contentColor = ObsidianVoid
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("admin_add_new_reciter_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Add New", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        items(orderedReciters, key = { it.id }) { reciter ->
            val count = DefaultReciters.countDistinctAvailableSurahs(reciter, manualSurahs)
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_reciter_card_${reciter.id}")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left: 48dp rounded-square portrait thumbnail or distinct dashed "No Photo" placeholder
                    AdminReciterThumbnail(
                        photoUrl = reciter.photoUrl,
                        contentDescription = reciter.name,
                        size = 48.dp,
                        modifier = Modifier.testTag("admin_reciter_thumb_${reciter.id}")
                    )

                    Spacer(Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = reciter.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (reciter.isUpcoming || reciter.isNewReciter) {
                                val badgeColor = if (reciter.isUpcoming) SakinahGold else SakinahTeal
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = badgeColor.copy(alpha = 0.18f),
                                    border = BorderStroke(0.75.dp, badgeColor.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = if (reciter.isUpcoming) "UPCOMING" else "NEW",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = badgeColor,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = buildString {
                                append(CountryCatalog.formatWithFlag(reciter.country))
                                append(" • ")
                                if (reciter.isUpcoming) {
                                    append(reciter.upcomingNote.ifBlank { "Coming Soon" })
                                } else {
                                    append("$count Surahs")
                                }
                                append(" • #${reciter.orderIndex + 1}")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = SakinahTeal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = { onMoveReciterOrder(reciter, -1) },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowUpward,
                            contentDescription = "Move Up",
                            tint = TextSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = { onMoveReciterOrder(reciter, 1) },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowDownward,
                            contentDescription = "Move Down",
                            tint = TextSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            editingReciter = reciter
                            modalOpen = true
                        },
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("admin_edit_reciter_btn_${reciter.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit Reciter",
                            tint = SakinahGold,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = { pendingDeleteReciter = reciter },
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("admin_delete_reciter_btn_${reciter.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Delete Reciter",
                            tint = SakinahRose,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }

    if (modalOpen) {
        AdminReciterEditorModal(
            initialReciter = editingReciter,
            defaultOrderIndex = orderedReciters.size,
            onAutoDetectSurahs = onAutoDetectSurahs,
            onSaveReciter = onSaveReciter,
            onShowMessage = onShowMessage,
            onDismiss = {
                modalOpen = false
                editingReciter = null
            }
        )
    }

    pendingDeleteReciter?.let { target ->
        AdminDeleteConfirmDialog(
            itemTitle = target.name,
            itemCategory = "Reciter",
            onConfirm = {
                onDeleteReciter(target)
                pendingDeleteReciter = null
            },
            onDismiss = { pendingDeleteReciter = null }
        )
    }
}

@Composable
private fun ManualSurahStudioTab(
    reciters: List<Reciter>,
    manualSurahs: List<ManualSurah>,
    uploadLogs: List<AdminUploadLog>,
    onPublishManualSurah: (Reciter, Int, String, String, String?, (Boolean) -> Unit) -> Unit,
    onDeleteManualSurah: (ManualSurah) -> Unit,
    onShowMessage: (String) -> Unit,
    bottomContentPadding: Dp
) {
    val context = LocalContext.current
    var selectedReciter by remember(reciters) { mutableStateOf(reciters.firstOrNull()) }
    var surahNumberText by remember { mutableStateOf("1") }
    var title by remember { mutableStateOf("Al-Fatihah (Studio Master)") }
    var audioUrl by remember { mutableStateOf("") }
    var durationLabel by remember { mutableStateOf("") }
    var isPreviewPlaying by remember { mutableStateOf(false) }
    var previewPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var pendingDeleteSurah by remember { mutableStateOf<ManualSurah?>(null) }

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            try {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
            }
            audioUrl = it.toString()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try { previewPlayer?.release() } catch (_: Exception) {}
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "manual_surah_form") {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Manual Surah Audio Upload", style = MaterialTheme.typography.titleLarge, color = SakinahTeal)
                Text(
                    text = "Attach custom Surah MP3s to ANY reciter (coexists with 114-Surah servers)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(10.dp))

                Text("Select Reciter", style = MaterialTheme.typography.labelLarge, color = SakinahGold)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(reciters, key = { it.id }) { reciter ->
                        val isSelected = selectedReciter?.id == reciter.id
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedReciter = reciter },
                            label = { Text(reciter.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SakinahTeal.copy(alpha = 0.22f),
                                selectedLabelColor = SakinahTeal
                            )
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                AdminTextField(surahNumberText, {
                    surahNumberText = it
                    val num = it.toIntOrNull()
                    if (num != null && num in 1..114) {
                        title = "${SurahCatalog.getByNumber(num).englishName} (Studio)"
                    }
                }, "Surah Number (1-114)")
                Spacer(Modifier.height(8.dp))
                AdminTextField(title, { title = it }, "Track Title")
                Spacer(Modifier.height(8.dp))
                AdminTextField(durationLabel, { durationLabel = it }, "Duration Label (optional, e.g. 04:20)")
                Spacer(Modifier.height(8.dp))

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdminTextField(audioUrl, { audioUrl = it }, "Audio URL or Picked File", modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = { audioPicker.launch(arrayOf("audio/*")) }) {
                        Icon(Icons.Rounded.AudioFile, contentDescription = "Pick Audio", tint = SakinahGold)
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            if (isPreviewPlaying) {
                                try { previewPlayer?.stop(); previewPlayer?.release() } catch (_: Exception) {}
                                previewPlayer = null
                                isPreviewPlaying = false
                            } else if (audioUrl.isNotBlank()) {
                                try {
                                    val mp = MediaPlayer().apply {
                                        if (audioUrl.startsWith("content://")) setDataSource(context, Uri.parse(audioUrl))
                                        else setDataSource(audioUrl)
                                        setOnPreparedListener { it.start(); isPreviewPlaying = true }
                                        setOnCompletionListener { isPreviewPlaying = false }
                                        setOnErrorListener { _, _, _ ->
                                            isPreviewPlaying = false
                                            onShowMessage("Preview failed to load audio.")
                                            true
                                        }
                                        prepareAsync()
                                    }
                                    previewPlayer = mp
                                } catch (e: Exception) {
                                    onShowMessage("Preview error: ${e.localizedMessage}")
                                }
                            }
                        },
                        enabled = audioUrl.isNotBlank()
                    ) {
                        Icon(
                            if (isPreviewPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = "Preview Audio",
                            tint = SakinahGold
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (isPreviewPlaying) "Stop" else "Preview", color = TextPrimary)
                    }

                    Button(
                        onClick = {
                            val rec = selectedReciter ?: return@Button
                            val num = surahNumberText.toIntOrNull()?.takeIf { it in 1..114 } ?: run {
                                onShowMessage("Enter a valid Surah number (1-114)")
                                return@Button
                            }
                            if (audioUrl.isBlank() || title.isBlank()) {
                                onShowMessage("Provide both a track title and audio file/URL")
                                return@Button
                            }
                            onPublishManualSurah(rec, num, title, audioUrl, durationLabel.takeIf { it.isNotBlank() }) { ok ->
                                if (ok) audioUrl = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SakinahTeal, contentColor = ObsidianVoid),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Publish Surah")
                    }
                }
            }
        }

        item(key = "manual_surahs_hdr") {
            Text(
                text = "Uploaded Manual Surahs (${manualSurahs.size})",
                style = MaterialTheme.typography.titleMedium,
                color = SakinahTeal
            )
        }

        if (manualSurahs.isEmpty()) {
            item(key = "manual_surahs_empty") {
                GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                    Text(
                        text = "No manual Surah uploads yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        } else {
            items(manualSurahs, key = { it.id }) { ms ->
                val reciterName = remember(reciters, ms.reciterId) {
                    reciters.firstOrNull { it.id == ms.reciterId }?.name ?: ms.reciterId
                }
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_manual_surah_card_${ms.id}"),
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SakinahTeal.copy(alpha = 0.16f),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = ms.surahNumber.toString(),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = SakinahTeal
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ms.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    append(reciterName)
                                    append(" • Surah ${ms.surahNumber}")
                                    if (!ms.durationLabel.isNullOrBlank()) append(" • ${ms.durationLabel}")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { pendingDeleteSurah = ms },
                            modifier = Modifier.testTag("admin_delete_manual_surah_${ms.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "Delete Manual Surah",
                                tint = SakinahRose
                            )
                        }
                    }
                }
            }
        }

        item(key = "upload_logs_hdr") {
            Text("Admin-Only Upload Logs (${uploadLogs.size})", style = MaterialTheme.typography.titleMedium, color = SakinahGold)
        }

        items(uploadLogs, key = { it.id }) { log ->
            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                Text(log.action, style = MaterialTheme.typography.labelLarge, color = SakinahTeal)
                Text(log.targetName, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            }
        }
    }

    pendingDeleteSurah?.let { target ->
        AdminDeleteConfirmDialog(
            itemTitle = target.title,
            itemCategory = "Manual Surah",
            onConfirm = {
                onDeleteManualSurah(target)
                pendingDeleteSurah = null
            },
            onDismiss = { pendingDeleteSurah = null }
        )
    }
}

@Composable
private fun BackgroundVideoManagerTab(
    backgroundVideos: List<BackgroundVideo>,
    onSaveBackgroundVideo: (String, String, (Boolean) -> Unit) -> Unit,
    onDeleteBackgroundVideo: (BackgroundVideo) -> Unit,
    bottomContentPadding: Dp
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var videoUrl by remember { mutableStateOf("") }
    var pendingDeleteVideo by remember { mutableStateOf<BackgroundVideo?>(null) }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        try {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: Exception) {
        }
        try {
            val dir = File(context.filesDir, "background_videos").apply { mkdirs() }
            val ext = context.contentResolver.getType(uri).orEmpty().let { mime ->
                if (mime.contains("webm")) "webm" else "mp4"
            }
            val destFile = File(dir, "bg_${System.currentTimeMillis()}.$ext")
            context.contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            videoUrl = Uri.fromFile(destFile).toString()
        } catch (_: Exception) {
            videoUrl = uri.toString()
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "bg_video_form") {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Background Video Manager", style = MaterialTheme.typography.titleLarge, color = SakinahTeal)
                Text(
                    text = "Custom MP4/WebM videos loop silently (permanently muted) behind Now Playing",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(10.dp))
                AdminTextField(title, { title = it }, "Video Title (e.g., Rain on Mosque Courtyard)")
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdminTextField(videoUrl, { videoUrl = it }, "MP4/WebM URL or Picked File", modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = { videoPicker.launch(arrayOf("video/*")) }) {
                        Icon(Icons.Rounded.VideoFile, contentDescription = "Pick Video", tint = SakinahGold)
                    }
                }

                if (videoUrl.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(14.dp))
                    ) {
                        key(videoUrl) {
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
                                            setVideoURI(Uri.parse(videoUrl))
                                        } catch (_: Throwable) {
                                        }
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
                    }
                }

                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        if (title.isBlank() || videoUrl.isBlank()) return@Button
                        onSaveBackgroundVideo(title, videoUrl) { ok ->
                            if (ok) { title = ""; videoUrl = "" }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SakinahTeal, contentColor = ObsidianVoid),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Publish Background Video")
                }
            }
        }

        items(backgroundVideos, key = { it.id }) { bg ->
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_bg_video_card_${bg.id}"),
                contentPadding = PaddingValues(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(bg.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            text = bg.videoUrl.ifBlank { "Built-in Atmospheric Preset (${bg.presetKey})" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { pendingDeleteVideo = bg },
                        modifier = Modifier.testTag("admin_delete_bg_video_${bg.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Delete Background Video",
                            tint = SakinahRose
                        )
                    }
                }
            }
        }
    }

    pendingDeleteVideo?.let { target ->
        AdminDeleteConfirmDialog(
            itemTitle = target.title,
            itemCategory = "Background Video",
            onConfirm = {
                onDeleteBackgroundVideo(target)
                pendingDeleteVideo = null
            },
            onDismiss = { pendingDeleteVideo = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AmbientSoundManagerTab(
    customAmbientSounds: List<CustomAmbientSound>,
    onSaveCustomAmbientSound: (soundId: String, title: String, subtitle: String?, audioUrl: String, fileExtension: String?, iconName: String, onDone: (Boolean) -> Unit) -> Unit,
    onDeleteCustomAmbientSound: (CustomAmbientSound) -> Unit,
    onShowMessage: (String) -> Unit,
    bottomContentPadding: Dp
) {
    val context = LocalContext.current
    var editingId by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var subtitle by remember { mutableStateOf("") }
    var audioUrl by remember { mutableStateOf("") }
    var fileExtension by remember { mutableStateOf<String?>(null) }
    var selectedIconName by remember { mutableStateOf("Volume2") }
    var activePreviewKey by remember { mutableStateOf<String?>(null) }
    var previewPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var pendingDeleteSound by remember { mutableStateOf<CustomAmbientSound?>(null) }

    fun stopPreview() {
        try {
            previewPlayer?.stop()
            previewPlayer?.release()
        } catch (_: Exception) {
        } finally {
            previewPlayer = null
            activePreviewKey = null
        }
    }

    fun startPreview(key: String, url: String) {
        if (activePreviewKey == key) {
            stopPreview()
            return
        }
        stopPreview()
        try {
            val mp = MediaPlayer().apply {
                isLooping = true
                if (url.startsWith("content://") || url.startsWith("file://")) {
                    setDataSource(context, Uri.parse(url))
                } else {
                    setDataSource(url)
                }
                setOnPreparedListener {
                    it.isLooping = true
                    it.start()
                    activePreviewKey = key
                }
                setOnErrorListener { _, _, _ ->
                    stopPreview()
                    onShowMessage("Preview failed to load ambient audio.")
                    true
                }
                prepareAsync()
            }
            previewPlayer = mp
        } catch (e: Exception) {
            stopPreview()
            onShowMessage("Preview error: ${e.localizedMessage ?: "Invalid audio"}")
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

        val mimeType = context.contentResolver.getType(uri).orEmpty().lowercase()
        val detectedExt = when {
            displayName.endsWith(".mp3", ignoreCase = true) || mimeType.contains("mpeg") || mimeType.contains("mp3") -> "mp3"
            displayName.endsWith(".wav", ignoreCase = true) || mimeType.contains("wav") -> "wav"
            displayName.endsWith(".ogg", ignoreCase = true) || mimeType.contains("ogg") -> "ogg"
            else -> null
        }

        if (detectedExt == null) {
            onShowMessage("Please select an .mp3, .wav, or .ogg audio file.")
            return@rememberLauncherForActivityResult
        }

        try {
            val dir = File(context.filesDir, "ambient_sounds").apply { mkdirs() }
            val destFile = File(dir, "amb_${System.currentTimeMillis()}.$detectedExt")
            context.contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            audioUrl = Uri.fromFile(destFile).toString()
            fileExtension = detectedExt
            if (title.isBlank() && displayName.isNotBlank()) {
                title = displayName.substringBeforeLast(".").replace('_', ' ').replace('-', ' ')
            }
        } catch (e: Exception) {
            audioUrl = uri.toString()
            fileExtension = detectedExt
        }
    }

    DisposableEffect(Unit) {
        onDispose { stopPreview() }
    }

    val selectedIconOption = remember(selectedIconName) {
        AmbientIconCatalog.resolveOption(selectedIconName)
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "ambient_sound_form") {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(selectedIconOption.vector, contentDescription = null, tint = SakinahTeal)
                    Text(
                        text = if (editingId.isBlank()) "Ambient Sound Effects" else "Edit Ambient Sound",
                        style = MaterialTheme.typography.titleLarge,
                        color = SakinahTeal
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Upload custom ambient audio loops (.mp3, .wav, .ogg) with a custom icon. Published sounds appear in the user ambient selector and auto-sync with Quran play/pause.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(10.dp))
                AdminTextField(title, { title = it }, "Sound Title (e.g., Night Rain, Forest Birds, Train)")
                Spacer(Modifier.height(8.dp))
                AdminTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    label = "Subtitle / Description (Optional, e.g., Calm rhythmic train journey)"
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdminTextField(
                        value = audioUrl,
                        onValueChange = {
                            audioUrl = it
                            fileExtension = it.substringAfterLast('.', "").lowercase()
                                .substringBefore('?')
                                .takeIf { ext -> ext in setOf("mp3", "wav", "ogg") }
                        },
                        label = ".mp3 / .wav / .ogg URL or Picked File",
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            audioPicker.launch(arrayOf("audio/mpeg", "audio/wav", "audio/x-wav", "audio/ogg", "audio/*"))
                        },
                        modifier = Modifier.testTag("admin_pick_ambient_audio")
                    ) {
                        Icon(Icons.Rounded.AudioFile, contentDescription = "Pick Ambient Audio", tint = SakinahGold)
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Interactive Scrollable Categorized Icon Picker Grid (34 icons)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Choose Matching Icon (${AmbientIconCatalog.allIcons.size})", style = MaterialTheme.typography.labelLarge, color = SakinahGold)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = SakinahTeal.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, SakinahTeal.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = selectedIconOption.vector,
                                contentDescription = selectedIconOption.label,
                                tint = SakinahTeal,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = selectedIconOption.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = SakinahTeal
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black.copy(alpha = 0.28f))
                        .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp)
                        .testTag("admin_ambient_icon_picker_grid")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        AmbientIconCategory.entries.forEach { category ->
                            val categoryIcons = remember(category) {
                                AmbientIconCatalog.allIcons.filter { it.category == category }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = category.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SakinahGold
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    categoryIcons.forEach { option ->
                                        val isSelected = selectedIconName.equals(option.key, ignoreCase = true)
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .width(64.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(
                                                    if (isSelected) SakinahTeal.copy(alpha = 0.22f)
                                                    else Color.White.copy(alpha = 0.05f)
                                                )
                                                .border(
                                                    width = if (isSelected) 2.dp else 1.dp,
                                                    color = if (isSelected) SakinahTeal else GlassBorder,
                                                    shape = RoundedCornerShape(12.dp)
                                                )
                                                .clickable { selectedIconName = option.key }
                                                .padding(vertical = 8.dp, horizontal = 4.dp)
                                                .testTag("ambient_icon_option_${option.key}")
                                        ) {
                                            Icon(
                                                imageVector = option.vector,
                                                contentDescription = option.label,
                                                tint = if (isSelected) SakinahTeal else TextPrimary,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = option.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isSelected) SakinahTeal else TextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val previewingDraft = activePreviewKey == "draft"
                    OutlinedButton(
                        onClick = {
                            if (audioUrl.isNotBlank()) startPreview("draft", audioUrl)
                        },
                        enabled = audioUrl.isNotBlank()
                    ) {
                        Icon(
                            if (previewingDraft) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = "Preview Ambient Audio",
                            tint = SakinahGold
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (previewingDraft) "Stop" else "Preview", color = TextPrimary)
                    }

                    Button(
                        onClick = {
                            if (title.isBlank() || audioUrl.isBlank()) {
                                onShowMessage("Enter a sound title and choose an .mp3, .wav, or .ogg file or URL.")
                                return@Button
                            }
                            stopPreview()
                            onSaveCustomAmbientSound(editingId, title, subtitle.trim().takeIf { it.isNotBlank() }, audioUrl, fileExtension, selectedIconName) { ok ->
                                if (ok) {
                                    editingId = ""
                                    title = ""
                                    subtitle = ""
                                    audioUrl = ""
                                    fileExtension = null
                                    selectedIconName = "Volume2"
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SakinahTeal, contentColor = ObsidianVoid),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_publish_ambient_sound")
                    ) {
                        Text(if (editingId.isBlank()) "Publish Sound Effect" else "Update Sound Effect")
                    }

                    if (editingId.isNotBlank()) {
                        OutlinedButton(onClick = {
                            editingId = ""
                            title = ""
                            subtitle = ""
                            audioUrl = ""
                            fileExtension = null
                            selectedIconName = "Volume2"
                        }) {
                            Text("Cancel", color = TextPrimary)
                        }
                    }
                }
            }
        }

        item(key = "ambient_sounds_header") {
            Text(
                text = "Published Ambient Sound Effects (${customAmbientSounds.size})",
                style = MaterialTheme.typography.titleMedium,
                color = SakinahGold
            )
        }

        if (customAmbientSounds.isEmpty()) {
            item(key = "ambient_sounds_empty") {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No custom ambient sounds uploaded yet. Add an .mp3, .wav, or .ogg loop above.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        } else {
            items(customAmbientSounds, key = { it.id }) { sound ->
                val isPreviewing = activePreviewKey == sound.id
                val iconOpt = remember(sound.iconName) { AmbientIconCatalog.resolveOption(sound.iconName) }
                GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(SakinahTeal.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = iconOpt.vector,
                                contentDescription = iconOpt.label,
                                tint = SakinahTeal,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(sound.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                text = sound.displaySubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { startPreview(sound.id, sound.audioUrl) }) {
                            Icon(
                                imageVector = if (isPreviewing) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPreviewing) "Stop preview" else "Preview sound",
                                tint = SakinahGold
                            )
                        }
                        IconButton(
                            onClick = {
                                editingId = sound.id
                                title = sound.title
                                subtitle = sound.subtitle.orEmpty()
                                audioUrl = sound.audioUrl
                                fileExtension = sound.fileExtension
                                selectedIconName = sound.iconName ?: "Volume2"
                            },
                            modifier = Modifier.testTag("edit_ambient_${sound.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit Ambient Sound",
                                tint = SakinahTeal
                            )
                        }
                        IconButton(
                            onClick = { pendingDeleteSound = sound },
                            modifier = Modifier.testTag("admin_delete_ambient_${sound.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "Delete Ambient Sound",
                                tint = SakinahRose
                            )
                        }
                    }
                }
            }
        }
    }

    pendingDeleteSound?.let { sound ->
        AdminDeleteConfirmDialog(
            itemTitle = sound.title,
            itemCategory = "Ambient Sound",
            onConfirm = {
                if (activePreviewKey == sound.id) stopPreview()
                if (editingId == sound.id) {
                    editingId = ""; title = ""; subtitle = ""; audioUrl = ""; fileExtension = null; selectedIconName = "Volume2"
                }
                if (sound.audioUrl.startsWith("file://")) {
                    try {
                        Uri.parse(sound.audioUrl).path?.let { File(it).delete() }
                    } catch (_: Exception) {
                    }
                }
                onDeleteCustomAmbientSound(sound)
                pendingDeleteSound = null
            },
            onDismiss = { pendingDeleteSound = null }
        )
    }
}

@Composable
private fun StoriesStudioTab(
    stories: List<StoryEpisode>,
    onSaveStoryEpisode: (StoryEpisode, (Boolean) -> Unit) -> Unit,
    onDeleteStoryEpisode: (String) -> Unit,
    bottomContentPadding: Dp
) {
    val context = LocalContext.current
    var editingId by remember { mutableStateOf("") }
    var mediaType by remember { mutableStateOf("AUDIO") }
    var title by remember { mutableStateOf("") }
    var speaker by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Prophet Stories") }
    var mediaUrl by remember { mutableStateOf("") }
    var coverUrl by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var durationLabel by remember { mutableStateOf("") }

    val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            try {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
            }
            mediaUrl = it.toString()
        }
    }

    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            try {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
            }
            coverUrl = it.toString()
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "stories_studio_form") {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Stories & Talks Studio", style = MaterialTheme.typography.titleLarge, color = SakinahTeal)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("AUDIO", "VIDEO").forEach { type ->
                        FilterChip(
                            selected = mediaType == type,
                            onClick = { mediaType = type },
                            label = { Text("$type Episode") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SakinahGold.copy(alpha = 0.22f),
                                selectedLabelColor = SakinahGold
                            )
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                AdminTextField(title, { title = it }, "Episode Title")
                Spacer(Modifier.height(8.dp))
                AdminTextField(speaker, { speaker = it }, "Host / Speaker Name")
                Spacer(Modifier.height(8.dp))
                AdminTextField(category, { category = it }, "Category (e.g. Prophet Stories, Reflections)")
                Spacer(Modifier.height(8.dp))
                AdminTextField(durationLabel, { durationLabel = it }, "Duration Label (e.g. 14 min)")
                Spacer(Modifier.height(8.dp))
                AdminTextField(description, { description = it }, "Description", singleLine = false)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdminTextField(mediaUrl, { mediaUrl = it }, "$mediaType Media URL or File", modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = {
                        mediaPicker.launch(arrayOf(if (mediaType == "VIDEO") "video/*" else "audio/*"))
                    }) {
                        Icon(
                            if (mediaType == "VIDEO") Icons.Rounded.VideoFile else Icons.Rounded.AudioFile,
                            contentDescription = "Pick Media",
                            tint = SakinahGold
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdminTextField(coverUrl, { coverUrl = it }, "Cover Image URL or Picked Photo", modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = {
                        coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = "Pick Cover", tint = SakinahGold)
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            if (title.isBlank() || speaker.isBlank() || mediaUrl.isBlank()) return@OutlinedButton
                            val ep = StoryEpisode(
                                id = editingId,
                                title = title,
                                speaker = speaker,
                                category = category,
                                mediaType = mediaType,
                                mediaUrl = mediaUrl,
                                coverUrl = coverUrl.takeIf { it.isNotBlank() },
                                description = description,
                                durationLabel = durationLabel.takeIf { it.isNotBlank() },
                                published = false
                            )
                            onSaveStoryEpisode(ep) { ok ->
                                if (ok) {
                                    editingId = ""; title = ""; speaker = ""; mediaUrl = ""; coverUrl = ""; description = ""; durationLabel = ""
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Save Draft", color = TextPrimary)
                    }

                    Button(
                        onClick = {
                            if (title.isBlank() || speaker.isBlank() || mediaUrl.isBlank()) return@Button
                            val ep = StoryEpisode(
                                id = editingId,
                                title = title,
                                speaker = speaker,
                                category = category,
                                mediaType = mediaType,
                                mediaUrl = mediaUrl,
                                coverUrl = coverUrl.takeIf { it.isNotBlank() },
                                description = description,
                                durationLabel = durationLabel.takeIf { it.isNotBlank() },
                                published = true
                            )
                            onSaveStoryEpisode(ep) { ok ->
                                if (ok) {
                                    editingId = ""; title = ""; speaker = ""; mediaUrl = ""; coverUrl = ""; description = ""; durationLabel = ""
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SakinahTeal, contentColor = ObsidianVoid),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Publish")
                    }
                }
            }
        }

        items(stories, key = { it.id }) { ep ->
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (ep.published) SakinahTeal.copy(alpha = 0.2f) else SakinahGold.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = if (ep.published) "PUBLISHED" else "DRAFT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (ep.published) SakinahTeal else SakinahGold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Text(ep.mediaType, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(ep.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(ep.speaker, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                    IconButton(onClick = {
                        editingId = ep.id
                        mediaType = ep.mediaType
                        title = ep.title
                        speaker = ep.speaker
                        category = ep.category
                        mediaUrl = ep.mediaUrl
                        coverUrl = ep.coverUrl.orEmpty()
                        description = ep.description
                        durationLabel = ep.durationLabel.orEmpty()
                    }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit Episode", tint = SakinahGold)
                    }
                    IconButton(onClick = { onDeleteStoryEpisode(ep.id) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete Episode", tint = SakinahRose)
                    }
                }
            }
        }
    }
}

@Composable
private fun BroadcastsManagerTab(
    broadcasts: List<Broadcast>,
    onPublishBroadcast: (String, String, (Boolean) -> Unit) -> Unit,
    onDeleteBroadcast: (Broadcast) -> Unit,
    bottomContentPadding: Dp
) {
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var pendingDeleteBroadcast by remember { mutableStateOf<Broadcast?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "broadcast_form") {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Campaign, contentDescription = null, tint = SakinahGold)
                    Text("One-Time Broadcast Notifications", style = MaterialTheme.typography.titleLarge, color = SakinahGold)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Each announcement is shown once per listener and tracked by unique ID so it never repeats on reload.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(10.dp))
                AdminTextField(title, { title = it }, "Announcement Title")
                Spacer(Modifier.height(8.dp))
                AdminTextField(message, { message = it }, "Broadcast Message", singleLine = false)
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        if (title.isBlank() || message.isBlank()) return@Button
                        onPublishBroadcast(title, message) { ok ->
                            if (ok) { title = ""; message = "" }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SakinahGold, contentColor = ObsidianVoid),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Publish One-Time Broadcast")
                }
            }
        }

        items(broadcasts, key = { it.id }) { b ->
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(b.title, style = MaterialTheme.typography.titleMedium, color = SakinahGold)
                        Spacer(Modifier.height(2.dp))
                        Text(b.message, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    }
                    IconButton(
                        onClick = { pendingDeleteBroadcast = b },
                        modifier = Modifier.testTag("admin_delete_broadcast_${b.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Delete Broadcast",
                            tint = SakinahRose
                        )
                    }
                }
            }
        }
    }

    pendingDeleteBroadcast?.let { target ->
        AdminDeleteConfirmDialog(
            itemTitle = target.title,
            itemCategory = "Broadcast",
            onConfirm = {
                onDeleteBroadcast(target)
                pendingDeleteBroadcast = null
            },
            onDismiss = { pendingDeleteBroadcast = null }
        )
    }
}

@Composable
internal fun AdminDeleteConfirmDialog(
    itemTitle: String,
    itemCategory: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF161A22),
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        shape = RoundedCornerShape(22.dp),
        icon = {
            Icon(
                imageVector = Icons.Rounded.Delete,
                contentDescription = null,
                tint = SakinahRose,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = "Confirm Delete?",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary
            )
        },
        text = {
            Text(
                text = "Permanently delete this $itemCategory (\"$itemTitle\")? This removes it immediately from the app and cloud database.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SakinahRose,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("admin_confirm_delete_button")
            ) {
                Text("Delete", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("admin_cancel_delete_button")
            ) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
private fun VersionsAndBackupTab(
    reciterCount: Int,
    manualCount: Int,
    storyCount: Int,
    onBuildBackupJson: () -> String,
    onShowMessage: (String) -> Unit,
    bottomContentPadding: Dp
) {
    val context = LocalContext.current

    val saveBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let {
            try {
                val json = onBuildBackupJson()
                context.contentResolver.openOutputStream(it)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
                onShowMessage("Exported Sakinah v${FirebaseConfig.APP_VERSION} backup JSON.")
            } catch (e: Exception) {
                onShowMessage("Export failed: ${e.localizedMessage}")
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "version_summary") {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Versions & Database Backup", style = MaterialTheme.typography.titleLarge, color = SakinahTeal)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Current Release: v${FirebaseConfig.APP_VERSION}\nDatabase Snapshot: $reciterCount Reciters • $manualCount Studio Surahs • $storyCount Stories",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            saveBackupLauncher.launch("sakinah-backup-v${FirebaseConfig.APP_VERSION}.json")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SakinahTeal, contentColor = ObsidianVoid),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save JSON")
                    }

                    OutlinedButton(
                        onClick = {
                            val json = onBuildBackupJson()
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "application/json"
                                putExtra(Intent.EXTRA_SUBJECT, "Sakinah v${FirebaseConfig.APP_VERSION} Backup")
                                putExtra(Intent.EXTRA_TEXT, json)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Export Sakinah Backup JSON"))
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, tint = SakinahGold, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share JSON", color = TextPrimary)
                    }
                }
            }
        }

        item(key = "changelog_card") {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Release History (releases/CHANGELOG.md)", style = MaterialTheme.typography.titleMedium, color = SakinahGold)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "• v1.1.0 (2026-12-13): MP3Quran.net 14-reciter catalog, dynamic Surah counts, continuous queue, simultaneous AudioTrack ambient mixer, muted looping backgrounds, Stories & Talks studio, one-time broadcasts, JSON export.\n" +
                        "• v1.0.0 (2026-12-01): Initial midnight obsidian frosted-glass foundation & custom Crescent Soundwave brand icon.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun AdminTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    singleLine: Boolean = true,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = singleLine,
        maxLines = if (singleLine) 1 else 4,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = GlassSurface,
            unfocusedContainerColor = GlassSurface,
            focusedBorderColor = SakinahTeal,
            unfocusedBorderColor = GlassBorder,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary
        ),
        modifier = modifier.fillMaxWidth()
    )
}
