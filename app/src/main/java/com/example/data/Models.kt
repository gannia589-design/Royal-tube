package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

object RoyalConstants {
    const val BOOTSTRAPPED_ADMIN_EMAIL = "gannia589@gmail.com"
    const val PLATFORM_SETTINGS_DOC_ID = "platform"

    val CATEGORIES = listOf(
        "Entertainment",
        "Music",
        "Gaming",
        "Education",
        "Tech",
        "Vlogs",
        "Sports",
        "News",
        "Comedy",
        "Cinema"
    )

    val HOME_CATEGORIES = listOf("All") + CATEGORIES

    val VIDEO_LANGUAGES = listOf("en", "hi", "both")
    val VIDEO_KINDS = listOf("video", "short")
    val REPORT_REASONS = listOf("Spam or misleading", "Harassment or abuse", "Copyright concern", "Inappropriate content")
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val language: String = "en",
    val role: String = "user",
    val suspended: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Channel(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val handle: String = "",
    val description: String = "",
    val category: String = "Entertainment",
    val avatarUrl: String = "",
    val bannerUrl: String = "",
    val verified: Boolean = false,
    val suspended: Boolean = false,
    val subscribersCount: Long = 0L,
    val videosCount: Long = 0L,
    val totalViews: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VideoItem(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val channelId: String = "",
    val channelName: String = "",
    val channelAvatarUrl: String = "",
    val title: String = "",
    val description: String = "",
    val videoUrl: String = "",
    val thumbnailUrl: String = "",
    val category: String = "Entertainment",
    val language: String = "en",
    val kind: String = "video",
    val durationSec: Long = 0L,
    val status: String = "published",
    val tags: List<String> = emptyList(),
    val viewsCount: Long = 0L,
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val reportsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VideoComment(
    @DocumentId val id: String = "",
    val videoId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorPhotoUrl: String = "",
    val text: String = "",
    val likesCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SubscriptionItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val channelId: String = "",
    val channelName: String = "",
    val channelAvatarUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LibraryVideoEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val videoId: String = "",
    val videoTitle: String = "",
    val thumbnailUrl: String = "",
    val channelName: String = "",
    val kind: String = "video",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ModerationReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val targetType: String = "video",
    val targetId: String = "",
    val targetTitle: String = "",
    val reason: String = "",
    val details: String = "",
    val status: String = "open",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlatformSettings(
    @DocumentId val id: String = "",
    val announcementEn: String = "",
    val announcementHi: String = "",
    val uploadsEnabled: Boolean = true,
    val autoApproveVideos: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
