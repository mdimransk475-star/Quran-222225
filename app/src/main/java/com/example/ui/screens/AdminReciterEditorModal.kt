package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.CountryCatalog
import com.example.data.Reciter
import com.example.data.SurahCatalog
import com.example.ui.components.SakinahFluidEasing
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.LocalSakinahPalette
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SakinahGold
import com.example.ui.theme.SakinahTeal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

/**
 * Rounded-square reciter portrait thumbnail for Admin Portal rows and live modal preview.
 * Displays a distinct dashed "No Photo" placeholder box when the photo URL is missing or fails to load.
 */
@Composable
fun AdminReciterThumbnail(
    photoUrl: String?,
    contentDescription: String,
    size: Dp = 48.dp,
    modifier: Modifier = Modifier
) {
    val cleanUrl = photoUrl?.trim().orEmpty()
    var loadFailed by remember(cleanUrl) { mutableStateOf(false) }
    val showPlaceholder = cleanUrl.isBlank() || loadFailed
    val cornerRadiusDp = 12.dp
    val shape = RoundedCornerShape(cornerRadiusDp)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.05f)),
        contentAlignment = Alignment.Center
    ) {
        if (!showPlaceholder) {
            AsyncImage(
                model = cleanUrl,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                onError = { loadFailed = true },
                modifier = Modifier.fillMaxSize()
            )
            // Subtle crisp border on loaded portrait
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .background(Color.Transparent)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.16f),
                        cornerRadius = CornerRadius(cornerRadiusDp.toPx(), cornerRadiusDp.toPx()),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
            }
        } else {
            // Distinct dashed placeholder box so admin immediately spots missing/broken photos
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 1.3.dp.toPx()
                val inset = strokeWidth / 2f
                drawRoundRect(
                    color = SakinahGold.copy(alpha = 0.55f),
                    topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                    size = androidx.compose.ui.geometry.Size(
                        width = this.size.width - strokeWidth,
                        height = this.size.height - strokeWidth
                    ),
                    cornerRadius = CornerRadius(cornerRadiusDp.toPx(), cornerRadiusDp.toPx()),
                    style = Stroke(
                        width = strokeWidth,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(2.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhotoCamera,
                    contentDescription = "No Photo",
                    tint = SakinahGold.copy(alpha = 0.85f),
                    modifier = Modifier.size((size.value * 0.34f).dp.coerceIn(14.dp, 22.dp))
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    text = "No Photo",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = if (size >= 54.dp) 9.sp else 8.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 9.sp
                    ),
                    color = SakinahGold.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Dedicated centered Edit / Add Reciter modal popup with smooth GPU fade+scale animation,
 * live photo preview, Auto-Detect from Server scanner, and Back button dismissal.
 */
@Composable
fun AdminReciterEditorModal(
    initialReciter: Reciter?,
    defaultOrderIndex: Int,
    onAutoDetectSurahs: suspend (String) -> Result<List<Long>>,
    onSaveReciter: (Reciter, (Boolean) -> Unit) -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalSakinahPalette.current
    val scope = rememberCoroutineScope()
    val isEditMode = initialReciter != null && initialReciter.id.isNotBlank()

    var name by remember(initialReciter) { mutableStateOf(initialReciter?.name.orEmpty()) }
    var arabicName by remember(initialReciter) { mutableStateOf(initialReciter?.arabicName.orEmpty()) }
    var country by remember(initialReciter) { mutableStateOf(initialReciter?.country.orEmpty()) }
    var bio by remember(initialReciter) { mutableStateOf(initialReciter?.bio.orEmpty()) }
    var photoUrl by remember(initialReciter) { mutableStateOf(initialReciter?.photoUrl.orEmpty()) }
    var serverBaseUrl by remember(initialReciter) { mutableStateOf(initialReciter?.serverBaseUrl.orEmpty()) }
    var reciterStatus by remember(initialReciter) {
        mutableStateOf(initialReciter?.normalizedStatus ?: Reciter.RECITER_STATUS_STANDARD)
    }
    var upcomingNote by remember(initialReciter) { mutableStateOf(initialReciter?.upcomingNote.orEmpty()) }
    var surahRangeText by remember(initialReciter) {
        mutableStateOf(
            if (initialReciter == null) {
                "1-114"
            } else if (initialReciter.isUpcoming) {
                ""
            } else {
                SurahCatalog.formatSurahListSummary(initialReciter.availableSurahs)
            }
        )
    }
    var isAutoDetecting by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            try {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
            }
            photoUrl = it.toString()
        }
    }

    val statusOptions = remember {
        listOf(
            Reciter.RECITER_STATUS_STANDARD to "Standard",
            Reciter.RECITER_STATUS_NEW to "New Reciter",
            Reciter.RECITER_STATUS_UPCOMING to "Upcoming"
        )
    }

    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val backdropAlpha by animateFloatAsState(
        targetValue = if (entered) 0.72f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "edit_reciter_modal_backdrop"
    )
    val modalProgress by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 260, easing = SakinahFluidEasing),
        label = "edit_reciter_modal_card"
    )

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !isSaving,
            dismissOnClickOutside = !isSaving
        )
    ) {
        BackHandler(enabled = !isSaving) {
            onDismiss()
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = backdropAlpha))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = !isSaving,
                    onClick = onDismiss
                )
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 22.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = palette.glassSurfaceElevated.copy(alpha = 0.97f),
                border = BorderStroke(1.dp, palette.glassBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .heightIn(max = 760.dp)
                    .graphicsLayer {
                        alpha = modalProgress
                        val scale = 0.94f + (0.06f * modalProgress)
                        scaleX = scale
                        scaleY = scale
                        translationY = (1f - modalProgress) * 32f
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .testTag("admin_edit_reciter_modal")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Modal Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isEditMode) "Edit Reciter" else "Add New Reciter",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = SakinahTeal
                            )
                            Text(
                                text = if (isEditMode) {
                                    "Update profile, portrait photo, status, or server Surahs"
                                } else {
                                    "Add a new reciter to the Sakinah catalog"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        IconButton(
                            onClick = { if (!isSaving) onDismiss() },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.07f))
                                .testTag("admin_edit_reciter_close")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = TextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = GlassBorder)

                    // Scrollable Form Body
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Live Photo Preview + Photo URL / Picker Row right at the top for instant visual check
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            AdminReciterThumbnail(
                                photoUrl = photoUrl,
                                contentDescription = name.ifBlank { "Reciter Photo Preview" },
                                size = 60.dp,
                                modifier = Modifier.testTag("admin_modal_photo_preview")
                            )
                            ModalAdminTextField(
                                value = photoUrl,
                                onValueChange = { photoUrl = it },
                                label = "Photo URL / Picker URI",
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_modal_photo_url_input")
                            )
                            OutlinedButton(
                                onClick = {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, SakinahGold.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("admin_modal_pick_photo")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoLibrary,
                                    contentDescription = "Pick Photo",
                                    tint = SakinahGold
                                )
                            }
                        }

                        ModalAdminTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = "English Name (e.g., Mishary Alafasy)",
                            modifier = Modifier.testTag("admin_modal_name_input")
                        )
                        ModalAdminTextField(
                            value = arabicName,
                            onValueChange = { arabicName = it },
                            label = "Arabic Name (e.g., مشاري العفاسي)",
                            modifier = Modifier.testTag("admin_modal_arabic_name_input")
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ModalAdminTextField(
                                value = country,
                                onValueChange = { country = it },
                                label = "Country (e.g., Kuwait, Saudi Arabia, Egypt)",
                                modifier = Modifier.testTag("admin_modal_country_input")
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.testTag("admin_country_quick_chips")
                            ) {
                                items(CountryCatalog.quickPickCountries, key = { it }) { quickCountry ->
                                    val isSelected = country.trim().equals(quickCountry, ignoreCase = true)
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { country = quickCountry },
                                        label = {
                                            Text(
                                                text = CountryCatalog.formatWithFlag(quickCountry),
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = SakinahTeal.copy(alpha = 0.22f),
                                            selectedLabelColor = SakinahTeal,
                                            containerColor = GlassSurface,
                                            labelColor = TextSecondary
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = isSelected,
                                            borderColor = GlassBorder,
                                            selectedBorderColor = SakinahTeal.copy(alpha = 0.6f)
                                        )
                                    )
                                }
                            }
                        }

                        // Reciter Tag / Status Selector
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Reciter Status", style = MaterialTheme.typography.labelLarge, color = SakinahGold)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_reciter_status_selector"),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                statusOptions.forEach { (statusCode, statusLabel) ->
                                    val selected = reciterStatus == statusCode
                                    val accent = if (statusCode == Reciter.RECITER_STATUS_UPCOMING) SakinahGold else SakinahTeal
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            reciterStatus = statusCode
                                            if (statusCode == Reciter.RECITER_STATUS_UPCOMING) {
                                                surahRangeText = ""
                                            } else if (surahRangeText.isBlank()) {
                                                surahRangeText = "1-114"
                                            }
                                        },
                                        label = { Text(statusLabel, maxLines = 1) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = accent.copy(alpha = 0.22f),
                                            selectedLabelColor = accent,
                                            containerColor = GlassSurface,
                                            labelColor = TextSecondary
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = selected,
                                            borderColor = GlassBorder,
                                            selectedBorderColor = accent.copy(alpha = 0.65f)
                                        ),
                                        modifier = Modifier.testTag("admin_status_${statusCode.lowercase()}")
                                    )
                                }
                            }

                            AnimatedVisibility(visible = reciterStatus == Reciter.RECITER_STATUS_UPCOMING) {
                                ModalAdminTextField(
                                    value = upcomingNote,
                                    onValueChange = { upcomingNote = it },
                                    label = "Upcoming Note (optional, e.g., Arriving Ramadan)"
                                )
                            }
                        }

                        ModalAdminTextField(
                            value = serverBaseUrl,
                            onValueChange = { serverBaseUrl = it },
                            label = if (reciterStatus == Reciter.RECITER_STATUS_UPCOMING) {
                                "Audio Server URL (optional for Upcoming)"
                            } else {
                                "MP3Quran / Server URL (e.g. https://server11.mp3quran.net/hazza/)"
                            }
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ModalAdminTextField(
                                value = surahRangeText,
                                onValueChange = { surahRangeText = it },
                                label = "Available Surahs (e.g. 1, 18, 36, 55-114; empty = all 114)"
                            )
                            OutlinedButton(
                                onClick = {
                                    val targetUrl = serverBaseUrl.trim()
                                    if (targetUrl.isBlank()) {
                                        onShowMessage("Enter a server URL first to auto-detect Surahs.")
                                        return@OutlinedButton
                                    }
                                    if (isAutoDetecting) return@OutlinedButton
                                    scope.launch {
                                        isAutoDetecting = true
                                        try {
                                            val res = onAutoDetectSurahs(targetUrl)
                                            res.onSuccess { detected ->
                                                if (detected.isEmpty()) {
                                                    onShowMessage("No Surahs detected at that URL. Check the URL or enter Surahs manually.")
                                                } else {
                                                    surahRangeText = SurahCatalog.formatSurahListSummary(detected)
                                                    onShowMessage("Auto-detected ${detected.size} available Surahs from server!")
                                                }
                                            }.onFailure { err ->
                                                onShowMessage("Auto-detect failed: ${err.localizedMessage ?: "Network error"}")
                                            }
                                        } finally {
                                            isAutoDetecting = false
                                        }
                                    }
                                },
                                enabled = !isAutoDetecting && reciterStatus != Reciter.RECITER_STATUS_UPCOMING,
                                border = BorderStroke(1.dp, SakinahTeal.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_auto_detect_surahs_button")
                            ) {
                                if (isAutoDetecting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = SakinahTeal
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Scanning Server for Available Surahs...", color = SakinahTeal)
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoFixHigh,
                                        contentDescription = null,
                                        tint = SakinahTeal,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Auto-Detect from Server", color = SakinahTeal)
                                }
                            }
                        }

                        ModalAdminTextField(
                            value = bio,
                            onValueChange = { bio = it },
                            label = "Short Bio",
                            singleLine = false
                        )
                    }

                    HorizontalDivider(color = GlassBorder)

                    // Sticky Footer Actions
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { if (!isSaving) onDismiss() },
                            enabled = !isSaving,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, GlassBorder),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("admin_edit_reciter_cancel")
                        ) {
                            Text("Cancel", color = TextPrimary)
                        }
                        Button(
                            onClick = {
                                if (name.isBlank() || arabicName.isBlank() || country.isBlank()) {
                                    onShowMessage("Please enter English Name, Arabic Name, and Country.")
                                    return@Button
                                }
                                val surahs = when {
                                    reciterStatus == Reciter.RECITER_STATUS_UPCOMING -> emptyList()
                                    surahRangeText.isBlank() -> (1L..114L).toList()
                                    else -> SurahCatalog.parseSurahRangeInput(surahRangeText)
                                }
                                val model = Reciter(
                                    id = initialReciter?.id.orEmpty(),
                                    name = name.trim(),
                                    arabicName = arabicName.trim(),
                                    country = country.trim(),
                                    bio = bio.trim(),
                                    photoUrl = photoUrl.trim().takeIf { it.isNotBlank() },
                                    serverBaseUrl = serverBaseUrl.trim(),
                                    availableSurahs = surahs,
                                    orderIndex = initialReciter?.orderIndex ?: defaultOrderIndex.toLong(),
                                    published = initialReciter?.published ?: true,
                                    reciterStatus = reciterStatus,
                                    upcomingNote = if (reciterStatus == Reciter.RECITER_STATUS_UPCOMING) {
                                        upcomingNote.trim()
                                    } else {
                                        ""
                                    }
                                )
                                isSaving = true
                                onSaveReciter(model) { ok ->
                                    isSaving = false
                                    if (ok) {
                                        onDismiss()
                                    }
                                }
                            },
                            enabled = !isSaving,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SakinahTeal,
                                contentColor = ObsidianVoid
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("admin_save_reciter_button")
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = ObsidianVoid
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Saving...")
                            } else {
                                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isEditMode) "Update Reciter" else "Add Reciter",
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModalAdminTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    singleLine: Boolean = true,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, maxLines = 1) },
        singleLine = singleLine,
        maxLines = if (singleLine) 1 else 4,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = GlassSurface,
            unfocusedContainerColor = GlassSurface,
            focusedBorderColor = SakinahTeal,
            unfocusedBorderColor = GlassBorder,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            focusedLabelColor = SakinahTeal,
            unfocusedLabelColor = TextSecondary
        ),
        modifier = modifier.fillMaxWidth()
    )
}
