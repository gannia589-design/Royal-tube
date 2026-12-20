package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.Channel
import com.example.data.LibraryVideoEntry
import com.example.data.SubscriptionItem
import com.example.data.UiState
import com.example.data.VideoComment
import com.example.data.VideoItem
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ReportDialog
import com.example.ui.components.RoyalVideoPlayer
import com.example.ui.components.VerifiedBadge
import com.example.ui.components.VideoFeedCard
import com.example.ui.theme.RoyalCrimson
import com.example.ui.viewmodel.VideoDetailViewModel
import com.example.util.LocalAppLanguage
import com.example.util.categoryDisplayName
import com.example.util.formatCompactCount
import com.example.util.formatRelativeTime
import com.example.util.tr

@Composable
fun VideoPlayerScreen(
    detailViewModel: VideoDetailViewModel,
    currentUserId: String,
    currentUserName: String,
    currentUserPhoto: String,
    isAdmin: Boolean,
    likedVideos: List<LibraryVideoEntry>,
    subscriptions: List<SubscriptionItem>,
    allPublishedVideos: List<VideoItem>,
    channelLookup: (String) -> Channel?,
    onBack: () -> Unit,
    onToggleLike: (VideoItem) -> Unit,
    onToggleSubscribe: (channelId: String, channelName: String, channelAvatarUrl: String) -> Unit,
    onChannelClick: (String) -> Unit,
    onOpenVideo: (String) -> Unit,
    onReport: (VideoItem, String, String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val videoState by detailViewModel.videoState.collectAsStateWithLifecycle()
    val commentsState by detailViewModel.commentsState.collectAsStateWithLifecycle()
    val commentSending by detailViewModel.commentSending.collectAsStateWithLifecycle()

    var showDescription by remember { mutableStateOf(false) }
    var commentText by remember { mutableStateOf("") }
    var showReportDialog by remember { mutableStateOf(false) }
    val shareSubject = tr(R.string.share_video_subject)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        when (val state = videoState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }

            is UiState.Error -> {
                IconButton(onClick = onBack, modifier = Modifier.padding(8.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr(R.string.back))
                }
                EmptyStatePanel(
                    title = tr(R.string.empty_videos_title),
                    subtitle = state.message
                )
            }

            is UiState.Success -> {
                val video = state.data
                if (video == null) {
                    IconButton(onClick = onBack, modifier = Modifier.padding(8.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr(R.string.back))
                    }
                    EmptyStatePanel(
                        title = tr(R.string.empty_videos_title),
                        subtitle = tr(R.string.video_playback_error)
                    )
                } else {
                    LaunchedEffect(video.id) {
                        detailViewModel.markViewedOnce(video)
                    }
                    val isLiked = likedVideos.any { it.videoId == video.id }
                    val isSubbed = subscriptions.any { it.channelId == video.channelId }
                    val channel = channelLookup(video.channelId)
                    val upNext = remember(allPublishedVideos, video.id) {
                        allPublishedVideos.filter { it.id != video.id }.take(6)
                    }

                    // Video Player Header
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                    ) {
                        RoyalVideoPlayer(
                            videoUrl = video.videoUrl,
                            thumbnailUrl = video.thumbnailUrl,
                            isShort = false,
                            playWhenActive = true,
                            useNativeControls = true,
                            modifier = Modifier.fillMaxSize()
                        )
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                                .testTag("player_back_button")
                        ) {
                            Surface(
                                color = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = tr(R.string.back),
                                    tint = androidx.compose.ui.graphics.Color.White,
                                    modifier = Modifier.padding(6.dp)
                                )
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 28.dp)
                    ) {
                        item(key = "metadata") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = video.title,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.clickable { showDescription = !showDescription }
                                ) {
                                    Text(
                                        text = "${formatCompactCount(video.viewsCount)} ${tr(R.string.views_suffix)} · ${formatRelativeTime(video.createdAt, lang)} · ${categoryDisplayName(video.category)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = if (showDescription) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                        contentDescription = tr(R.string.description),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                AnimatedVisibility(visible = showDescription) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (video.description.isNotBlank()) {
                                                Text(
                                                    text = video.description,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            if (video.tags.isNotEmpty()) {
                                                Text(
                                                    text = video.tags.joinToString("  ") { "#$it" },
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            if (video.videoUrl.startsWith("content://")) {
                                                Text(
                                                    text = tr(R.string.local_video_note),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }

                                // Channel Row + Subscribe
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { onChannelClick(video.channelId) },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        ChannelAvatar(
                                            imageUrl = channel?.avatarUrl ?: video.channelAvatarUrl,
                                            name = video.channelName,
                                            size = 42.dp
                                        )
                                        Column {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = video.channelName,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = MaterialTheme.colorScheme.onBackground,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (channel?.verified == true) VerifiedBadge()
                                            }
                                            if (channel != null) {
                                                Text(
                                                    text = "${formatCompactCount(channel.subscribersCount)} ${tr(R.string.subscribers_suffix)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                    Button(
                                        onClick = {
                                            onToggleSubscribe(
                                                video.channelId,
                                                video.channelName,
                                                channel?.avatarUrl ?: video.channelAvatarUrl
                                            )
                                        },
                                        shape = RoundedCornerShape(50),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isSubbed) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.primary,
                                            contentColor = if (isSubbed) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier.testTag("video_subscribe_button")
                                    ) {
                                        Text(
                                            text = if (isSubbed) tr(R.string.subscribed) else tr(R.string.subscribe),
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }

                                // Engagement Chips Row
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(top = 4.dp)
                                ) {
                                    item {
                                        Surface(
                                            onClick = { onToggleLike(video) },
                                            shape = RoundedCornerShape(50),
                                            color = if (isLiked) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                            modifier = Modifier.testTag("video_like_button")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                                    contentDescription = tr(R.string.like),
                                                    tint = if (isLiked) RoyalCrimson else MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = formatCompactCount(video.likesCount),
                                                    style = MaterialTheme.typography.labelLarge
                                                )
                                            }
                                        }
                                    }
                                    item {
                                        Surface(
                                            onClick = {
                                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_SUBJECT, shareSubject)
                                                    putExtra(Intent.EXTRA_TEXT, "${video.title} — ${video.videoUrl}")
                                                }
                                                context.startActivity(Intent.createChooser(shareIntent, shareSubject))
                                            },
                                            shape = RoundedCornerShape(50),
                                            color = MaterialTheme.colorScheme.surfaceContainer
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Text(tr(R.string.share), style = MaterialTheme.typography.labelLarge)
                                            }
                                        }
                                    }
                                    item {
                                        Surface(
                                            onClick = { showReportDialog = true },
                                            shape = RoundedCornerShape(50),
                                            color = MaterialTheme.colorScheme.surfaceContainer,
                                            modifier = Modifier.testTag("video_report_button")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(Icons.Filled.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Text(tr(R.string.report), style = MaterialTheme.typography.labelLarge)
                                            }
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }

                        // Comments Header & Composer
                        item(key = "comments_header") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "${tr(R.string.comments)} (${formatCompactCount(video.commentsCount)})",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = commentText,
                                        onValueChange = { if (it.length <= 1000) commentText = it },
                                        placeholder = { Text(tr(R.string.add_comment_hint)) },
                                        singleLine = false,
                                        maxLines = 3,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("comment_input")
                                    )
                                    IconButton(
                                        enabled = commentText.isNotBlank() && !commentSending,
                                        onClick = {
                                            detailViewModel.sendComment(
                                                text = commentText,
                                                authorName = currentUserName,
                                                authorPhotoUrl = currentUserPhoto,
                                                onError = onShowMessage,
                                                onSuccess = { commentText = "" }
                                            )
                                        },
                                        modifier = Modifier.testTag("send_comment_button")
                                    ) {
                                        if (commentSending) {
                                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                        } else {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Send,
                                                contentDescription = tr(R.string.post),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Comments List
                        when (val cState = commentsState) {
                            is UiState.Loading -> {
                                item(key = "comments_loading") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                                    }
                                }
                            }

                            is UiState.Error -> {
                                item(key = "comments_error") {
                                    Text(
                                        text = cState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                }
                            }

                            is UiState.Success -> {
                                if (cState.data.isEmpty()) {
                                    item(key = "no_comments") {
                                        Text(
                                            text = tr(R.string.no_comments),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                        )
                                    }
                                } else {
                                    items(cState.data, key = { "c_${it.id}" }) { comment ->
                                        CommentRow(
                                            comment = comment,
                                            canDelete = comment.authorId == currentUserId || isAdmin,
                                            onDelete = {
                                                detailViewModel.deleteComment(comment.id, onShowMessage)
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // Up Next
                        if (upNext.isNotEmpty()) {
                            item(key = "up_next_header") {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                    modifier = Modifier.padding(vertical = 12.dp)
                                )
                                Text(
                                    text = tr(R.string.more_videos),
                                    style = MaterialTheme.typography.titleLarge,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                )
                            }
                            items(upNext, key = { "next_${it.id}" }) { next ->
                                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                                    VideoFeedCard(
                                        video = next,
                                        onVideoClick = { onOpenVideo(next.id) },
                                        onChannelClick = { onChannelClick(next.channelId) }
                                    )
                                }
                            }
                        }
                    }

                    if (showReportDialog) {
                        ReportDialog(
                            targetTitle = video.title,
                            onDismiss = { showReportDialog = false },
                            onSubmit = { reason, details ->
                                onReport(video, reason, details)
                                showReportDialog = false
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CommentRow(
    comment: VideoComment,
    canDelete: Boolean,
    onDelete: () -> Unit
) {
    val lang = LocalAppLanguage.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        ChannelAvatar(
            imageUrl = comment.authorPhotoUrl,
            name = comment.authorName,
            size = 34.dp
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = comment.authorName,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = formatRelativeTime(comment.createdAt, lang),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = comment.text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        if (canDelete) {
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = tr(R.string.delete),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
