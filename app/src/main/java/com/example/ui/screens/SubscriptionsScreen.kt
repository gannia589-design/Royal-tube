package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Channel
import com.example.data.SubscriptionItem
import com.example.data.UiState
import com.example.data.VideoItem
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.VerifiedBadge
import com.example.ui.components.VideoFeedCard
import com.example.util.categoryDisplayName
import com.example.util.formatCompactCount
import com.example.util.tr

@Composable
fun SubscriptionsScreen(
    subscriptions: List<SubscriptionItem>,
    publicChannelsState: UiState<List<Channel>>,
    publishedVideosState: UiState<List<VideoItem>>,
    onChannelClick: (String) -> Unit,
    onVideoClick: (String) -> Unit,
    onToggleSubscribe: (channelId: String, channelName: String, channelAvatarUrl: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val subIds = remember(subscriptions) { subscriptions.map { it.channelId }.toSet() }
    val subVideos = remember(publishedVideosState, subIds) {
        val all = (publishedVideosState as? UiState.Success)?.data.orEmpty()
        all.filter { it.channelId in subIds }
    }
    val discoverChannels = remember(publicChannelsState, subIds) {
        val all = (publicChannelsState as? UiState.Success)?.data.orEmpty()
        all.filter { it.id !in subIds }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 840.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "header") {
            Text(
                text = tr(R.string.subs_title),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        if (subscriptions.isNotEmpty()) {
            item(key = "subs_strip") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(subscriptions, key = { it.channelId }) { sub ->
                        Column(
                            modifier = Modifier
                                .width(72.dp)
                                .clickable { onChannelClick(sub.channelId) }
                                .testTag("sub_avatar_${sub.channelId}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ChannelAvatar(
                                imageUrl = sub.channelAvatarUrl,
                                name = sub.channelName,
                                size = 56.dp
                            )
                            Text(
                                text = sub.channelName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (subVideos.isNotEmpty()) {
                item(key = "latest_header") {
                    Text(
                        text = tr(R.string.videos_from_subs),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                items(subVideos, key = { "sv_${it.id}" }) { video ->
                    VideoFeedCard(
                        video = video,
                        onVideoClick = { onVideoClick(video.id) },
                        onChannelClick = { onChannelClick(video.channelId) }
                    )
                }
            }
        } else {
            item(key = "empty_subs") {
                EmptyStatePanel(
                    title = tr(R.string.subs_empty_title),
                    subtitle = tr(R.string.subs_empty_subtitle),
                    icon = Icons.Outlined.Subscriptions
                )
            }
        }

        if (discoverChannels.isNotEmpty()) {
            item(key = "discover_header") {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = tr(R.string.discover_channels),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            items(discoverChannels, key = { "dc_${it.id}" }) { channel ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onChannelClick(channel.id) },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ChannelAvatar(
                            imageUrl = channel.avatarUrl,
                            name = channel.name,
                            size = 48.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = channel.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (channel.verified) VerifiedBadge()
                            }
                            Text(
                                text = "${channel.handle} · ${categoryDisplayName(channel.category)} · ${formatCompactCount(channel.subscribersCount)} ${tr(R.string.subscribers_suffix)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = {
                                onToggleSubscribe(channel.id, channel.name, channel.avatarUrl)
                            },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text(tr(R.string.subscribe), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}
