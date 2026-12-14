package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.Broadcast
import com.example.data.DefaultReciters
import com.example.data.ListeningInsightsUiState
import com.example.data.ManualSurah
import com.example.data.Reciter
import com.example.data.SeriesEpisode
import com.example.data.StorySeries
import com.example.data.UserFavorite
import com.example.ui.components.GlassCard
import com.example.ui.theme.ArabicTitleStyle
import com.example.ui.theme.LocalSakinahPalette
import com.example.ui.theme.LocalSakinahStrings
import java.util.Locale

@Composable
fun HomeScreen(
    userDisplayName: String,
    reciters: List<Reciter>,
    manualSurahs: List<ManualSurah>,
    favorites: List<UserFavorite> = emptyList(),
    storySeries: List<StorySeries>,
    seriesEpisodes: List<SeriesEpisode>,
    listeningInsights: ListeningInsightsUiState = ListeningInsightsUiState(),
    activeBroadcast: Broadcast?,
    showStoriesSection: Boolean = true,
    onDismissBroadcast: (String) -> Unit,
    onOpenReciter: (Reciter) -> Unit,
    onPlayReciterNow: (Reciter) -> Unit,
    onContinueListening: () -> Unit,
    onSetDailyGoalMinutes: (Int) -> Unit = {},
    onSeeAllFavourites: () -> Unit = {},
    onSeeAllReciters: () -> Unit,
    onOpenSeries: (String) -> Unit,
    onSeeAllStories: () -> Unit,
    bottomContentPadding: androidx.compose.ui.unit.Dp
) {
    val palette = LocalSakinahPalette.current
    val strings = LocalSakinahStrings.current
    val visibleReciters = reciters.filter { it.published && !it.isUpcoming }.sortedBy { it.orderIndex }
    val favoriteReciterIds = favorites.filter { it.favType == "reciter" }.map { it.targetId }.toSet()
    val favoriteReciters = visibleReciters.filter { it.id in favoriteReciterIds }
    val visibleSeries = storySeries.filter { it.published }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = bottomContentPadding
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        if (activeBroadcast != null) {
            item(key = "broadcast_${activeBroadcast.id}") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = palette.accentSecondary.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, palette.accentSecondary.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("one_time_broadcast_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Campaign,
                            contentDescription = strings.announcement,
                            tint = palette.accentSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeBroadcast.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.accentSecondary
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = activeBroadcast.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textPrimary
                            )
                        }
                        IconButton(
                            onClick = { onDismissBroadcast(activeBroadcast.id) },
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("dismiss_broadcast_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = strings.dismiss,
                                tint = palette.textSecondary
                            )
                        }
                    }
                }
            }
        }

        // Hero Sanctuary Card
        item(key = "hero_banner") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(204.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .clickable {
                        visibleReciters.firstOrNull {
                            DefaultReciters.countDistinctAvailableSurahs(it, manualSurahs) > 0
                        }?.let(onPlayReciterNow)
                    }
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_sanctuary),
                    contentDescription = "Sakinah midnight sanctuary",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.90f),
                                    Color.Black.copy(alpha = 0.55f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "As-salamu alaykum, ${userDisplayName.substringBefore(" ")}",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.accent
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Find Stillness in\nQuran & Focus",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val firstPlayable = visibleReciters.firstOrNull {
                            DefaultReciters.countDistinctAvailableSurahs(it, manualSurahs) > 0
                        }
                        Button(
                            onClick = { firstPlayable?.let(onPlayReciterNow) },
                            enabled = firstPlayable != null,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent
                            ),
                            modifier = Modifier.testTag("home_quick_play_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.resumeSession, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // Daily Listening Tracker — "Insights" Card
        item(key = "home_insights_card") {
            ListeningInsightsCard(
                insights = listeningInsights,
                onContinueListening = onContinueListening,
                onSetDailyGoalMinutes = onSetDailyGoalMinutes
            )
        }

        // "From your favourites" — strictly visible ONLY when the user has explicitly starred at least one reciter
        if (favoriteReciters.isNotEmpty()) {
            item(key = "from_your_favourites_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_from_your_favourites_section"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "From your favourites",
                            style = MaterialTheme.typography.headlineSmall,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "${favoriteReciters.size} starred reciter${if (favoriteReciters.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                    Text(
                        text = strings.seeAll,
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.accent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onSeeAllFavourites)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("home_see_all_favourites")
                    )
                }
            }

            item(key = "from_your_favourites_row") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(favoriteReciters, key = { "fav_reciter_${it.id}" }) { reciter ->
                        val count = DefaultReciters.countDistinctAvailableSurahs(reciter, manualSurahs)
                        GlassCard(
                            modifier = Modifier
                                .width(176.dp)
                                .testTag("home_fav_reciter_card_${reciter.id}"),
                            onClick = { onOpenReciter(reciter) },
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            ReciterAvatar(photoUrl = reciter.photoUrl, name = reciter.name, size = 54.dp)
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = reciter.arabicName,
                                style = ArabicTitleStyle,
                                color = palette.accentSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = reciter.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "$count ${strings.surahCountSuffix} • ${reciter.country}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Featured Reciters
        item(key = "featured_reciters_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(strings.featuredReciters, style = MaterialTheme.typography.headlineSmall, color = palette.textPrimary)
                    Text(strings.curatedForReflection, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                }
                Text(
                    text = strings.seeAll,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onSeeAllReciters)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("home_see_all_reciters")
                )
            }
        }

        item(key = "featured_reciters_row") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(visibleReciters.take(8), key = { it.id }) { reciter ->
                    val count = DefaultReciters.countDistinctAvailableSurahs(reciter, manualSurahs)
                    GlassCard(
                        modifier = Modifier
                            .width(176.dp)
                            .testTag("home_reciter_card_${reciter.id}"),
                        onClick = { onOpenReciter(reciter) },
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        ReciterAvatar(photoUrl = reciter.photoUrl, name = reciter.name, size = 54.dp)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = reciter.arabicName,
                            style = ArabicTitleStyle,
                            color = palette.accentSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = reciter.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "$count ${strings.surahCountSuffix} • ${reciter.country}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (showStoriesSection) {
            item(key = "stories_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.storiesTitle, style = MaterialTheme.typography.headlineSmall, color = palette.textPrimary)
                        Text(strings.storiesSubtitle, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                    }
                    Text(
                        text = strings.seeAll,
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.accent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onSeeAllStories)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("home_see_all_stories")
                    )
                }
            }

            items(visibleSeries.take(3), key = { "home_series_${it.id}" }) { series ->
                val epCount = seriesEpisodes.count { it.seriesId == series.id && it.published }
                val epLabel = if (epCount == 1) "1 Episode" else "$epCount Episodes"
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_series_card_${series.id}"),
                    onClick = { onOpenSeries(series.id) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.accentSecondary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!series.coverUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = series.coverUrl,
                                    contentDescription = series.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = if (series.seriesType.equals("Podcast", ignoreCase = true)) {
                                        Icons.Rounded.Podcasts
                                    } else {
                                        Icons.Rounded.AutoStories
                                    },
                                    contentDescription = series.seriesType,
                                    tint = palette.accentSecondary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${series.seriesType} • $epLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accent
                            )
                            Text(
                                text = series.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = series.narrator,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Open series",
                            tint = palette.accentSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ListeningInsightsCard(
    insights: ListeningInsightsUiState,
    onContinueListening: () -> Unit,
    onSetDailyGoalMinutes: (Int) -> Unit = {}
) {
    val palette = LocalSakinahPalette.current
    val goalSeconds = insights.dailyGoalSeconds.coerceAtLeast(300L)
    val goalMinutes = (goalSeconds / 60L).toInt().coerceIn(5, 240)
    val isGoalReached = insights.todaySeconds >= goalSeconds
    val remainingSeconds = (goalSeconds - insights.todaySeconds).coerceAtLeast(0L)
    val remainingMinutes = ((remainingSeconds + 59L) / 60L).toInt()

    var showGoalSelector by remember { mutableStateOf(false) }
    var customMinutesInput by remember(goalMinutes) { mutableStateOf(goalMinutes.toString()) }
    var customInputError by remember { mutableStateOf<String?>(null) }

    val rawProgress = (insights.todaySeconds.toFloat() / goalSeconds.toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 550),
        label = "insights_arc_progress"
    )
    val arcStartColor = if (palette.isSmokedGlass) Color(0xFFF5F5F7) else palette.accent
    val arcEndColor = if (palette.isSmokedGlass) Color(0xFFB8B8BE) else palette.accentSecondary
    val arcTrackColor = palette.textPrimary.copy(alpha = 0.12f)
    val presetMinutes = remember { listOf(10, 15, 20, 30, 45, 60) }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_insights_card"),
        contentPadding = PaddingValues(18.dp)
    ) {
        // Header Row with clickable Daily Goal / Edit Goal pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Insights",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary
            )
            Surface(
                shape = CircleShape,
                color = if (showGoalSelector) palette.accent.copy(alpha = 0.22f) else palette.textPrimary.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, if (showGoalSelector) palette.accent else palette.glassBorder),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(CircleShape)
                    .clickable {
                        customMinutesInput = goalMinutes.toString()
                        customInputError = null
                        showGoalSelector = !showGoalSelector
                    }
                    .testTag("insights_edit_goal_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "$goalMinutes min goal",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (showGoalSelector) palette.textPrimary else palette.textSecondary
                    )
                    Icon(
                        imageVector = if (showGoalSelector) Icons.Rounded.Close else Icons.Rounded.Edit,
                        contentDescription = if (showGoalSelector) "Close goal selector" else "Edit daily goal",
                        tint = if (showGoalSelector) palette.accent else palette.textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        // Compact Inline Daily Goal Selector
        AnimatedVisibility(
            visible = showGoalSelector,
            enter = expandVertically(tween(220)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.textPrimary.copy(alpha = 0.05f))
                    .border(1.dp, palette.glassBorder, RoundedCornerShape(16.dp))
                    .padding(12.dp)
                    .testTag("insights_goal_selector_panel"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Daily Listening Goal",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = "5–240 min",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }

                // Quick preset pills (2 rows of 3)
                presetMinutes.chunked(3).forEach { rowPresets ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowPresets.forEach { mins ->
                            val selected = mins == goalMinutes
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) palette.accent else palette.textPrimary.copy(alpha = 0.07f),
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (selected) palette.accent else palette.glassBorder
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onSetDailyGoalMinutes(mins)
                                        customMinutesInput = mins.toString()
                                        customInputError = null
                                        showGoalSelector = false
                                    }
                                    .testTag("insights_goal_preset_$mins")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "$mins min",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (selected) palette.onAccent else palette.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                // Custom minute input + Save button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customMinutesInput,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(3)
                            customMinutesInput = digits
                            customInputError = null
                        },
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = "Custom min",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        },
                        suffix = {
                            Text(
                                text = "min",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.accent,
                            unfocusedBorderColor = palette.glassBorder,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary,
                            cursorColor = palette.accent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("insights_goal_custom_input")
                    )
                    Button(
                        onClick = {
                            val parsed = customMinutesInput.trim().toIntOrNull()
                            if (parsed == null || parsed !in 5..240) {
                                customInputError = "Enter 5 to 240 minutes"
                            } else {
                                onSetDailyGoalMinutes(parsed)
                                customInputError = null
                                showGoalSelector = false
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("insights_goal_custom_save")
                    ) {
                        Text(
                            text = "Save",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
                if (customInputError != null) {
                    Text(
                        text = customInputError.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFFF7A7A)
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Top 3 Metrics: Streak | This week | Record
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            InsightsMetricCell(
                label = "Streak",
                value = "${insights.currentStreakDays} ${if (insights.currentStreakDays == 1) "day" else "days"}",
                modifier = Modifier
                    .weight(1f)
                    .testTag("insights_metric_streak")
            )
            InsightsMetricCell(
                label = "This week",
                value = formatCompactDuration(insights.thisWeekSeconds),
                modifier = Modifier
                    .weight(1f)
                    .testTag("insights_metric_week")
            )
            InsightsMetricCell(
                label = "Record",
                value = "${insights.recordStreakDays} ${if (insights.recordStreakDays == 1) "day" else "days"}",
                modifier = Modifier
                    .weight(1f)
                    .testTag("insights_metric_record")
            )
        }

        Spacer(Modifier.height(18.dp))

        // 180-degree Semi-Circular Progress Arc + Today's Listening Timer
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .testTag("insights_progress_arc"),
            contentAlignment = Alignment.BottomCenter
        ) {
            Canvas(
                modifier = Modifier
                    .width(236.dp)
                    .height(132.dp)
            ) {
                val strokeWidthPx = 14.dp.toPx()
                val arcDiameter = minOf(size.width - strokeWidthPx, (size.height - strokeWidthPx * 0.5f) * 2f)
                val topLeftX = (size.width - arcDiameter) / 2f
                val topLeftY = strokeWidthPx / 2f
                val arcSize = Size(arcDiameter, arcDiameter)

                drawArc(
                    color = arcTrackColor,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(topLeftX, topLeftY),
                    size = arcSize,
                    style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round)
                )

                val sweep = (animatedProgress * 180f).coerceIn(0f, 180f)
                if (sweep > 0.5f) {
                    drawArc(
                        brush = Brush.horizontalGradient(listOf(arcStartColor, arcEndColor)),
                        startAngle = 180f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(topLeftX, topLeftY),
                        size = arcSize,
                        style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round)
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                Text(
                    text = formatTodayTimer(insights.todaySeconds),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = palette.textPrimary,
                    modifier = Modifier.testTag("insights_today_timer")
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Today's listening",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            customMinutesInput = goalMinutes.toString()
                            customInputError = null
                            showGoalSelector = !showGoalSelector
                        }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .testTag("insights_goal_status_label")
                ) {
                    if (isGoalReached) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Daily goal completed",
                            tint = palette.accent,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = if (isGoalReached) {
                            "Daily goal reached ($goalMinutes min)"
                        } else {
                            "${remainingMinutes}m left of ${goalMinutes}m goal"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isGoalReached) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (isGoalReached) palette.accent else palette.textSecondary
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Mon–Sun Weekly Status Circles
        val daysToRender = if (insights.weekDays.size == 7) {
            insights.weekDays
        } else {
            listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").map {
                com.example.data.WeekdayListeningStatus(shortLabel = it, dateKey = it)
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("insights_weekly_circles"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            daysToRender.forEach { day ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val circleFill = when {
                        day.hasListened -> palette.accent
                        day.isToday -> palette.textPrimary.copy(alpha = 0.08f)
                        else -> Color.Transparent
                    }
                    val circleBorder = when {
                        day.hasListened -> palette.accent
                        day.isToday -> palette.accent.copy(alpha = 0.85f)
                        else -> palette.glassBorder
                    }
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(circleFill)
                            .border(
                                width = if (day.isToday && !day.hasListened) 1.5.dp else 1.dp,
                                color = circleBorder,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            day.hasListened -> {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "${day.shortLabel} completed",
                                    tint = palette.onAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            day.isToday -> {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(palette.accent)
                                )
                            }
                        }
                    }
                    Text(
                        text = day.shortLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Normal
                        ),
                        color = if (day.isToday || day.hasListened) palette.textPrimary else palette.textSecondary
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        // Continue Listening CTA
        Button(
            onClick = onContinueListening,
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.accent,
                contentColor = palette.onAccent
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("home_insights_continue_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Continue listening",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
            )
        }
    }
}

@Composable
private fun InsightsMetricCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalSakinahPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(palette.textPrimary.copy(alpha = 0.05f))
            .border(1.dp, palette.glassBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun formatTodayTimer(totalSeconds: Long): String {
    val clamped = totalSeconds.coerceAtLeast(0L)
    val hours = clamped / 3600L
    val mins = (clamped % 3600L) / 60L
    val secs = clamped % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%dh %02dm", hours, mins)
    } else {
        String.format(Locale.US, "%dm %02ds", mins, secs)
    }
}

private fun formatCompactDuration(totalSeconds: Long): String {
    val clamped = totalSeconds.coerceAtLeast(0L)
    val hours = clamped / 3600L
    val mins = (clamped % 3600L) / 60L
    return when {
        hours > 0L -> "${hours}h ${mins}m"
        mins > 0L -> "${mins}m"
        clamped > 0L -> "${clamped}s"
        else -> "0m"
    }
}

@Composable
fun ReciterAvatar(
    photoUrl: String?,
    name: String,
    size: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    val palette = LocalSakinahPalette.current
    val initials = name.split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifEmpty { "Q" }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(palette.accent.copy(alpha = 0.28f), palette.accentSecondary.copy(alpha = 0.25f)))),
        contentAlignment = Alignment.Center
    ) {
        if (!photoUrl.isNullOrBlank()) {
            AsyncImage(
                model = photoUrl,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = initials,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
        }
    }
}

