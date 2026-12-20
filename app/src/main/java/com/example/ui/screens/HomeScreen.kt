package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PlatformSettings
import com.example.data.RoyalConstants
import com.example.data.UiState
import com.example.data.VideoItem
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.LanguageTogglePills
import com.example.ui.components.RoyalWordmark
import com.example.ui.components.ShortPosterCard
import com.example.ui.components.VideoFeedCard
import com.example.ui.theme.RoyalCrimson
import com.example.util.LocalAppLanguage
import com.example.util.categoryDisplayName
import com.example.util.tr

@Composable
fun HomeScreen(
    videosState: UiState<List<VideoItem>>,
    shortsState: UiState<List<VideoItem>>,
    platformSettings: PlatformSettings,
    searchQuery: String,
    selectedCategory: String,
    onSearchQueryChange: (String) -> Unit,
    onSelectCategory: (String) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onVideoClick: (String) -> Unit,
    onShortClick: (String) -> Unit,
    onSeeAllShorts: () -> Unit,
    onChannelClick: (String) -> Unit,
    onUploadClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    var showSearchBar by remember { mutableStateOf(searchQuery.isNotEmpty()) }
    val announcementText = remember(platformSettings, lang) {
        if (lang == "hi" && platformSettings.announcementHi.isNotBlank()) {
            platformSettings.announcementHi
        } else {
            platformSettings.announcementEn
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 840.dp)
    ) {
        // Brand Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RoyalWordmark(modifier = Modifier.weight(1f))
            LanguageTogglePills(
                currentLanguage = lang,
                onSelectLanguage = onSelectLanguage
            )
            IconButton(
                onClick = {
                    showSearchBar = !showSearchBar
                    if (!showSearchBar) onSearchQueryChange("")
                },
                modifier = Modifier.testTag("home_search_toggle")
            ) {
                Icon(
                    imageVector = if (showSearchBar) Icons.Filled.Close else Icons.Filled.Search,
                    contentDescription = tr(R.string.search_hint),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        AnimatedVisibility(visible = showSearchBar) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text(tr(R.string.search_hint)) },
                leadingIcon = {
                    Icon(Icons.Filled.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Filled.Close, contentDescription = tr(R.string.cancel))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(50),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("home_search_input")
            )
        }

        // Category Filter Row
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(RoyalConstants.HOME_CATEGORIES) { category ->
                val selected = selectedCategory == category
                FilterChip(
                    selected = selected,
                    onClick = { onSelectCategory(category) },
                    label = {
                        Text(
                            text = categoryDisplayName(category),
                            style = MaterialTheme.typography.labelLarge
                        )
                    },
                    shape = RoundedCornerShape(50),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = MaterialTheme.colorScheme.outline,
                        selectedBorderColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("cat_chip_${category.lowercase()}")
                )
            }
        }

        // Main Scrollable Feed
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Optional Admin Announcement Banner
            if (announcementText.isNotBlank()) {
                item(key = "announcement") {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Campaign,
                                contentDescription = tr(R.string.platform_announcement),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tr(R.string.platform_announcement),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = announcementText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }

            // Shorts Shelf
            val shortsList = (shortsState as? UiState.Success)?.data.orEmpty()
            if (shortsList.isNotEmpty() && selectedCategory == "All" && searchQuery.isBlank()) {
                item(key = "shorts_shelf") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ElectricBolt,
                                contentDescription = null,
                                tint = RoyalCrimson,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = tr(R.string.shorts_shelf_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onSeeAllShorts) {
                                Text(tr(R.string.see_all))
                            }
                        }
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(shortsList.take(10), key = { it.id }) { short ->
                                ShortPosterCard(
                                    video = short,
                                    onClick = { onShortClick(short.id) }
                                )
                            }
                        }
                    }
                }
            }

            // Videos Feed
            when (videosState) {
                is UiState.Loading -> {
                    item(key = "loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                is UiState.Error -> {
                    item(key = "error") {
                        EmptyStatePanel(
                            title = tr(R.string.empty_videos_title),
                            subtitle = videosState.message,
                            icon = Icons.Outlined.VideoLibrary
                        )
                    }
                }

                is UiState.Success -> {
                    if (videosState.data.isEmpty()) {
                        item(key = "empty") {
                            val isFiltered = selectedCategory != "All" || searchQuery.isNotBlank()
                            EmptyStatePanel(
                                title = tr(R.string.empty_videos_title),
                                subtitle = if (isFiltered) tr(R.string.empty_search_subtitle) else tr(R.string.empty_videos_subtitle),
                                icon = Icons.Outlined.VideoLibrary,
                                actionLabel = if (!isFiltered) tr(R.string.upload_now) else null,
                                onAction = if (!isFiltered) onUploadClick else null
                            )
                        }
                    } else {
                        items(videosState.data, key = { it.id }) { video ->
                            VideoFeedCard(
                                video = video,
                                onVideoClick = { onVideoClick(video.id) },
                                onChannelClick = { onChannelClick(video.channelId) }
                            )
                        }
                    }
                }
            }
        }
    }
}
