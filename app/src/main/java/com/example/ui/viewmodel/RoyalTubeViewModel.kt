package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Channel
import com.example.data.LibraryVideoEntry
import com.example.data.ModerationReport
import com.example.data.PlatformSettings
import com.example.data.PreferencesManager
import com.example.data.RoyalTubeRepository
import com.example.data.SubscriptionItem
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.VideoItem
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class RoyalTubeViewModel(
    private val repository: RoyalTubeRepository,
    private val preferencesManager: PreferencesManager,
    val currentUserId: String,
    initialLanguage: String
) : ViewModel() {

    private companion object {
        const val TAG = "RoyalTubeVM"
        const val STOP_TIMEOUT_MS = 5000L
    }

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow("All")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(initialLanguage)
                .onFailure { Log.w(TAG, "Profile sync warning: ${it.message}") }
            _isAdmin.value = repository.checkIsAdmin()
        }
    }

    private fun <T> Flow<T>.toUiStateFlow(initial: UiState<T> = UiState.Loading): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Stream error", rootError)
                emit(UiState.Error(rootError.message ?: "Unable to load data"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = initial
            )

    val userProfile: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .catch { error ->
            val fs = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fs == null && error is CancellationException) throw error
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val platformSettings: StateFlow<PlatformSettings> = repository.observePlatformSettings()
        .catch { error ->
            val fs = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fs == null && error is CancellationException) throw error
            emit(PlatformSettings())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), PlatformSettings())

    val publishedVideosState: StateFlow<UiState<List<VideoItem>>> =
        repository.observePublishedVideos().toUiStateFlow()

    val myChannel: StateFlow<Channel?> = repository.observeChannel(currentUserId)
        .catch { error ->
            val fs = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fs == null && error is CancellationException) throw error
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val myVideosState: StateFlow<UiState<List<VideoItem>>> =
        repository.observeMyVideos(currentUserId).toUiStateFlow()

    val publicChannelsState: StateFlow<UiState<List<Channel>>> =
        repository.observePublicChannels().toUiStateFlow()

    val subscriptions: StateFlow<List<SubscriptionItem>> = repository.observeSubscriptions(currentUserId)
        .catch { error ->
            val fs = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fs == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val likedVideos: StateFlow<List<LibraryVideoEntry>> = repository.observeLikedVideos(currentUserId)
        .catch { error ->
            val fs = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fs == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val watchHistory: StateFlow<List<LibraryVideoEntry>> = repository.observeWatchHistory(currentUserId)
        .catch { error ->
            val fs = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fs == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    // Derived filtered lists for Home & Shorts
    val filteredLongVideos: StateFlow<UiState<List<VideoItem>>> = combine(
        publishedVideosState,
        _searchQuery,
        _selectedCategory
    ) { state, query, category ->
        when (state) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> state
            is UiState.Success -> {
                val q = query.trim().lowercase()
                val filtered = state.data.filter { video ->
                    video.kind == "video" &&
                        (category == "All" || video.category == category) &&
                        (q.isEmpty() ||
                            video.title.lowercase().contains(q) ||
                            video.channelName.lowercase().contains(q) ||
                            video.description.lowercase().contains(q) ||
                            video.tags.any { it.lowercase().contains(q) })
                }
                UiState.Success(filtered)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val shortsVideos: StateFlow<UiState<List<VideoItem>>> = publishedVideosState.map { state ->
        when (state) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> state
            is UiState.Success -> UiState.Success(state.data.filter { it.kind == "short" })
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    // Admin Streams (only attached when verified admin!)
    val adminVideosState: StateFlow<UiState<List<VideoItem>>> = _isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAllVideosAdmin().map<List<VideoItem>, UiState<List<VideoItem>>> { UiState.Success(it) }
            else flowOf(UiState.Success(emptyList()))
        }
        .catch { error ->
            val fs = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fs == null && error is CancellationException) throw error
            emit(UiState.Error((fs ?: error).message ?: "Admin videos error"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val adminChannelsState: StateFlow<UiState<List<Channel>>> = _isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAllChannelsAdmin().map<List<Channel>, UiState<List<Channel>>> { UiState.Success(it) }
            else flowOf(UiState.Success(emptyList()))
        }
        .catch { error ->
            val fs = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fs == null && error is CancellationException) throw error
            emit(UiState.Error((fs ?: error).message ?: "Admin channels error"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val adminReportsState: StateFlow<UiState<List<ModerationReport>>> = _isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAllReportsAdmin().map<List<ModerationReport>, UiState<List<ModerationReport>>> { UiState.Success(it) }
            else flowOf(UiState.Success(emptyList()))
        }
        .catch { error ->
            val fs = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fs == null && error is CancellationException) throw error
            emit(UiState.Error((fs ?: error).message ?: "Admin reports error"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectCategory(category: String) {
        _selectedCategory.value = category
    }

    fun setLanguage(languageCode: String) {
        viewModelScope.launch {
            preferencesManager.setLanguage(languageCode)
            repository.updateUserLanguage(languageCode)
        }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch {
            preferencesManager.setDarkTheme(enabled)
        }
    }

    fun saveChannel(
        name: String,
        handle: String,
        description: String,
        category: String,
        avatarUrl: String,
        bannerUrl: String,
        successMessage: String,
        onComplete: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveMyChannel(
                existingChannel = myChannel.value,
                name = name,
                handle = handle,
                description = description,
                category = category,
                avatarUrl = avatarUrl,
                bannerUrl = bannerUrl
            )
            _isBusy.value = false
            result.onSuccess {
                _events.tryEmit(successMessage)
                onComplete(true)
            }.onFailure {
                _events.tryEmit(it.message ?: "Failed to save channel")
                onComplete(false)
            }
        }
    }

    fun publishVideo(
        title: String,
        description: String,
        videoUrl: String,
        thumbnailUrl: String,
        category: String,
        language: String,
        kind: String,
        durationSec: Long,
        tagsCsv: String,
        successMessage: String,
        onComplete: (Boolean) -> Unit
    ) {
        val channel = myChannel.value
        if (channel == null) {
            _events.tryEmit("Create a channel first.")
            onComplete(false)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val autoApprove = platformSettings.value.autoApproveVideos
            val result = repository.publishVideo(
                channel = channel,
                title = title,
                description = description,
                videoUrl = videoUrl,
                thumbnailUrl = thumbnailUrl,
                category = category,
                language = language,
                kind = kind,
                durationSec = durationSec,
                tagsCsv = tagsCsv,
                autoApprove = autoApprove
            )
            _isBusy.value = false
            result.onSuccess {
                _events.tryEmit(successMessage)
                onComplete(true)
            }.onFailure {
                _events.tryEmit(it.message ?: "Failed to publish video")
                onComplete(false)
            }
        }
    }

    fun updateVideoMetadata(
        videoId: String,
        title: String,
        description: String,
        thumbnailUrl: String,
        category: String,
        language: String,
        kind: String,
        tagsCsv: String,
        successMessage: String,
        onComplete: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateVideoMetadata(
                videoId = videoId,
                title = title,
                description = description,
                thumbnailUrl = thumbnailUrl,
                category = category,
                language = language,
                kind = kind,
                tagsCsv = tagsCsv
            )
            _isBusy.value = false
            result.onSuccess {
                _events.tryEmit(successMessage)
                onComplete(true)
            }.onFailure {
                _events.tryEmit(it.message ?: "Failed to update video")
                onComplete(false)
            }
        }
    }

    fun deleteVideo(video: VideoItem, decrementChannelCount: Boolean, successMessage: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteVideo(video, decrementChannelCount)
                .onSuccess { _events.tryEmit(successMessage) }
                .onFailure { _events.tryEmit(it.message ?: "Delete failed") }
            _isBusy.value = false
        }
    }

    fun toggleLike(video: VideoItem) {
        val currentlyLiked = likedVideos.value.any { it.videoId == video.id }
        viewModelScope.launch {
            repository.toggleLike(video, currentlyLiked)
                .onFailure { _events.tryEmit(it.message ?: "Could not update like") }
        }
    }

    fun toggleSubscribe(channelId: String, channelName: String, channelAvatarUrl: String) {
        val currentlySubscribed = subscriptions.value.any { it.channelId == channelId }
        viewModelScope.launch {
            repository.toggleSubscribe(channelId, channelName, channelAvatarUrl, currentlySubscribed)
                .onFailure { _events.tryEmit(it.message ?: "Could not update subscription") }
        }
    }

    fun recordView(video: VideoItem) {
        viewModelScope.launch {
            repository.recordVideoView(video)
        }
    }

    fun submitReport(
        targetType: String,
        targetId: String,
        targetTitle: String,
        reason: String,
        details: String,
        successMessage: String
    ) {
        viewModelScope.launch {
            repository.submitReport(targetType, targetId, targetTitle, reason, details)
                .onSuccess { _events.tryEmit(successMessage) }
                .onFailure { _events.tryEmit(it.message ?: "Failed to submit report") }
        }
    }

    // Admin actions
    fun adminSetVideoStatus(videoId: String, newStatus: String) {
        viewModelScope.launch {
            repository.adminSetVideoStatus(videoId, newStatus)
                .onFailure { _events.tryEmit(it.message ?: "Failed to update status") }
        }
    }

    fun adminUpdateChannel(channelId: String, verified: Boolean, suspended: Boolean) {
        viewModelScope.launch {
            repository.adminUpdateChannel(channelId, verified, suspended)
                .onFailure { _events.tryEmit(it.message ?: "Failed to update channel") }
        }
    }

    fun adminUpdateReportStatus(reportId: String, newStatus: String) {
        viewModelScope.launch {
            repository.adminUpdateReportStatus(reportId, newStatus)
                .onFailure { _events.tryEmit(it.message ?: "Failed to update report") }
        }
    }

    fun adminSavePlatformSettings(
        announcementEn: String,
        announcementHi: String,
        uploadsEnabled: Boolean,
        autoApproveVideos: Boolean,
        successMessage: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.savePlatformSettings(
                announcementEn = announcementEn,
                announcementHi = announcementHi,
                uploadsEnabled = uploadsEnabled,
                autoApproveVideos = autoApproveVideos
            ).onSuccess {
                _events.tryEmit(successMessage)
            }.onFailure {
                _events.tryEmit(it.message ?: "Failed to save settings")
            }
            _isBusy.value = false
        }
    }

    fun observeChannel(channelId: String): Flow<Channel?> = repository.observeChannel(channelId)
}
