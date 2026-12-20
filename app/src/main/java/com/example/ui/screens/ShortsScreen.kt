package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LibraryVideoEntry
import com.example.data.SubscriptionItem
import com.example.data.UiState
import com.example.data.VideoItem
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ReportDialog
import com.example.ui.components.RoyalVideoPlayer
import com.example.ui.theme.RoyalCrimson
import com.example.ui.theme.RoyalGold
import com.example.util.formatCompactCount
import com.example.util.tr

@Composable
fun ShortsScreen(
    shortsState: UiState<List<VideoItem>>,
    likedVideos: List<LibraryVideoEntry>,
    subscriptions: List<SubscriptionItem>,
    initialShortId: String? = null,
    onToggleLike: (VideoItem) -> Unit,
    onToggleSubscribe: (channelId: String, channelName: String, channelAvatarUrl: String) -> Unit,
    onOpenComments: (String) -> Unit,
    onChannelClick: (String) -> Unit,
    onRecordView: (VideoItem) -> Unit,
    onReport: (VideoItem, String, String) -> Unit,
    onCreateShortClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var reportTarget by remember { mutableStateOf<VideoItem?>(null) }
    val reportedSuccess = tr(R.string.report_submitted)
    val shareSubject = tr(R.string.share_video_subject)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        when (shortsState) {
            is UiState.Loading -> {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            is UiState.Error -> {
                EmptyStatePanel(
                    title = tr(R.string.empty_shorts_title),
                    subtitle = shortsState.message,
                    icon = Icons.Filled.ElectricBolt,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            is UiState.Success -> {
                val shorts = shortsState.data
                if (shorts.isEmpty()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_shorts_bg_1797766646730),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.55f))
                    )
                    EmptyStatePanel(
                        title = tr(R.string.empty_shorts_title),
                        subtitle = tr(R.string.empty_shorts_subtitle),
                        icon = Icons.Filled.ElectricBolt,
                        actionLabel = tr(R.string.create_short),
                        onAction = onCreateShortClick,
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else {
                    val startIndex = remember(initialShortId, shorts) {
                        val idx = if (initialShortId != null) shorts.indexOfFirst { it.id == initialShortId } else 0
                        if (idx >= 0) idx else 0
                    }
                    val pagerState = rememberPagerState(initialPage = startIndex, pageCount = { shorts.size })

                    VerticalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        val short = shorts[page]
                        val isActive = pagerState.currentPage == page
                        val isLiked = likedVideos.any { it.videoId == short.id }
                        val isSubbed = subscriptions.any { it.channelId == short.channelId }

                        LaunchedEffect(isActive, short.id) {
                            if (isActive) onRecordView(short)
                        }

                        Box(modifier = Modifier.fillMaxSize()) {
                            RoyalVideoPlayer(
                                videoUrl = short.videoUrl,
                                thumbnailUrl = short.thumbnailUrl,
                                isShort = true,
                                playWhenActive = isActive,
                                useNativeControls = false,
                                modifier = Modifier.fillMaxSize()
                            )

                            // Bottom gradient for sharp legibility
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            0.5f to Color.Transparent,
                                            1f to Color.Black.copy(alpha = 0.85f)
                                        )
                                    )
                            )

                            // Top Shorts Badge
                            Surface(
                                color = Color.Black.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ElectricBolt,
                                        contentDescription = null,
                                        tint = RoyalCrimson,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = tr(R.string.nav_shorts),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White
                                    )
                                }
                            }

                            // Right Action Rail
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(end = 12.dp, bottom = 28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    IconButton(
                                        onClick = { onToggleLike(short) },
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.45f))
                                            .testTag("short_like_${short.id}")
                                    ) {
                                        Icon(
                                            imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                            contentDescription = tr(R.string.like),
                                            tint = if (isLiked) RoyalCrimson else Color.White,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                    Text(
                                        text = formatCompactCount(short.likesCount),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }

                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    IconButton(
                                        onClick = { onOpenComments(short.id) },
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.45f))
                                            .testTag("short_comments_${short.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.ChatBubble,
                                            contentDescription = tr(R.string.comments),
                                            tint = Color.White,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    Text(
                                        text = formatCompactCount(short.commentsCount),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, shareSubject)
                                            putExtra(Intent.EXTRA_TEXT, "${short.title} — ${short.videoUrl}")
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, shareSubject))
                                    },
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.45f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Share,
                                        contentDescription = tr(R.string.share),
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }

                                IconButton(
                                    onClick = { reportTarget = short },
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.45f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Flag,
                                        contentDescription = tr(R.string.report),
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }

                            // Bottom-Left Metadata
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth(0.78f)
                                    .padding(start = 16.dp, bottom = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clickable { onChannelClick(short.channelId) }
                                    ) {
                                        ChannelAvatar(
                                            imageUrl = short.channelAvatarUrl,
                                            name = short.channelName,
                                            size = 36.dp
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = short.channelName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            onToggleSubscribe(
                                                short.channelId,
                                                short.channelName,
                                                short.channelAvatarUrl
                                            )
                                        },
                                        shape = RoundedCornerShape(50),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isSubbed) Color.White.copy(alpha = 0.2f) else RoyalGold,
                                            contentColor = if (isSubbed) Color.White else Color(0xFF181202)
                                        ),
                                        modifier = Modifier.height(34.dp)
                                    ) {
                                        Text(
                                            text = if (isSubbed) tr(R.string.subscribed) else tr(R.string.subscribe),
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                                Text(
                                    text = short.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (short.description.isNotBlank()) {
                                    Text(
                                        text = short.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.78f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    reportTarget?.let { target ->
        ReportDialog(
            targetTitle = target.title,
            onDismiss = { reportTarget = null },
            onSubmit = { reason, details ->
                onReport(target, reason, details)
                reportTarget = null
            }
        )
    }
}
