package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.example.data.DefaultReciters
import com.example.data.ManualSurah
import com.example.data.Reciter
import com.example.data.SurahInfo
import com.example.data.UserFavorite
import com.example.ui.screens.ReciterAvatar
import com.example.ui.theme.LocalSakinahPalette
import com.example.ui.theme.LocalSakinahStrings
import com.example.ui.theme.SakinahGold

@Composable
fun ClickableReciterButton(
    reciterName: String,
    textColor: Color,
    fontSize: TextUnit = 12.sp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    chevronSizeDp: Int = 14
) {
    val palette = LocalSakinahPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    // Tiny, completely borderless & background-free inline clickable reciter text
    Row(
        modifier = modifier
            .zIndex(20f)
            .clip(RoundedCornerShape(6.dp))
            .background(Color.Transparent)
            .hoverable(interactionSource = interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(bounded = true, color = palette.accent),
                onClick = onClick
            )
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = reciterName,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = fontSize,
                fontWeight = FontWeight.Medium
            ),
            color = if (isHovered) palette.accent else textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        Icon(
            imageVector = Icons.Rounded.KeyboardArrowDown,
            contentDescription = "Select reciter",
            tint = if (isHovered) palette.accent else textColor.copy(alpha = 0.8f),
            modifier = Modifier.size(chevronSizeDp.dp)
        )
    }
}

@Composable
fun QuickReciterSwitcherDialog(
    reciters: List<Reciter>,
    manualSurahs: List<ManualSurah>,
    isAdmin: Boolean,
    activeReciterId: String,
    currentSurah: SurahInfo,
    onSelectReciter: (Reciter) -> Unit,
    onDismiss: () -> Unit,
    favorites: List<UserFavorite> = emptyList(),
    onToggleFavoriteReciter: (Reciter) -> Unit = {}
) {
    val palette = LocalSakinahPalette.current
    val strings = LocalSakinahStrings.current
    val favoriteReciterIds = remember(favorites) {
        favorites.filter { it.favType == "reciter" }.map { it.targetId }.toSet()
    }
    val visibleReciters = remember(reciters, isAdmin) {
        reciters.filter { (it.published || isAdmin) && !it.isUpcoming }.sortedBy { it.orderIndex }
    }
    var searchQuery by remember { mutableStateOf("") }
    val filteredReciters = remember(visibleReciters, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            visibleReciters
        } else {
            visibleReciters.filter { reciter ->
                reciter.name.contains(q, ignoreCase = true) ||
                    reciter.arabicName.contains(q, ignoreCase = true) ||
                    reciter.country.contains(q, ignoreCase = true)
            }
        }
    }

    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val backdropAlpha by animateFloatAsState(
        targetValue = if (entered) 0.64f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "reciter_modal_backdrop"
    )
    val sheetProgress by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 280, easing = SakinahFluidEasing),
        label = "reciter_modal_sheet"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = backdropAlpha))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .padding(horizontal = 18.dp, vertical = 28.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = palette.glassSurfaceElevated.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, palette.glassBorderAccent),
                tonalElevation = 12.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .heightIn(max = 560.dp)
                    .graphicsLayer {
                        alpha = sheetProgress
                        translationY = (1f - sheetProgress) * 56f
                        val scale = 0.96f + (0.04f * sheetProgress)
                        scaleX = scale
                        scaleY = scale
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .testTag("quick_reciter_switcher_modal")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.selectReciterTitle,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = palette.textPrimary
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "${currentSurah.number}. ${currentSurah.englishName} • ${strings.selectReciterSubtitle}",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("quick_reciter_switcher_close")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = strings.closeLabel,
                                tint = palette.textSecondary
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Pinned real-time Search Bar (English name, Arabic name, or country)
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = "Search reciter...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search reciters",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier
                                        .size(40.dp)
                                        .testTag("quick_reciter_search_clear")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear search",
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        } else null,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.accent,
                            unfocusedBorderColor = palette.glassBorder,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary,
                            cursorColor = palette.accent,
                            focusedContainerColor = palette.textPrimary.copy(alpha = 0.05f),
                            unfocusedContainerColor = palette.textPrimary.copy(alpha = 0.04f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_reciter_search_input")
                    )

                    Spacer(Modifier.height(10.dp))

                    if (filteredReciters.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No reciters match \"${searchQuery.trim()}\"",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary,
                                modifier = Modifier.testTag("quick_reciter_empty_search")
                            )
                        }
                    } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredReciters, key = { it.id }) { reciter ->
                            val isActive = reciter.id == activeReciterId
                            val playableTracks = remember(reciter, manualSurahs) {
                                DefaultReciters.resolvePlayableTracks(reciter, manualSurahs)
                            }
                            val hasCurrentSurah = remember(playableTracks, currentSurah.number) {
                                playableTracks.any { it.surahInfo.number == currentSurah.number }
                            }
                            val interactionSource = remember { MutableInteractionSource() }
                            val isHovered by interactionSource.collectIsHoveredAsState()

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = when {
                                    isActive -> palette.accent.copy(alpha = 0.18f)
                                    isHovered -> palette.textPrimary.copy(alpha = 0.08f)
                                    else -> palette.textPrimary.copy(alpha = 0.04f)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    when {
                                        isActive -> palette.accent.copy(alpha = 0.65f)
                                        isHovered -> palette.textPrimary.copy(alpha = 0.25f)
                                        else -> palette.glassBorder
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .hoverable(interactionSource)
                                    .clickable(
                                        interactionSource = interactionSource,
                                        indication = androidx.compose.material3.ripple(color = palette.accent)
                                    ) {
                                        onSelectReciter(reciter)
                                    }
                                    .testTag("quick_reciter_option_${reciter.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ReciterAvatar(
                                        photoUrl = reciter.photoUrl,
                                        name = reciter.name,
                                        size = 44.dp
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = reciter.name,
                                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                                            color = if (isActive) palette.accent else palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (reciter.arabicName.isNotBlank()) {
                                                Text(
                                                    text = reciter.arabicName,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = palette.accentSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                            }
                                            Text(
                                                text = when {
                                                    hasCurrentSurah -> "${playableTracks.size} ${strings.surahCountSuffix}"
                                                    playableTracks.isNotEmpty() -> "${playableTracks.size} ${strings.surahCountSuffix} • Plays ${playableTracks.first().surahInfo.englishName}"
                                                    else -> "0 ${strings.surahCountSuffix}"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    val isReciterFav = reciter.id in favoriteReciterIds
                                    IconButton(
                                        onClick = { onToggleFavoriteReciter(reciter) },
                                        modifier = Modifier
                                            .size(40.dp)
                                            .testTag("quick_reciter_star_${reciter.id}")
                                    ) {
                                        Icon(
                                            imageVector = if (isReciterFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                            contentDescription = if (isReciterFav) "Remove from favourites" else "Add to favourites",
                                            tint = if (isReciterFav) SakinahGold else palette.textSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    if (isActive) {
                                        Spacer(Modifier.width(4.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(palette.accent.copy(alpha = 0.22f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Active reciter",
                                                tint = palette.accent,
                                                modifier = Modifier.size(16.dp)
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
        }
    }
}
