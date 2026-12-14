package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.components.pressableScale
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.CountryCatalog
import com.example.data.DefaultReciters
import com.example.data.DownloadedSurahRecord
import com.example.data.ManualSurah
import com.example.data.PlayableSurahTrack
import com.example.data.PlaybackSource
import com.example.data.PlayerUiState
import com.example.data.Reciter
import com.example.data.UserFavorite
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.LocalSakinahPalette
import com.example.ui.theme.LocalSakinahStrings
import com.example.ui.theme.SakinahGold

private val HeroBlendDark = Color(0xFF0B0B0D)

@Composable
fun ReciterProfileScreen(
    reciter: Reciter,
    manualSurahs: List<ManualSurah>,
    favorites: List<UserFavorite>,
    playerState: PlayerUiState,
    offlineDownloads: List<DownloadedSurahRecord>,
    downloadProgress: Map<String, Int>,
    isShuffleEnabled: Boolean = false,
    isScanningSurahs: Boolean = false,
    isAdmin: Boolean = false,
    onBack: () -> Unit,
    onPlayPrimary: () -> Unit = {},
    onToggleShuffle: () -> Unit = {},
    onPlayTrackIndex: (Int) -> Unit,
    onDownloadInApp: (PlayableSurahTrack) -> Unit,
    onDownloadAllSurahs: () -> Unit = {},
    onExportMp3ToDevice: (PlayableSurahTrack) -> Unit,
    onDeleteOfflineTrack: (String) -> Unit,
    onToggleFavoriteReciter: () -> Unit,
    onToggleFavoriteSurah: (PlayableSurahTrack) -> Unit,
    bottomContentPadding: Dp
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val palette = LocalSakinahPalette.current
    val strings = LocalSakinahStrings.current

    var searchExpanded by remember(reciter.id) { mutableStateOf(false) }
    var surahFilter by remember(reciter.id) { mutableStateOf("") }
    var bioExpanded by remember(reciter.id) { mutableStateOf(false) }

    val allTracks = remember(reciter, manualSurahs) {
        DefaultReciters.resolvePlayableTracks(reciter, manualSurahs)
    }
    val exactSurahCount = remember(reciter, manualSurahs) {
        DefaultReciters.countDistinctAvailableSurahs(reciter, manualSurahs)
    }
    val isReciterFav = favorites.any { it.favType == "reciter" && it.targetId == reciter.id }
    val activeQuranTrack = (playerState.currentSource as? PlaybackSource.QuranTrack)?.track
    val activeTrackId = activeQuranTrack?.trackId
    val isThisReciterPlaying = activeQuranTrack?.reciterId == reciter.id && playerState.isPlaying
    val downloadedTrackIds = remember(offlineDownloads) {
        offlineDownloads.map { it.trackId }.toSet()
    }

    val filteredTracks = remember(allTracks, surahFilter) {
        if (surahFilter.isBlank()) allTracks
        else allTracks.filter { track ->
            track.surahInfo.englishName.contains(surahFilter, ignoreCase = true) ||
                track.surahInfo.arabicName.contains(surahFilter, ignoreCase = true) ||
                track.surahInfo.meaning.contains(surahFilter, ignoreCase = true) ||
                track.surahInfo.number.toString() == surahFilter.trim() ||
                (track.customTitle?.contains(surahFilter, ignoreCase = true) == true)
        }
    }

    val countryWithFlag = remember(reciter.country) {
        CountryCatalog.formatWithFlag(reciter.country)
    }
    val heroBaseColor = HeroBlendDark

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(heroBaseColor),
        contentPadding = PaddingValues(bottom = bottomContentPadding)
    ) {
        // 1. Full-bleed edge-to-edge Hero Portrait Header + Floating Back & Share + Centered Identity
        item(key = "reciter_full_bleed_hero") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp)
            ) {
                if (!reciter.photoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = reciter.photoUrl,
                        contentDescription = reciter.name,
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color(0xFF23252C),
                                        Color(0xFF15161B),
                                        heroBaseColor
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        ReciterAvatar(
                            photoUrl = null,
                            name = reciter.name,
                            size = 112.dp
                        )
                    }
                }

                // Smooth vertical dark gradient over bottom half blending into #0B0B0D
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.24f),
                                0.42f to Color.Black.copy(alpha = 0.38f),
                                0.78f to heroBaseColor.copy(alpha = 0.88f),
                                1.0f to heroBaseColor
                            )
                        )
                )

                // Floating Top-Left Back & Top-Right Share circular translucent-glass buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.44f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .pressableScale(onClick = onBack)
                            .testTag("reciter_profile_back")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.44f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable {
                                val shareText = buildString {
                                    append("Listen to ${reciter.name}")
                                    if (countryWithFlag.isNotBlank()) append(" ($countryWithFlag)")
                                    append(" on Sakinah — $exactSurahCount surahs recorded.")
                                }
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, reciter.name)
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(sendIntent, "Share Reciter"))
                                }
                            }
                            .testTag("reciter_profile_share")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Share Reciter",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Centered bold white Reciter Name + Country Flag over the bottom fade
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = reciter.name,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 25.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (countryWithFlag.isNotBlank()) {
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = countryWithFlag,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = Color.White.copy(alpha = 0.78f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        // 2. Centered 3-Button Action Row: Shuffle | Crisp White Pill Play | Star Favorite
        item(key = "reciter_action_row") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left: Circular Dark-Glass Shuffle Button (48.dp)
                Surface(
                    shape = CircleShape,
                    color = if (isShuffleEnabled) Color.White.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.08f),
                    border = BorderStroke(
                        1.dp,
                        if (isShuffleEnabled) Color.White.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.14f)
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .pressableScale(enabled = allTracks.isNotEmpty(), onClick = onToggleShuffle)
                        .testTag("reciter_shuffle_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = if (isShuffleEnabled) "Shuffle On" else "Shuffle Off",
                            tint = if (isShuffleEnabled) Color.White else Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Center: Prominent Crisp White Pill Play Button
                Button(
                    onClick = onPlayPrimary,
                    enabled = allTracks.isNotEmpty(),
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = HeroBlendDark,
                        disabledContainerColor = Color.White.copy(alpha = 0.24f),
                        disabledContentColor = HeroBlendDark.copy(alpha = 0.5f)
                    ),
                    contentPadding = PaddingValues(horizontal = 30.dp, vertical = 12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("reciter_play_all_button")
                ) {
                    Icon(
                        imageVector = if (isThisReciterPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isThisReciterPlaying) "Pause" else "Play",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }

                // Right: Circular Dark-Glass Star Favorite Button (48.dp)
                Surface(
                    shape = CircleShape,
                    color = if (isReciterFav) SakinahGold.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.08f),
                    border = BorderStroke(
                        1.dp,
                        if (isReciterFav) SakinahGold.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.14f)
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .pressableScale(onClick = onToggleFavoriteReciter)
                        .testTag("reciter_favorite_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isReciterFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = if (isReciterFav) "Remove from favourite reciters" else "Star reciter",
                            tint = if (isReciterFav) SakinahGold else Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.size(23.dp)
                        )
                    }
                }
            }
        }

        // 3. Compact Expandable 2-Line Bio
        if (reciter.bio.isNotBlank()) {
            item(key = "reciter_expandable_bio") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .animateContentSize()
                ) {
                    Text(
                        text = reciter.bio,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp
                        ),
                        color = Color.White.copy(alpha = 0.60f),
                        maxLines = if (bioExpanded) Int.MAX_VALUE else 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (reciter.bio.length > 85) {
                        Text(
                            text = if (bioExpanded) "Less" else "More",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = Color.White.copy(alpha = 0.88f),
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { bioExpanded = !bioExpanded }
                                .padding(vertical = 2.dp, horizontal = 2.dp)
                                .testTag("reciter_bio_more_toggle")
                        )
                    }
                }
            }
        }

        // Section Header: "114 surahs recorded" + Download All + Compact Search Toggle
        item(key = "reciter_surahs_section_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, top = 18.dp, bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "$exactSurahCount ${if (exactSurahCount == 1) "surah" else "surahs"} recorded",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White,
                            modifier = Modifier.testTag("reciter_surah_count_header")
                        )
                        AnimatedVisibility(visible = isScanningSurahs) {
                            Row(
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .testTag("reciter_checking_surahs_indicator"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(12.dp),
                                    strokeWidth = 1.6.dp,
                                    color = palette.accent
                                )
                                Text(
                                    text = "Checking available surahs...",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                                    color = Color.White.copy(alpha = 0.65f)
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (allTracks.isNotEmpty()) {
                            IconButton(
                                onClick = onDownloadAllSurahs,
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("reciter_download_all_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudDownload,
                                    contentDescription = "Download All Surahs",
                                    tint = Color.White.copy(alpha = 0.80f),
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    searchExpanded = !searchExpanded
                                    if (!searchExpanded) surahFilter = ""
                                },
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("reciter_search_toggle_button")
                            ) {
                                Icon(
                                    imageVector = if (searchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                                    contentDescription = if (searchExpanded) "Close search" else "Search Surahs",
                                    tint = Color.White.copy(alpha = 0.80f),
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = searchExpanded && allTracks.isNotEmpty()) {
                    OutlinedTextField(
                        value = surahFilter,
                        onValueChange = { surahFilter = it },
                        placeholder = {
                            Text(
                                text = "Search Surah by name or number...",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.45f)
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.65f),
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White.copy(alpha = 0.05f),
                            unfocusedContainerColor = Color.White.copy(alpha = 0.04f),
                            focusedBorderColor = Color.White.copy(alpha = 0.28f),
                            unfocusedBorderColor = Color.White.copy(alpha = 0.10f),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, end = 8.dp)
                            .testTag("reciter_surah_search_input")
                    )
                }
            }
        }

        // 4. Sleek Unified Surah List Card (Single Container, Clean Rows, No Row Hearts)
        if (allTracks.isEmpty()) {
            item(key = "empty_surahs") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.White.copy(alpha = 0.04f))
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(24.dp))
                        .padding(horizontal = 20.dp, vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.55f),
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "0 Playable Surahs",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "No published Surahs are available for this reciter yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.60f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else if (filteredTracks.isEmpty()) {
            item(key = "empty_search_surahs") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.White.copy(alpha = 0.04f))
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(24.dp))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No Surahs match \"$surahFilter\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.65f)
                    )
                }
            }
        } else {
            val totalFiltered = filteredTracks.size
            itemsIndexed(
                items = filteredTracks,
                key = { _, track -> "reciter_surah_${track.trackId}" }
            ) { listIdx, track ->
                val isFirst = listIdx == 0
                val isLast = listIdx == totalFiltered - 1
                val containerShape = RoundedCornerShape(
                    topStart = if (isFirst) 24.dp else 0.dp,
                    topEnd = if (isFirst) 24.dp else 0.dp,
                    bottomStart = if (isLast) 24.dp else 0.dp,
                    bottomEnd = if (isLast) 24.dp else 0.dp
                )
                val actualIndex = remember(track.trackId, allTracks) {
                    allTracks.indexOfFirst { it.trackId == track.trackId }.coerceAtLeast(0)
                }
                val isCurrent = track.trackId == activeTrackId
                val isSurahFav = favorites.any {
                    it.favType == "surah" && it.reciterId == reciter.id && it.surahNumber == track.surahInfo.number.toLong()
                }
                val isDownloaded = track.trackId in downloadedTrackIds
                val progressPct = downloadProgress[track.trackId]
                var overflowMenuOpen by remember(track.trackId) { mutableStateOf(false) }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(containerShape)
                        .background(Color.White.copy(alpha = 0.04f))
                        .padding(
                            start = 8.dp,
                            end = 8.dp,
                            top = if (isFirst) 8.dp else 0.dp,
                            bottom = if (isLast) 8.dp else 0.dp
                        )
                        .then(if (isFirst) Modifier.testTag("reciter_surah_unified_card") else Modifier)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (isCurrent) Color.White.copy(alpha = 0.08f) else Color.Transparent
                            )
                            .pressableScale { onPlayTrackIndex(actualIndex) }
                            .padding(horizontal = 10.dp, vertical = 10.dp)
                            .testTag("surah_item_${track.surahInfo.number}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                            // Left: Compact dark rounded-square number badge (40.dp)
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (isCurrent) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.06f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isCurrent && playerState.isPlaying) {
                                    Icon(
                                        imageVector = Icons.Rounded.GraphicEq,
                                        contentDescription = "Playing",
                                        tint = Color.White,
                                        modifier = Modifier.size(19.dp)
                                    )
                                } else {
                                    Text(
                                        text = "${track.surahInfo.number}",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = if (isCurrent) Color.White else Color.White.copy(alpha = 0.85f)
                                    )
                                }
                            }

                            Spacer(Modifier.width(12.dp))

                            // Middle: Bold English Surah name + inline Arabic name, muted translation underneath
                            Column(modifier = Modifier.weight(1f)) {
                                val displayName = track.customTitle ?: track.surahInfo.englishName
                                Text(
                                    text = buildAnnotatedString {
                                        withStyle(
                                            SpanStyle(
                                                color = Color.White,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 15.sp
                                            )
                                        ) {
                                            append(displayName)
                                        }
                                        if (track.surahInfo.arabicName.isNotBlank()) {
                                            append(" ")
                                            withStyle(
                                                SpanStyle(
                                                    color = Color.White.copy(alpha = 0.72f),
                                                    fontFamily = AmiriFontFamily,
                                                    fontWeight = FontWeight.Normal,
                                                    fontSize = 15.sp
                                                )
                                            ) {
                                                append("(${track.surahInfo.arabicName})")
                                            }
                                        }
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = buildString {
                                        if (track.surahInfo.meaning.isNotBlank()) {
                                            append(track.surahInfo.meaning)
                                            append(" · ")
                                        }
                                        append("${track.surahInfo.ayahCount} Ayahs")
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = Color.White.copy(alpha = 0.54f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(Modifier.width(4.dp))

                            // Right: Clean Offline Download icon (CloudDownload / Progress / CheckCircle)
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .testTag("download_surah_${track.surahInfo.number}"),
                                contentAlignment = Alignment.Center
                            ) {
                                when {
                                    progressPct != null -> {
                                        Box(contentAlignment = Alignment.Center) {
                                            CircularProgressIndicator(
                                                progress = { (progressPct / 100f).coerceIn(0.05f, 1f) },
                                                strokeWidth = 2.dp,
                                                color = Color.White,
                                                trackColor = Color.White.copy(alpha = 0.14f),
                                                modifier = Modifier.size(28.dp)
                                            )
                                            Text(
                                                text = "$progressPct%",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = Color.White
                                            )
                                        }
                                    }
                                    isDownloaded -> {
                                        IconButton(onClick = { overflowMenuOpen = true }) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = strings.downloadedBadge,
                                                tint = Color.White.copy(alpha = 0.90f),
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    else -> {
                                        IconButton(onClick = { onDownloadInApp(track) }) {
                                            Icon(
                                                imageVector = Icons.Rounded.CloudDownload,
                                                contentDescription = strings.downloadInApp,
                                                tint = Color.White.copy(alpha = 0.62f),
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Subtle three-dot (...) menu (no heart icon on individual rows)
                            Box {
                                IconButton(
                                    onClick = { overflowMenuOpen = true },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreHoriz,
                                        contentDescription = "Surah options",
                                        tint = Color.White.copy(alpha = 0.60f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = overflowMenuOpen,
                                    onDismissRequest = { overflowMenuOpen = false },
                                    containerColor = palette.glassSurfaceElevated
                                ) {
                                    DropdownMenuItem(
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (isSurahFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                                contentDescription = null,
                                                tint = if (isSurahFav) SakinahGold else palette.textPrimary
                                            )
                                        },
                                        text = {
                                            Text(
                                                text = if (isSurahFav) "Remove from Saved Surahs" else "Save Surah",
                                                color = palette.textPrimary
                                            )
                                        },
                                        onClick = {
                                            overflowMenuOpen = false
                                            onToggleFavoriteSurah(track)
                                        }
                                    )
                                    if (!isDownloaded && progressPct == null) {
                                        DropdownMenuItem(
                                            leadingIcon = {
                                                Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = palette.accent)
                                            },
                                            text = { Text(strings.downloadInApp, color = palette.textPrimary) },
                                            onClick = {
                                                overflowMenuOpen = false
                                                onDownloadInApp(track)
                                            }
                                        )
                                    }
                                    if (isAdmin) {
                                        DropdownMenuItem(
                                            leadingIcon = {
                                                Icon(Icons.Rounded.Download, contentDescription = null, tint = palette.accentSecondary)
                                            },
                                            text = { Text(strings.saveMp3ToDevice, color = palette.textPrimary) },
                                            onClick = {
                                                overflowMenuOpen = false
                                                onExportMp3ToDevice(track)
                                            }
                                        )
                                    }
                                    if (isDownloaded) {
                                        DropdownMenuItem(
                                            leadingIcon = {
                                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = palette.danger)
                                            },
                                            text = { Text(strings.removeOffline, color = palette.danger) },
                                            onClick = {
                                                overflowMenuOpen = false
                                                onDeleteOfflineTrack(track.trackId)
                                            }
                                        )
                                    }
                                }
                            }
                        }

                    if (!isLast) {
                        HorizontalDivider(
                            color = Color.White.copy(alpha = 0.05f),
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                    }
                }
            }
        }
    }
}

