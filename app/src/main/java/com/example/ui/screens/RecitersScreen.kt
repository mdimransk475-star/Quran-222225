package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.CountryCatalog
import com.example.data.DefaultReciters
import com.example.data.ManualSurah
import com.example.data.Reciter
import com.example.data.UserFavorite
import com.example.ui.components.GlassCard
import com.example.ui.components.TryRandomReciterModal
import com.example.ui.theme.ArabicTitleStyle
import com.example.ui.theme.LocalSakinahPalette
import com.example.ui.theme.LocalSakinahStrings
import com.example.ui.theme.SakinahGold

private enum class RecitersFilter(val label: String) {
    ALL("All"),
    FAVOURITES("Favourites"),
    NEW_RECITERS("New Reciters"),
    COUNTRY("Country"),
    UPCOMING("Upcoming")
}

@Composable
fun RecitersScreen(
    reciters: List<Reciter>,
    manualSurahs: List<ManualSurah>,
    favorites: List<UserFavorite>,
    onOpenReciter: (Reciter) -> Unit,
    onPlayReciter: (Reciter) -> Unit,
    onToggleFavoriteReciter: (Reciter) -> Unit,
    bottomContentPadding: Dp
) {
    val palette = LocalSakinahPalette.current
    val strings = LocalSakinahStrings.current
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(RecitersFilter.ALL) }
    var selectedCountry by remember { mutableStateOf<String?>(null) }
    var previewUpcomingReciter by remember { mutableStateOf<Reciter?>(null) }
    var showTryRandomModal by remember { mutableStateOf(false) }

    BackHandler(enabled = showTryRandomModal || previewUpcomingReciter != null || activeFilter != RecitersFilter.ALL) {
        when {
            showTryRandomModal -> showTryRandomModal = false
            previewUpcomingReciter != null -> previewUpcomingReciter = null
            else -> {
                activeFilter = RecitersFilter.ALL
                selectedCountry = null
            }
        }
    }

    val favoriteReciterIds = remember(favorites) {
        favorites.filter { it.favType == "reciter" }.map { it.targetId }.toSet()
    }

    val publishedAll = remember(reciters) {
        reciters.filter { it.published }.sortedBy { it.orderIndex }
    }

    val searchMatchedAll = remember(publishedAll, searchQuery) {
        if (searchQuery.isBlank()) publishedAll
        else publishedAll.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.arabicName.contains(searchQuery, ignoreCase = true) ||
                it.country.contains(searchQuery, ignoreCase = true)
        }
    }

    val activeReciters = remember(searchMatchedAll) {
        searchMatchedAll.filterNot { it.isUpcoming }
    }

    val upcomingReciters = remember(searchMatchedAll) {
        searchMatchedAll.filter { it.isUpcoming }
    }

    val newRecitersList = remember(activeReciters) {
        val explicitlyNew = activeReciters.filter { it.isNewReciter }
        if (explicitlyNew.isNotEmpty()) {
            explicitlyNew
        } else {
            // Fall back to most recently added reciters if none have the explicit NEW tag yet
            activeReciters
                .sortedWith(
                    compareByDescending<Reciter> { it.createdAt?.seconds ?: 0L }
                        .thenByDescending { it.orderIndex }
                )
                .take(5)
        }
    }

    val availableCountries = remember(publishedAll) {
        publishedAll
            .filterNot { it.isUpcoming }
            .map { it.country.trim() }
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { it.key to it.value }
    }

    val countryFiltered = remember(activeReciters, selectedCountry) {
        if (selectedCountry.isNullOrBlank()) activeReciters
        else activeReciters.filter { it.country.trim().equals(selectedCountry, ignoreCase = true) }
    }

    val starredFiltered = remember(searchMatchedAll, favoriteReciterIds) {
        searchMatchedAll.filter { it.id in favoriteReciterIds }
    }

    val starredActive = remember(activeReciters, favoriteReciterIds) {
        activeReciters.filter { it.id in favoriteReciterIds }
    }

    val nonStarredActive = remember(activeReciters, favoriteReciterIds) {
        activeReciters.filter { it.id !in favoriteReciterIds }
    }

    val totalStarredCount = remember(publishedAll, favoriteReciterIds) {
        publishedAll.count { it.id in favoriteReciterIds }
    }

    val totalUpcomingCount = remember(publishedAll) {
        publishedAll.count { it.isUpcoming }
    }

    val handleCardTap: (Reciter) -> Unit = { reciter ->
        if (reciter.isUpcoming) {
            previewUpcomingReciter = reciter
        } else {
            onOpenReciter(reciter)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(10.dp))
        Text(strings.recitersTitle, style = MaterialTheme.typography.headlineMedium, color = palette.textPrimary)
        Text(
            text = "${activeReciters.size} • ${strings.recitersSubtitle}",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary
        )
        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(strings.searchRecitersHint) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.accent) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = palette.glassSurface,
                    unfocusedContainerColor = palette.glassSurface,
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.glassBorder,
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("reciters_search_input")
            )

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = palette.glassSurfaceElevated.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.42f)),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .height(52.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(enabled = publishedAll.isNotEmpty()) { showTryRandomModal = true }
                    .testTag("reciters_try_random_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "Try a Random Reciter",
                        tint = SakinahGold,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = "Try",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Scrollable 5-pill filter row: All | Favourites | New Reciters | Country | Upcoming
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("reciters_filter_row"),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item(key = "pill_all") {
                ReciterFilterPill(
                    selected = activeFilter == RecitersFilter.ALL,
                    label = "All (${activeReciters.size})",
                    onClick = { activeFilter = RecitersFilter.ALL },
                    testTag = "reciters_filter_all"
                )
            }
            item(key = "pill_favourites") {
                ReciterFilterPill(
                    selected = activeFilter == RecitersFilter.FAVOURITES,
                    label = "Favourites ($totalStarredCount)",
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = if (activeFilter == RecitersFilter.FAVOURITES) SakinahGold else palette.textSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                    },
                    onClick = { activeFilter = RecitersFilter.FAVOURITES },
                    testTag = "reciters_filter_favourites"
                )
            }
            item(key = "pill_new") {
                ReciterFilterPill(
                    selected = activeFilter == RecitersFilter.NEW_RECITERS,
                    label = "New Reciters",
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = if (activeFilter == RecitersFilter.NEW_RECITERS) palette.accent else palette.textSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                    },
                    onClick = { activeFilter = RecitersFilter.NEW_RECITERS },
                    testTag = "reciters_filter_new"
                )
            }
            item(key = "pill_country") {
                ReciterFilterPill(
                    selected = activeFilter == RecitersFilter.COUNTRY,
                    label = if (selectedCountry != null && activeFilter == RecitersFilter.COUNTRY) {
                        CountryCatalog.formatWithFlag(selectedCountry!!)
                    } else {
                        "Country"
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = if (activeFilter == RecitersFilter.COUNTRY) palette.accent else palette.textSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                    },
                    onClick = { activeFilter = RecitersFilter.COUNTRY },
                    testTag = "reciters_filter_country"
                )
            }
            item(key = "pill_upcoming") {
                ReciterFilterPill(
                    selected = activeFilter == RecitersFilter.UPCOMING,
                    label = if (totalUpcomingCount > 0) "Upcoming ($totalUpcomingCount)" else "Upcoming",
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = if (activeFilter == RecitersFilter.UPCOMING) SakinahGold else palette.textSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                    },
                    onClick = { activeFilter = RecitersFilter.UPCOMING },
                    testTag = "reciters_filter_upcoming"
                )
            }
        }

        // Dynamic Country Pill Bar revealed when Country filter is active
        AnimatedVisibility(
            visible = activeFilter == RecitersFilter.COUNTRY,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .testTag("reciters_country_pill_bar"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item(key = "country_all") {
                    CountryChipPill(
                        label = "🌍 All Countries",
                        selected = selectedCountry == null,
                        onClick = { selectedCountry = null },
                        testTag = "reciters_country_all"
                    )
                }
                items(availableCountries, key = { it.first }) { (countryName, count) ->
                    CountryChipPill(
                        label = "${CountryCatalog.formatWithFlag(countryName)} ($count)",
                        selected = selectedCountry.equals(countryName, ignoreCase = true),
                        onClick = {
                            selectedCountry = if (selectedCountry.equals(countryName, ignoreCase = true)) {
                                null
                            } else {
                                countryName
                            }
                        },
                        testTag = "reciters_country_${countryName.lowercase().replace(" ", "_")}"
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomContentPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeFilter) {
                RecitersFilter.FAVOURITES -> {
                    if (starredFiltered.isEmpty()) {
                        item(key = "reciters_fav_empty") {
                            RecitersEmptyStateCard(
                                icon = Icons.Rounded.StarBorder,
                                title = "No favourite reciters yet",
                                subtitle = "No favourite reciters yet. Tap the star on any reciter to add them here."
                            )
                        }
                    } else {
                        items(starredFiltered, key = { "fav_only_${it.id}" }) { reciter ->
                            ReciterListRowCard(
                                reciter = reciter,
                                surahCount = DefaultReciters.countDistinctAvailableSurahs(reciter, manualSurahs),
                                isFav = true,
                                onOpenReciter = { handleCardTap(reciter) },
                                onPlayReciter = { onPlayReciter(reciter) },
                                onToggleFavoriteReciter = { onToggleFavoriteReciter(reciter) }
                            )
                        }
                    }
                }

                RecitersFilter.NEW_RECITERS -> {
                    if (newRecitersList.isEmpty()) {
                        item(key = "reciters_new_empty") {
                            RecitersEmptyStateCard(
                                icon = Icons.Rounded.AutoAwesome,
                                title = "No new reciters found",
                                subtitle = "Check back soon as new reciters join Sakinah."
                            )
                        }
                    } else {
                        items(newRecitersList, key = { "new_${it.id}" }) { reciter ->
                            ReciterListRowCard(
                                reciter = reciter,
                                surahCount = DefaultReciters.countDistinctAvailableSurahs(reciter, manualSurahs),
                                isFav = reciter.id in favoriteReciterIds,
                                showNewBadgeOverride = true,
                                onOpenReciter = { handleCardTap(reciter) },
                                onPlayReciter = { onPlayReciter(reciter) },
                                onToggleFavoriteReciter = { onToggleFavoriteReciter(reciter) }
                            )
                        }
                    }
                }

                RecitersFilter.COUNTRY -> {
                    if (countryFiltered.isEmpty()) {
                        item(key = "reciters_country_empty") {
                            RecitersEmptyStateCard(
                                icon = Icons.Rounded.Public,
                                title = "No reciters in this country",
                                subtitle = "Try selecting another country or clearing your search."
                            )
                        }
                    } else {
                        items(countryFiltered, key = { "country_${it.id}" }) { reciter ->
                            ReciterListRowCard(
                                reciter = reciter,
                                surahCount = DefaultReciters.countDistinctAvailableSurahs(reciter, manualSurahs),
                                isFav = reciter.id in favoriteReciterIds,
                                onOpenReciter = { handleCardTap(reciter) },
                                onPlayReciter = { onPlayReciter(reciter) },
                                onToggleFavoriteReciter = { onToggleFavoriteReciter(reciter) }
                            )
                        }
                    }
                }

                RecitersFilter.UPCOMING -> {
                    if (upcomingReciters.isEmpty()) {
                        item(key = "reciters_upcoming_empty") {
                            RecitersEmptyStateCard(
                                icon = Icons.Rounded.Schedule,
                                title = "No upcoming reciters yet",
                                subtitle = "Upcoming reciters added in Admin Portal will appear here for listeners to preview and bookmark."
                            )
                        }
                    } else {
                        items(upcomingReciters, key = { "upcoming_${it.id}" }) { reciter ->
                            ReciterListRowCard(
                                reciter = reciter,
                                surahCount = 0,
                                isFav = reciter.id in favoriteReciterIds,
                                onOpenReciter = { previewUpcomingReciter = reciter },
                                onPlayReciter = { previewUpcomingReciter = reciter },
                                onToggleFavoriteReciter = { onToggleFavoriteReciter(reciter) }
                            )
                        }
                    }
                }

                RecitersFilter.ALL -> {
                    if (starredActive.isNotEmpty()) {
                        item(key = "reciters_favourites_section_header") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.testTag("reciters_favourites_section_header")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = SakinahGold,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Favourites",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = palette.textPrimary
                                )
                            }
                        }
                        items(starredActive, key = { "fav_top_${it.id}" }) { reciter ->
                            ReciterListRowCard(
                                reciter = reciter,
                                surahCount = DefaultReciters.countDistinctAvailableSurahs(reciter, manualSurahs),
                                isFav = true,
                                onOpenReciter = { handleCardTap(reciter) },
                                onPlayReciter = { onPlayReciter(reciter) },
                                onToggleFavoriteReciter = { onToggleFavoriteReciter(reciter) }
                            )
                        }
                        if (nonStarredActive.isNotEmpty()) {
                            item(key = "reciters_all_section_header") {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "All Reciters",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = palette.textPrimary
                                )
                            }
                        }
                    }

                    items(nonStarredActive, key = { it.id }) { reciter ->
                        ReciterListRowCard(
                            reciter = reciter,
                            surahCount = DefaultReciters.countDistinctAvailableSurahs(reciter, manualSurahs),
                            isFav = false,
                            onOpenReciter = { handleCardTap(reciter) },
                            onPlayReciter = { onPlayReciter(reciter) },
                            onToggleFavoriteReciter = { onToggleFavoriteReciter(reciter) }
                        )
                    }

                    // Compact Upcoming Reciters preview strip inside All when any upcoming reciters exist
                    if (upcomingReciters.isNotEmpty()) {
                        item(key = "reciters_upcoming_preview_strip") {
                            Column(modifier = Modifier.padding(top = 6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Schedule,
                                            contentDescription = null,
                                            tint = SakinahGold,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Text(
                                            text = "Upcoming Reciters",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = palette.textPrimary
                                        )
                                    }
                                    Text(
                                        text = "See all",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.accent,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { activeFilter = RecitersFilter.UPCOMING }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.testTag("reciters_upcoming_strip")
                                ) {
                                    items(upcomingReciters, key = { "strip_${it.id}" }) { reciter ->
                                        UpcomingMiniPreviewCard(
                                            reciter = reciter,
                                            onClick = { previewUpcomingReciter = reciter }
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

    if (showTryRandomModal) {
        TryRandomReciterModal(
            reciters = publishedAll,
            manualSurahs = manualSurahs,
            onSelectReciter = { chosen ->
                showTryRandomModal = false
                handleCardTap(chosen)
            },
            onDismiss = { showTryRandomModal = false }
        )
    }

    previewUpcomingReciter?.let { upcoming ->
        val isBookmarked = upcoming.id in favoriteReciterIds
        UpcomingReciterPreviewDialog(
            reciter = upcoming,
            isBookmarked = isBookmarked,
            onToggleBookmark = { onToggleFavoriteReciter(upcoming) },
            onDismiss = { previewUpcomingReciter = null }
        )
    }
}

@Composable
private fun ReciterFilterPill(
    selected: Boolean,
    label: String,
    leadingIcon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = LocalSakinahPalette.current
    FilterChip(
        selected = selected,
        onClick = onClick,
        leadingIcon = leadingIcon,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = palette.accent.copy(alpha = 0.22f),
            selectedLabelColor = palette.accent,
            containerColor = palette.glassSurface,
            labelColor = palette.textSecondary
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = palette.glassBorder,
            selectedBorderColor = palette.accent.copy(alpha = 0.65f)
        ),
        shape = RoundedCornerShape(999.dp),
        modifier = Modifier.testTag(testTag)
    )
}

@Composable
private fun CountryChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = LocalSakinahPalette.current
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (selected) palette.accentSecondary.copy(alpha = 0.22f) else palette.glassSurface.copy(alpha = 0.72f),
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) palette.accentSecondary.copy(alpha = 0.68f) else palette.glassBorder
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (selected) palette.accentSecondary else palette.textPrimary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            maxLines = 1
        )
    }
}

@Composable
private fun RecitersEmptyStateCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    val palette = LocalSakinahPalette.current
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(36.dp)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun UpcomingMiniPreviewCard(
    reciter: Reciter,
    onClick: () -> Unit
) {
    val palette = LocalSakinahPalette.current
    GlassCard(
        modifier = Modifier
            .width(178.dp)
            .testTag("upcoming_mini_card_${reciter.id}"),
        onClick = onClick
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ReciterAvatar(photoUrl = reciter.photoUrl, name = reciter.name, size = 44.dp)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                StatusPillBadge(label = "UPCOMING", accentColor = SakinahGold)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = reciter.name,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (reciter.country.isNotBlank()) {
                    Text(
                        text = CountryCatalog.formatWithFlag(reciter.country),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusPillBadge(
    label: String,
    accentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = accentColor.copy(alpha = 0.18f),
        border = BorderStroke(0.75.dp, accentColor.copy(alpha = 0.45f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp
            ),
            color = accentColor,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            maxLines = 1
        )
    }
}

@Composable
private fun ReciterListRowCard(
    reciter: Reciter,
    surahCount: Int,
    isFav: Boolean,
    showNewBadgeOverride: Boolean = false,
    onOpenReciter: () -> Unit,
    onPlayReciter: () -> Unit,
    onToggleFavoriteReciter: () -> Unit
) {
    val palette = LocalSakinahPalette.current
    val strings = LocalSakinahStrings.current
    val isUpcoming = reciter.isUpcoming
    val showNewBadge = !isUpcoming && (reciter.isNewReciter || showNewBadgeOverride)

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("reciter_row_${reciter.id}"),
        onClick = onOpenReciter
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ReciterAvatar(photoUrl = reciter.photoUrl, name = reciter.name, size = 58.dp)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = reciter.arabicName,
                        style = ArabicTitleStyle,
                        color = palette.accentSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isUpcoming) {
                        StatusPillBadge(label = "UPCOMING", accentColor = SakinahGold)
                    } else if (showNewBadge) {
                        StatusPillBadge(label = "NEW", accentColor = palette.accent)
                    }
                }
                Text(
                    text = reciter.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isUpcoming) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = SakinahGold.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = reciter.upcomingNote.ifBlank { "Coming Soon" },
                                style = MaterialTheme.typography.labelSmall,
                                color = SakinahGold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = palette.accent.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "$surahCount ${strings.surahCountSuffix}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (reciter.country.isNotBlank()) {
                        Text(
                            text = CountryCatalog.formatWithFlag(reciter.country),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            IconButton(
                onClick = onToggleFavoriteReciter,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("reciter_star_${reciter.id}")
            ) {
                Icon(
                    imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    contentDescription = if (isFav) "Unstar Reciter" else "Star Reciter",
                    tint = if (isFav) SakinahGold else palette.textSecondary
                )
            }

            if (!isUpcoming && surahCount > 0) {
                IconButton(
                    onClick = onPlayReciter,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = strings.playAll,
                        tint = palette.accent
                    )
                }
            }
        }
    }
}

@Composable
private fun UpcomingReciterPreviewDialog(
    reciter: Reciter,
    isBookmarked: Boolean,
    onToggleBookmark: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalSakinahPalette.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.65f))
                .clickable(onClick = onDismiss)
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = palette.glassSurfaceElevated.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, palette.glassBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .clickable(enabled = false) {}
                    .testTag("upcoming_reciter_preview_dialog")
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPillBadge(label = "COMING SOON", accentColor = SakinahGold)
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(palette.textPrimary.copy(alpha = 0.06f))
                                .testTag("upcoming_preview_close")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    ReciterAvatar(photoUrl = reciter.photoUrl, name = reciter.name, size = 96.dp)
                    Spacer(Modifier.height(14.dp))

                    if (reciter.arabicName.isNotBlank()) {
                        Text(
                            text = reciter.arabicName,
                            style = ArabicTitleStyle,
                            color = palette.accentSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(2.dp))
                    }
                    Text(
                        text = reciter.name,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                        textAlign = TextAlign.Center
                    )
                    if (reciter.country.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = CountryCatalog.formatWithFlag(reciter.country),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SakinahGold.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, SakinahGold.copy(alpha = 0.32f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = SakinahGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = reciter.upcomingNote.ifBlank {
                                    "Recitations are being prepared and will arrive soon."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textPrimary
                            )
                        }
                    }

                    if (reciter.bio.isNotBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = reciter.bio,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(Modifier.height(18.dp))
                    Button(
                        onClick = onToggleBookmark,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isBookmarked) SakinahGold.copy(alpha = 0.22f) else palette.accent,
                            contentColor = if (isBookmarked) SakinahGold else Color(0xFF0A0D10)
                        ),
                        border = if (isBookmarked) BorderStroke(1.dp, SakinahGold.copy(alpha = 0.6f)) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("upcoming_notify_bookmark_button")
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isBookmarked) "Bookmarked in Favourites" else "Notify / Bookmark",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }
        }
    }
}
