package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.Channel
import com.example.data.SubscriptionItem
import com.example.data.VideoItem
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ShortPosterCard
import com.example.ui.components.VerifiedBadge
import com.example.ui.components.VideoFeedCard
import com.example.util.categoryDisplayName
import com.example.util.formatCompactCount
import com.example.util.tr

@Composable
fun ChannelScreen(
    channel: Channel?,
    channelVideos: List<VideoItem>,
    currentUserId: String,
    subscriptions: List<SubscriptionItem>,
    onBack: () -> Unit,
    onToggleSubscribe: (channelId: String, channelName: String, channelAvatarUrl: String) -> Unit,
    onVideoClick: (String) -> Unit,
    onShortClick: (String) -> Unit,
    onEditChannelClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableIntStateOf(0) }
    val longVideos = remember(channelVideos) { channelVideos.filter { it.kind == "video" } }
    val shorts = remember(channelVideos) { channelVideos.filter { it.kind == "short" } }
    val isOwner = channel?.ownerId == currentUserId
    val isSubbed = channel != null && subscriptions.any { it.channelId == channel.id }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 840.dp)
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        item(key = "banner_header") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_default_banner_1797766645478),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (channel != null && channel.bannerUrl.isNotBlank() &&
                    (channel.bannerUrl.startsWith("https://") || channel.bannerUrl.startsWith("content://"))
                ) {
                    AsyncImage(
                        model = channel.bannerUrl,
                        contentDescription = channel.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.45f),
                                1f to MaterialTheme.colorScheme.background.copy(alpha = 0.9f)
                            )
                        )
                )
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = tr(R.string.back),
                        tint = Color.White
                    )
                }
                if (channel != null) {
                    ChannelAvatar(
                        imageUrl = channel.avatarUrl,
                        name = channel.name,
                        size = 76.dp,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 16.dp)
                            .border(3.dp, MaterialTheme.colorScheme.background, CircleShape)
                    )
                }
            }
        }

        if (channel == null) {
            item(key = "not_found") {
                EmptyStatePanel(
                    title = tr(R.string.admin_no_channels),
                    subtitle = tr(R.string.studio_no_channel_subtitle)
                )
            }
        } else {
            item(key = "info") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = channel.name,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (channel.verified) VerifiedBadge()
                        if (channel.suspended) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = tr(R.string.channel_suspended_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "${channel.handle} · ${formatCompactCount(channel.subscribersCount)} ${tr(R.string.subscribers_suffix)} · ${formatCompactCount(channel.videosCount)} ${tr(R.string.videos_label)} · ${formatCompactCount(channel.totalViews)} ${tr(R.string.views_suffix)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isOwner) {
                        Button(
                            onClick = onEditChannelClick,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            )
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(tr(R.string.edit_channel_title))
                        }
                    } else {
                        Button(
                            onClick = {
                                onToggleSubscribe(channel.id, channel.name, channel.avatarUrl)
                            },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSubbed) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.primary,
                                contentColor = if (isSubbed) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text(if (isSubbed) tr(R.string.subscribed) else tr(R.string.subscribe))
                        }
                    }
                }
            }

            item(key = "tabs") {
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.primary
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text(tr(R.string.channel_videos)) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text(tr(R.string.channel_shorts)) }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text(tr(R.string.channel_about)) }
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            when (selectedTab) {
                0 -> {
                    if (longVideos.isEmpty()) {
                        item(key = "empty_videos") {
                            EmptyStatePanel(
                                title = tr(R.string.empty_videos_title),
                                subtitle = tr(R.string.studio_no_content),
                                icon = Icons.Outlined.Movie
                            )
                        }
                    } else {
                        items(longVideos, key = { "cv_${it.id}" }) { video ->
                            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                                VideoFeedCard(
                                    video = video,
                                    onVideoClick = { onVideoClick(video.id) },
                                    onChannelClick = {}
                                )
                            }
                        }
                    }
                }

                1 -> {
                    if (shorts.isEmpty()) {
                        item(key = "empty_shorts") {
                            EmptyStatePanel(
                                title = tr(R.string.empty_shorts_title),
                                subtitle = tr(R.string.empty_shorts_subtitle)
                            )
                        }
                    } else {
                        item(key = "shorts_row") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(shorts, key = { "cs_${it.id}" }) { short ->
                                    ShortPosterCard(video = short, onClick = { onShortClick(short.id) })
                                }
                            }
                        }
                    }
                }

                2 -> {
                    item(key = "about") {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = categoryDisplayName(channel.category),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = channel.description.ifBlank { tr(R.string.studio_no_channel_subtitle) },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
