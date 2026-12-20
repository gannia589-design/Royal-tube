package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import com.example.R
import com.example.data.Channel
import com.example.data.PlatformSettings
import com.example.data.RoyalConstants
import com.example.data.UiState
import com.example.data.VideoItem
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MetricStatCard
import com.example.ui.components.StatusPill
import com.example.ui.components.VerifiedBadge
import com.example.ui.components.VideoThumbnailBox
import com.example.ui.theme.RoyalCrimson
import com.example.util.categoryDisplayName
import com.example.util.formatCompactCount
import com.example.util.isSafePlayableUrl
import com.example.util.tr

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatorStudioScreen(
    myChannel: Channel?,
    myVideosState: UiState<List<VideoItem>>,
    platformSettings: PlatformSettings,
    isBusy: Boolean,
    openUploadImmediately: Boolean,
    initialUploadKind: String,
    onConsumeUploadTrigger: () -> Unit,
    onSaveChannel: (name: String, handle: String, desc: String, category: String, avatar: String, banner: String, onDone: (Boolean) -> Unit) -> Unit,
    onPublishVideo: (title: String, desc: String, videoUrl: String, thumbUrl: String, category: String, lang: String, kind: String, durationSec: Long, tags: String, onDone: (Boolean) -> Unit) -> Unit,
    onUpdateVideo: (videoId: String, title: String, desc: String, thumbUrl: String, category: String, lang: String, kind: String, tags: String, onDone: (Boolean) -> Unit) -> Unit,
    onDeleteVideo: (VideoItem) -> Unit,
    onVideoClick: (String) -> Unit,
    onOpenChannel: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showChannelDialog by remember { mutableStateOf(false) }
    var showUploadSheet by remember { mutableStateOf(openUploadImmediately && myChannel != null) }
    var editingVideo by remember { mutableStateOf<VideoItem?>(null) }
    var pendingDeleteVideo by remember { mutableStateOf<VideoItem?>(null) }

    if (openUploadImmediately && myChannel != null && !showUploadSheet) {
        showUploadSheet = true
        onConsumeUploadTrigger()
    } else if (openUploadImmediately && myChannel == null) {
        onConsumeUploadTrigger()
    }

    val myVideos = (myVideosState as? UiState.Success)?.data.orEmpty()
    val totalLikes = remember(myVideos) { myVideos.sumOf { it.likesCount } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 840.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tr(R.string.studio_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                if (myChannel != null) {
                    OutlinedButton(
                        onClick = { showChannelDialog = true },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("studio_edit_channel_button")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(tr(R.string.edit))
                    }
                }
            }
        }

        if (myChannel == null) {
            item(key = "no_channel") {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    EmptyStatePanel(
                        title = tr(R.string.studio_no_channel_title),
                        subtitle = tr(R.string.studio_no_channel_subtitle),
                        icon = Icons.Outlined.Movie,
                        actionLabel = tr(R.string.studio_create_channel),
                        onAction = { showChannelDialog = true }
                    )
                }
            }
        } else {
            item(key = "channel_banner") {
                Card(
                    onClick = { onOpenChannel(myChannel.id) },
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        ChannelAvatar(
                            imageUrl = myChannel.avatarUrl,
                            name = myChannel.name,
                            size = 56.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = myChannel.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (myChannel.verified) VerifiedBadge()
                            }
                            Text(
                                text = "${myChannel.handle} · ${categoryDisplayName(myChannel.category)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Creator KPI Metrics Grid
            item(key = "kpi_grid") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricStatCard(
                            label = tr(R.string.subs_label),
                            value = formatCompactCount(myChannel.subscribersCount),
                            icon = Icons.Filled.People,
                            modifier = Modifier.weight(1f)
                        )
                        MetricStatCard(
                            label = tr(R.string.videos_label),
                            value = formatCompactCount(myChannel.videosCount),
                            icon = Icons.Filled.PlayArrow,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricStatCard(
                            label = tr(R.string.views_label),
                            value = formatCompactCount(myChannel.totalViews),
                            icon = Icons.Filled.Visibility,
                            modifier = Modifier.weight(1f)
                        )
                        MetricStatCard(
                            label = tr(R.string.likes_label),
                            value = formatCompactCount(totalLikes),
                            icon = Icons.Filled.Favorite,
                            accent = RoyalCrimson,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Primary Upload Action
            item(key = "upload_cta") {
                if (!platformSettings.uploadsEnabled) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = tr(R.string.uploads_disabled_notice),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    Button(
                        onClick = { showUploadSheet = true },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("studio_upload_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(tr(R.string.studio_upload_video), style = MaterialTheme.typography.titleSmall)
                    }
                }
            }

            item(key = "content_title") {
                Text(
                    text = tr(R.string.studio_my_content),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            if (myVideos.isEmpty()) {
                item(key = "no_content") {
                    EmptyStatePanel(
                        title = tr(R.string.empty_videos_title),
                        subtitle = tr(R.string.studio_no_content)
                    )
                }
            } else {
                items(myVideos, key = { "mv_${it.id}" }) { video ->
                    Card(
                        onClick = { onVideoClick(video.id) },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            VideoThumbnailBox(
                                thumbnailUrl = video.thumbnailUrl,
                                durationSec = video.durationSec,
                                kind = video.kind,
                                contentDescription = video.title,
                                modifier = Modifier
                                    .width(104.dp)
                                    .height(64.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = video.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    StatusPill(status = video.status)
                                    Text(
                                        text = "${formatCompactCount(video.viewsCount)} ${tr(R.string.views_suffix)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Column {
                                IconButton(onClick = { editingVideo = video }) {
                                    Icon(Icons.Filled.Edit, contentDescription = tr(R.string.edit), modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = { pendingDeleteVideo = video }) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = tr(R.string.delete),
                                        tint = RoyalCrimson,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showChannelDialog) {
        ChannelEditorDialog(
            initialChannel = myChannel,
            isBusy = isBusy,
            onDismiss = { showChannelDialog = false },
            onSave = { name, handle, desc, cat, avatar, banner ->
                onSaveChannel(name, handle, desc, cat, avatar, banner) { ok ->
                    if (ok) showChannelDialog = false
                }
            }
        )
    }

    if (showUploadSheet && myChannel != null) {
        ModalBottomSheet(
            onDismissRequest = { showUploadSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ) {
            VideoFormSheetContent(
                existingVideo = null,
                initialKind = initialUploadKind,
                autoApprove = platformSettings.autoApproveVideos,
                isBusy = isBusy,
                onDismiss = { showUploadSheet = false },
                onSubmitPublish = { title, desc, url, thumb, cat, lang, kind, dur, tags ->
                    onPublishVideo(title, desc, url, thumb, cat, lang, kind, dur, tags) { ok ->
                        if (ok) showUploadSheet = false
                    }
                },
                onSubmitEdit = { _, _, _, _, _, _, _ -> }
            )
        }
    }

    editingVideo?.let { video ->
        ModalBottomSheet(
            onDismissRequest = { editingVideo = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ) {
            VideoFormSheetContent(
                existingVideo = video,
                initialKind = video.kind,
                autoApprove = platformSettings.autoApproveVideos,
                isBusy = isBusy,
                onDismiss = { editingVideo = null },
                onSubmitPublish = { _, _, _, _, _, _, _, _, _ -> },
                onSubmitEdit = { title, desc, thumb, cat, lang, kind, tags ->
                    onUpdateVideo(video.id, title, desc, thumb, cat, lang, kind, tags) { ok ->
                        if (ok) editingVideo = null
                    }
                }
            )
        }
    }

    pendingDeleteVideo?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteVideo = null },
            title = { Text(tr(R.string.delete)) },
            text = { Text(target.title) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteVideo(target)
                        pendingDeleteVideo = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalCrimson)
                ) { Text(tr(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteVideo = null }) { Text(tr(R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun ChannelEditorDialog(
    initialChannel: Channel?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (name: String, handle: String, desc: String, category: String, avatar: String, banner: String) -> Unit
) {
    var name by remember { mutableStateOf(initialChannel?.name ?: "") }
    var handle by remember { mutableStateOf(initialChannel?.handle ?: "@") }
    var description by remember { mutableStateOf(initialChannel?.description ?: "") }
    var category by remember { mutableStateOf(initialChannel?.category ?: RoyalConstants.CATEGORIES.first()) }
    var avatarUrl by remember { mutableStateOf(initialChannel?.avatarUrl ?: "") }
    var bannerUrl by remember { mutableStateOf(initialChannel?.bannerUrl ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
            Text(
                if (initialChannel == null) tr(R.string.create_channel_title)
                else tr(R.string.edit_channel_title)
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 60) name = it },
                    label = { Text(tr(R.string.channel_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("channel_name_input")
                )
                OutlinedTextField(
                    value = handle,
                    onValueChange = { if (it.length <= 32) handle = it },
                    label = { Text(tr(R.string.channel_handle_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 500) description = it },
                    label = { Text(tr(R.string.channel_desc_label)) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(tr(R.string.category_label), style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(RoyalConstants.CATEGORIES) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(categoryDisplayName(cat)) }
                        )
                    }
                }
                OutlinedTextField(
                    value = avatarUrl,
                    onValueChange = { if (it.length <= 1000) avatarUrl = it },
                    label = { Text(tr(R.string.channel_avatar_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bannerUrl,
                    onValueChange = { if (it.length <= 1000) bannerUrl = it },
                    label = { Text(tr(R.string.channel_banner_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy && name.trim().length >= 2,
                onClick = { onSave(name, handle, description, category, avatarUrl, bannerUrl) },
                modifier = Modifier.testTag("save_channel_button")
            ) {
                Text(tr(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr(R.string.cancel)) }
        }
    )
}

@Composable
private fun VideoFormSheetContent(
    existingVideo: VideoItem?,
    initialKind: String,
    autoApprove: Boolean,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmitPublish: (title: String, desc: String, videoUrl: String, thumbUrl: String, category: String, lang: String, kind: String, durationSec: Long, tags: String) -> Unit,
    onSubmitEdit: (title: String, desc: String, thumbUrl: String, category: String, lang: String, kind: String, tags: String) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf(existingVideo?.title ?: "") }
    var description by remember { mutableStateOf(existingVideo?.description ?: "") }
    var videoUrl by remember { mutableStateOf(existingVideo?.videoUrl ?: "") }
    var thumbnailUrl by remember { mutableStateOf(existingVideo?.thumbnailUrl ?: "") }
    var category by remember { mutableStateOf(existingVideo?.category ?: RoyalConstants.CATEGORIES.first()) }
    var videoLang by remember { mutableStateOf(existingVideo?.language ?: "en") }
    var kind by remember { mutableStateOf(existingVideo?.kind ?: initialKind) }
    var durationText by remember { mutableStateOf(if ((existingVideo?.durationSec ?: 0L) > 0L) existingVideo!!.durationSec.toString() else "") }
    var tags by remember { mutableStateOf(existingVideo?.tags?.joinToString(", ") ?: "") }
    var localError by remember { mutableStateOf<String?>(null) }

    // Zero-permission Android Photo Picker for Video selection (Play Policy compliant)
    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Non-persistable picker grant still works in-session
            }
            videoUrl = uri.toString()
            localError = null
        }
    }

    val titleErr = tr(R.string.error_title_short)
    val urlErr = tr(R.string.error_url_invalid)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (existingVideo == null) tr(R.string.upload_title) else tr(R.string.edit_video_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        if (existingVideo == null) {
            OutlinedButton(
                onClick = {
                    videoPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                    )
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("pick_device_video_button")
            ) {
                Icon(Icons.Filled.VideoFile, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    if (videoUrl.startsWith("content://")) tr(R.string.device_video_selected)
                    else tr(R.string.pick_device_video)
                )
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = tr(R.string.storage_cloud_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(10.dp)
                )
            }
            OutlinedTextField(
                value = videoUrl,
                onValueChange = { videoUrl = it; localError = null },
                label = { Text(tr(R.string.video_url_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("video_url_input")
            )
        }

        OutlinedTextField(
            value = title,
            onValueChange = { if (it.length <= 120) title = it; localError = null },
            label = { Text(tr(R.string.video_title_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("video_title_input")
        )
        OutlinedTextField(
            value = description,
            onValueChange = { if (it.length <= 2000) description = it },
            label = { Text(tr(R.string.video_desc_label)) },
            maxLines = 3,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = thumbnailUrl,
            onValueChange = { if (it.length <= 1000) thumbnailUrl = it },
            label = { Text(tr(R.string.thumb_url_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        // Format selector (Video vs Short)
        Text(tr(R.string.format_label), style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = kind == "video",
                onClick = { kind = "video" },
                label = { Text(tr(R.string.format_video)) }
            )
            FilterChip(
                selected = kind == "short",
                onClick = { kind = "short" },
                label = { Text(tr(R.string.format_short)) }
            )
        }

        // Language selector
        Text(tr(R.string.language_label), style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("en" to tr(R.string.language_english), "hi" to tr(R.string.language_hindi), "both" to "EN+HI").forEach { (code, label) ->
                FilterChip(
                    selected = videoLang == code,
                    onClick = { videoLang = code },
                    label = { Text(label) }
                )
            }
        }

        // Category selector
        Text(tr(R.string.category_label), style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(RoyalConstants.CATEGORIES) { cat ->
                FilterChip(
                    selected = category == cat,
                    onClick = { category = cat },
                    label = { Text(categoryDisplayName(cat)) }
                )
            }
        }

        if (existingVideo == null) {
            OutlinedTextField(
                value = durationText,
                onValueChange = { durationText = it.filter { ch -> ch.isDigit() }.take(5) },
                label = { Text(tr(R.string.duration_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        OutlinedTextField(
            value = tags,
            onValueChange = { tags = it },
            label = { Text(tr(R.string.tags_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        localError?.let { err ->
            Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                Text(tr(R.string.cancel))
            }
            Button(
                enabled = !isBusy,
                onClick = {
                    if (title.trim().length < 2) {
                        localError = titleErr
                        return@Button
                    }
                    if (existingVideo == null) {
                        if (!isSafePlayableUrl(videoUrl)) {
                            localError = urlErr
                            return@Button
                        }
                        onSubmitPublish(
                            title,
                            description,
                            videoUrl,
                            thumbnailUrl,
                            category,
                            videoLang,
                            kind,
                            durationText.toLongOrNull() ?: 0L,
                            tags
                        )
                    } else {
                        onSubmitEdit(title, description, thumbnailUrl, category, videoLang, kind, tags)
                    }
                },
                shape = RoundedCornerShape(50),
                modifier = Modifier.weight(2f).testTag("publish_video_button")
            ) {
                Text(
                    when {
                        existingVideo != null -> tr(R.string.save)
                        autoApprove -> tr(R.string.publish)
                        else -> tr(R.string.submit_for_review)
                    }
                )
            }
        }
    }
}
