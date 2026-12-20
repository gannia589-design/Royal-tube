package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Channel
import com.example.data.ModerationReport
import com.example.data.PlatformSettings
import com.example.data.UiState
import com.example.data.VideoItem
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MetricStatCard
import com.example.ui.components.StatusPill
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.RoyalAmber
import com.example.ui.theme.RoyalCrimson
import com.example.ui.theme.RoyalEmerald
import com.example.util.formatCompactCount
import com.example.util.tr

@Composable
fun AdminPanelScreen(
    isAdmin: Boolean,
    videosState: UiState<List<VideoItem>>,
    channelsState: UiState<List<Channel>>,
    reportsState: UiState<List<ModerationReport>>,
    platformSettings: PlatformSettings,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSetVideoStatus: (videoId: String, newStatus: String) -> Unit,
    onDeleteVideo: (VideoItem) -> Unit,
    onUpdateChannel: (channelId: String, verified: Boolean, suspended: Boolean) -> Unit,
    onUpdateReportStatus: (reportId: String, newStatus: String) -> Unit,
    onSaveSettings: (announcementEn: String, announcementHi: String, uploadsEnabled: Boolean, autoApproveVideos: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableIntStateOf(0) }
    val videos = (videosState as? UiState.Success)?.data.orEmpty()
    val channels = (channelsState as? UiState.Success)?.data.orEmpty()
    val reports = (reportsState as? UiState.Success)?.data.orEmpty()

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 900.dp)
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr(R.string.back))
            }
            Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = RoyalCrimson)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = tr(R.string.admin_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        if (!isAdmin) {
            EmptyStatePanel(
                title = tr(R.string.admin_panel),
                subtitle = tr(R.string.admin_access_denied),
                icon = Icons.Filled.AdminPanelSettings
            )
            return
        }

        val tabs = listOf(
            tr(R.string.admin_tab_overview),
            tr(R.string.admin_tab_videos),
            tr(R.string.admin_tab_channels),
            tr(R.string.admin_tab_reports),
            tr(R.string.admin_tab_settings)
        )

        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.primary,
            edgePadding = 12.dp
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(title) }
                )
            }
        }

        when (selectedTab) {
            0 -> {
                val publishedCount = videos.count { it.status == "published" }
                val pendingCount = videos.count { it.status == "pending" }
                val openReportsCount = reports.count { it.status == "open" }
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MetricStatCard(
                                label = tr(R.string.admin_published_videos),
                                value = publishedCount.toString(),
                                icon = Icons.Filled.PlayArrow,
                                accent = RoyalEmerald,
                                modifier = Modifier.weight(1f)
                            )
                            MetricStatCard(
                                label = tr(R.string.admin_pending_videos),
                                value = pendingCount.toString(),
                                icon = Icons.Filled.HourglassTop,
                                accent = RoyalAmber,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MetricStatCard(
                                label = tr(R.string.admin_total_channels),
                                value = channels.size.toString(),
                                icon = Icons.Filled.Groups,
                                modifier = Modifier.weight(1f)
                            )
                            MetricStatCard(
                                label = tr(R.string.admin_open_reports),
                                value = openReportsCount.toString(),
                                icon = Icons.Filled.Flag,
                                accent = RoyalCrimson,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            1 -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (videos.isEmpty()) {
                        item { EmptyStatePanel(title = tr(R.string.admin_no_videos), subtitle = "") }
                    } else {
                        items(videos, key = { "av_${it.id}" }) { video ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = video.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${video.channelName} · ${formatCompactCount(video.viewsCount)} ${tr(R.string.views_suffix)} · ${video.reportsCount} ${tr(R.string.admin_tab_reports)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        StatusPill(status = video.status)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (video.status != "published") {
                                            Button(
                                                onClick = { onSetVideoStatus(video.id, "published") },
                                                colors = ButtonDefaults.buttonColors(containerColor = RoyalEmerald)
                                            ) { Text(tr(R.string.admin_approve)) }
                                        }
                                        if (video.status == "pending") {
                                            OutlinedButton(onClick = { onSetVideoStatus(video.id, "rejected") }) {
                                                Text(tr(R.string.admin_reject))
                                            }
                                        }
                                        if (video.status == "published") {
                                            OutlinedButton(onClick = { onSetVideoStatus(video.id, "removed") }) {
                                                Text(tr(R.string.admin_remove))
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = { onDeleteVideo(video) },
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = RoyalCrimson)
                                        ) { Text(tr(R.string.delete)) }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (channels.isEmpty()) {
                        item { EmptyStatePanel(title = tr(R.string.admin_no_channels), subtitle = "") }
                    } else {
                        items(channels, key = { "ac_${it.id}" }) { ch ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        ChannelAvatar(imageUrl = ch.avatarUrl, name = ch.name, size = 44.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(ch.name, style = MaterialTheme.typography.titleSmall)
                                                if (ch.verified) VerifiedBadge()
                                            }
                                            Text(
                                                text = "${ch.handle} · ${formatCompactCount(ch.subscribersCount)} ${tr(R.string.subscribers_suffix)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { onUpdateChannel(ch.id, !ch.verified, ch.suspended) }
                                        ) {
                                            Text(if (ch.verified) tr(R.string.admin_unverify) else tr(R.string.admin_verify))
                                        }
                                        Button(
                                            onClick = { onUpdateChannel(ch.id, ch.verified, !ch.suspended) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (ch.suspended) RoyalEmerald else RoyalCrimson
                                            )
                                        ) {
                                            Text(if (ch.suspended) tr(R.string.admin_unsuspend) else tr(R.string.admin_suspend))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            3 -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (reports.isEmpty()) {
                        item { EmptyStatePanel(title = tr(R.string.admin_no_reports), subtitle = "") }
                    } else {
                        items(reports, key = { "ar_${it.id}" }) { report ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = report.targetTitle,
                                            style = MaterialTheme.typography.titleSmall,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        StatusPill(status = report.status)
                                    }
                                    Text(
                                        text = "${report.targetType.uppercase()} · ${report.reason}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (report.details.isNotBlank()) {
                                        Text(
                                            text = report.details,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (report.status == "open") {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { onUpdateReportStatus(report.id, "resolved") },
                                                colors = ButtonDefaults.buttonColors(containerColor = RoyalEmerald)
                                            ) { Text(tr(R.string.admin_resolve)) }
                                            OutlinedButton(
                                                onClick = { onUpdateReportStatus(report.id, "dismissed") }
                                            ) { Text(tr(R.string.admin_dismiss)) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            4 -> {
                var annEn by remember(platformSettings) { mutableStateOf(platformSettings.announcementEn) }
                var annHi by remember(platformSettings) { mutableStateOf(platformSettings.announcementHi) }
                var uploadsEnabled by remember(platformSettings) { mutableStateOf(platformSettings.uploadsEnabled) }
                var autoApprove by remember(platformSettings) { mutableStateOf(platformSettings.autoApproveVideos) }

                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        OutlinedTextField(
                            value = annEn,
                            onValueChange = { if (it.length <= 300) annEn = it },
                            label = { Text(tr(R.string.admin_announcement_en)) },
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = annHi,
                            onValueChange = { if (it.length <= 300) annHi = it },
                            label = { Text(tr(R.string.admin_announcement_hi)) },
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(tr(R.string.admin_uploads_enabled), modifier = Modifier.weight(1f))
                            Switch(checked = uploadsEnabled, onCheckedChange = { uploadsEnabled = it })
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(tr(R.string.admin_auto_approve), modifier = Modifier.weight(1f))
                            Switch(checked = autoApprove, onCheckedChange = { autoApprove = it })
                        }
                    }
                    item {
                        Button(
                            enabled = !isBusy,
                            onClick = { onSaveSettings(annEn, annHi, uploadsEnabled, autoApprove) },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("admin_save_settings_button")
                        ) {
                            Text(tr(R.string.save))
                        }
                    }
                }
            }
        }
    }
}
