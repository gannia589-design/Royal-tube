package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.RoyalTubeRepository
import com.example.data.UiState
import com.example.data.VideoComment
import com.example.data.VideoItem
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class VideoDetailViewModel(
    private val repository: RoyalTubeRepository,
    private val videoId: String
) : ViewModel() {

    private companion object {
        const val TAG = "VideoDetailVM"
        const val STOP_TIMEOUT_MS = 5000L
    }

    private var viewRecorded = false

    val videoState: StateFlow<UiState<VideoItem?>> = repository.observeVideoById(videoId)
        .map<VideoItem?, UiState<VideoItem?>> { UiState.Success(it) }
        .catch { error ->
            val fs = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fs == null && error is CancellationException) throw error
            Log.w(TAG, "Video stream error", fs ?: error)
            emit(UiState.Error((fs ?: error).message ?: "Failed to load video"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val commentsState: StateFlow<UiState<List<VideoComment>>> = repository.observeComments(videoId)
        .map<List<VideoComment>, UiState<List<VideoComment>>> { UiState.Success(it) }
        .catch { error ->
            val fs = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fs == null && error is CancellationException) throw error
            Log.w(TAG, "Comments stream error", fs ?: error)
            emit(UiState.Error((fs ?: error).message ?: "Failed to load comments"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val _commentSending = MutableStateFlow(false)
    val commentSending: StateFlow<Boolean> = _commentSending.asStateFlow()

    fun markViewedOnce(video: VideoItem) {
        if (viewRecorded) return
        viewRecorded = true
        viewModelScope.launch {
            repository.recordVideoView(video)
        }
    }

    fun sendComment(
        text: String,
        authorName: String,
        authorPhotoUrl: String,
        onError: (String) -> Unit,
        onSuccess: () -> Unit
    ) {
        if (text.isBlank()) return
        viewModelScope.launch {
            _commentSending.value = true
            repository.addComment(videoId, text, authorName, authorPhotoUrl)
                .onSuccess { onSuccess() }
                .onFailure { onError(it.message ?: "Failed to post comment") }
            _commentSending.value = false
        }
    }

    fun deleteComment(commentId: String, onError: (String) -> Unit) {
        viewModelScope.launch {
            repository.deleteComment(videoId, commentId)
                .onFailure { onError(it.message ?: "Failed to delete comment") }
        }
    }
}
