package com.example.data

import com.example.util.isSafeImageUrl
import com.example.util.isSafePlayableUrl
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class RoyalTubeRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun isBootstrappedAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified && user.email == RoyalConstants.BOOTSTRAPPED_ADMIN_EMAIL
    }

    private fun <T> Flow<T>.logAndRethrow(
        uid: String,
        operationType: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    // --- USER PROFILE & ADMIN CHECK ---

    suspend fun ensureUserProfile(preferredLanguage: String): Result<UserProfile> {
        var path = "users"
        return try {
            val user = auth.currentUser
                ?: return Result.failure(IllegalStateException("Not signed in"))
            val uid = user.uid
            val safeLang = if (preferredLanguage == "hi") "hi" else "en"
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val safeEmail = user.email?.takeIf { it.contains("@") && it.length in 3..160 }
                    ?: "$uid@users.royaltube.app"
                val safeName = (user.displayName?.trim().takeUnless { it.isNullOrEmpty() }
                    ?: safeEmail.substringBefore("@"))
                    .take(80)
                val safePhoto = user.photoUrl?.toString()?.takeIf {
                    it.startsWith("https://", ignoreCase = true) && it.length <= 1000
                }
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "email" to safeEmail,
                    "displayName" to safeName,
                    "language" to safeLang,
                    "role" to "user",
                    "suspended" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safePhoto != null) payload["photoUrl"] = safePhoto
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val freshName = user.displayName?.trim()?.take(80)
                if (!freshName.isNullOrEmpty()) updates["displayName"] = freshName
                val freshPhoto = user.photoUrl?.toString()?.takeIf {
                    it.startsWith("https://", ignoreCase = true) && it.length <= 1000
                }
                if (freshPhoto != null) updates["photoUrl"] = freshPhoto
                docRef.update(updates).await()
            }
            val updated = docRef.get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: UserProfile(userId = uid)
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user profile read" }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logAndRethrow(uid, OperationType.GET, path)
        )
    }

    suspend fun updateUserLanguage(languageCode: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val safeLang = if (languageCode == "hi") "hi" else "en"
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            docRef.update(
                mapOf(
                    "language" to safeLang,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun checkIsAdmin(): Boolean {
        if (isBootstrappedAdmin()) return true
        val uid = auth.currentUser?.uid ?: return false
        return try {
            val snap = db.collection("admins").document(uid).get().await()
            snap.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    // --- PLATFORM SETTINGS ---

    fun observePlatformSettings(): Flow<PlatformSettings> = flow {
        val uid = requireUserId()
        val path = "adminSettings/${RoyalConstants.PLATFORM_SETTINGS_DOC_ID}"
        emitAll(
            db.collection("adminSettings")
                .document(RoyalConstants.PLATFORM_SETTINGS_DOC_ID)
                .snapshots()
                .map { snap ->
                    snap.toObject(
                        PlatformSettings::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: PlatformSettings()
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    emit(PlatformSettings())
                }
        )
    }

    suspend fun savePlatformSettings(
        announcementEn: String,
        announcementHi: String,
        uploadsEnabled: Boolean,
        autoApproveVideos: Boolean
    ): Result<Unit> {
        val path = "adminSettings/${RoyalConstants.PLATFORM_SETTINGS_DOC_ID}"
        return try {
            requireUserId()
            val payload = mapOf(
                "announcementEn" to announcementEn.trim().take(300),
                "announcementHi" to announcementHi.trim().take(300),
                "uploadsEnabled" to uploadsEnabled,
                "autoApproveVideos" to autoApproveVideos,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("adminSettings")
                .document(RoyalConstants.PLATFORM_SETTINGS_DOC_ID)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- CHANNELS ---

    fun observeChannel(channelId: String): Flow<Channel?> = flow {
        val uid = requireUserId()
        val path = "channels/$channelId"
        emitAll(
            db.collection("channels").document(channelId)
                .snapshots()
                .map { snap ->
                    snap.toObject(Channel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logAndRethrow(uid, OperationType.GET, path)
        )
    }

    fun observePublicChannels(): Flow<List<Channel>> = flow {
        val uid = requireUserId()
        val path = "channels"
        emitAll(
            db.collection("channels")
                .whereEqualTo("suspended", false)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Channel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.subscribersCount }
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observeAllChannelsAdmin(): Flow<List<Channel>> = flow {
        val uid = requireUserId()
        val path = "channels"
        emitAll(
            db.collection("channels")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Channel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    suspend fun saveMyChannel(
        existingChannel: Channel?,
        name: String,
        handle: String,
        description: String,
        category: String,
        avatarUrl: String,
        bannerUrl: String
    ): Result<Unit> {
        var path = "channels"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim()
            val cleanHandleRaw = handle.trim().removePrefix("@").replace(Regex("[^a-zA-Z0-9_.]"), "")
            val cleanHandle = "@${cleanHandleRaw.ifEmpty { "creator" }}".take(32)
            val cleanDesc = description.trim().take(500)
            val cleanCategory = if (category in RoyalConstants.CATEGORIES) category else "Entertainment"
            val cleanAvatar = avatarUrl.trim()
            val cleanBanner = bannerUrl.trim()

            require(cleanName.length in 2..60) { "Channel name must be 2–60 characters." }
            require(cleanHandle.length in 2..32) { "Handle must be 2–32 characters." }
            require(isSafeImageUrl(cleanAvatar)) { "Avatar URL must start with https://" }
            require(isSafeImageUrl(cleanBanner)) { "Banner URL must start with https://" }

            val docRef = db.collection("channels").document(uid)
            path = docRef.path

            if (existingChannel == null) {
                val payload = mutableMapOf<String, Any>(
                    "ownerId" to uid,
                    "name" to cleanName,
                    "handle" to cleanHandle,
                    "description" to cleanDesc,
                    "category" to cleanCategory,
                    "avatarUrl" to cleanAvatar,
                    "bannerUrl" to cleanBanner,
                    "verified" to false,
                    "suspended" to false,
                    "subscribersCount" to 0L,
                    "videosCount" to 0L,
                    "totalViews" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val updates = mapOf<String, Any>(
                    "name" to cleanName,
                    "handle" to cleanHandle,
                    "description" to cleanDesc,
                    "category" to cleanCategory,
                    "avatarUrl" to cleanAvatar,
                    "bannerUrl" to cleanBanner,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateChannel(
        channelId: String,
        verified: Boolean,
        suspended: Boolean
    ): Result<Unit> {
        val path = "channels/$channelId"
        return try {
            requireUserId()
            db.collection("channels").document(channelId).update(
                mapOf(
                    "verified" to verified,
                    "suspended" to suspended,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- VIDEOS & SHORTS ---

    fun observePublishedVideos(): Flow<List<VideoItem>> = flow {
        val uid = requireUserId()
        val path = "videos"
        emitAll(
            db.collection("videos")
                .whereEqualTo("status", "published")
                .snapshots()
                .map { snap ->
                    snap.toObjects(VideoItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observeMyVideos(ownerId: String): Flow<List<VideoItem>> = flow {
        val uid = requireUserId()
        check(uid == ownerId) { "Refusing cross-user creator list read" }
        val path = "videos"
        emitAll(
            db.collection("videos")
                .whereEqualTo("ownerId", ownerId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(VideoItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observeAllVideosAdmin(): Flow<List<VideoItem>> = flow {
        val uid = requireUserId()
        val path = "videos"
        emitAll(
            db.collection("videos")
                .snapshots()
                .map { snap ->
                    snap.toObjects(VideoItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observeVideoById(videoId: String): Flow<VideoItem?> = flow {
        val uid = requireUserId()
        val path = "videos/$videoId"
        emitAll(
            db.collection("videos").document(videoId)
                .snapshots()
                .map { snap ->
                    snap.toObject(VideoItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logAndRethrow(uid, OperationType.GET, path)
        )
    }

    suspend fun publishVideo(
        channel: Channel,
        title: String,
        description: String,
        videoUrl: String,
        thumbnailUrl: String,
        category: String,
        language: String,
        kind: String,
        durationSec: Long,
        tagsCsv: String,
        autoApprove: Boolean
    ): Result<String> {
        var path = "videos"
        return try {
            val uid = requireUserId()
            check(channel.ownerId == uid) { "Channel ownership mismatch." }
            val cleanTitle = title.trim()
            val cleanDesc = description.trim().take(2000)
            val cleanVideoUrl = videoUrl.trim()
            val cleanThumb = thumbnailUrl.trim()
            val cleanCategory = if (category in RoyalConstants.CATEGORIES) category else "Entertainment"
            val cleanLang = if (language in RoyalConstants.VIDEO_LANGUAGES) language else "en"
            val cleanKind = if (kind in RoyalConstants.VIDEO_KINDS) kind else "video"
            val cleanDuration = durationSec.coerceIn(0L, 86400L)
            val cleanTags = tagsCsv.split(",")
                .map { it.trim().take(32) }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(10)

            require(cleanTitle.length in 2..120) { "Title must be 2–120 characters." }
            require(isSafePlayableUrl(cleanVideoUrl)) { "Video URL must start with https:// or be picked from device." }
            require(isSafeImageUrl(cleanThumb)) { "Thumbnail URL must start with https://" }

            val videoRef = db.collection("videos").document()
            val channelRef = db.collection("channels").document(uid)
            path = videoRef.path

            val initialStatus = if (autoApprove) "published" else "pending"
            val payload = mapOf<String, Any>(
                "ownerId" to uid,
                "channelId" to uid,
                "channelName" to channel.name.take(60),
                "channelAvatarUrl" to channel.avatarUrl.take(1000),
                "title" to cleanTitle,
                "description" to cleanDesc,
                "videoUrl" to cleanVideoUrl,
                "thumbnailUrl" to cleanThumb,
                "category" to cleanCategory,
                "language" to cleanLang,
                "kind" to cleanKind,
                "durationSec" to cleanDuration,
                "status" to initialStatus,
                "tags" to cleanTags,
                "viewsCount" to 0L,
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "reportsCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(videoRef, payload)
            batch.update(
                channelRef,
                mapOf(
                    "videosCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(videoRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateVideoMetadata(
        videoId: String,
        title: String,
        description: String,
        thumbnailUrl: String,
        category: String,
        language: String,
        kind: String,
        tagsCsv: String
    ): Result<Unit> {
        val path = "videos/$videoId"
        return try {
            requireUserId()
            val cleanTitle = title.trim()
            val cleanDesc = description.trim().take(2000)
            val cleanThumb = thumbnailUrl.trim()
            val cleanCategory = if (category in RoyalConstants.CATEGORIES) category else "Entertainment"
            val cleanLang = if (language in RoyalConstants.VIDEO_LANGUAGES) language else "en"
            val cleanKind = if (kind in RoyalConstants.VIDEO_KINDS) kind else "video"
            val cleanTags = tagsCsv.split(",")
                .map { it.trim().take(32) }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(10)

            require(cleanTitle.length in 2..120) { "Title must be 2–120 characters." }
            require(isSafeImageUrl(cleanThumb)) { "Thumbnail URL must start with https://" }

            db.collection("videos").document(videoId).update(
                mapOf(
                    "title" to cleanTitle,
                    "description" to cleanDesc,
                    "thumbnailUrl" to cleanThumb,
                    "category" to cleanCategory,
                    "language" to cleanLang,
                    "kind" to cleanKind,
                    "tags" to cleanTags,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminSetVideoStatus(videoId: String, newStatus: String): Result<Unit> {
        val path = "videos/$videoId"
        return try {
            requireUserId()
            require(newStatus in listOf("published", "pending", "rejected", "removed"))
            db.collection("videos").document(videoId).update(
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteVideo(video: VideoItem, decrementChannelCount: Boolean): Result<Unit> {
        val path = "videos/${video.id}"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            batch.delete(db.collection("videos").document(video.id))
            if (decrementChannelCount && video.ownerId == uid) {
                val channelRef = db.collection("channels").document(video.channelId)
                batch.update(
                    channelRef,
                    mapOf(
                        "videosCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun recordVideoView(video: VideoItem): Result<Unit> {
        if (video.id.isBlank()) return Result.success(Unit)
        val path = "videos/${video.id}"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            batch.update(
                db.collection("videos").document(video.id),
                mapOf(
                    "viewsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (video.channelId.isNotBlank()) {
                batch.update(
                    db.collection("channels").document(video.channelId),
                    mapOf(
                        "totalViews" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val historyRef = db.collection("users").document(uid)
                .collection("watchHistory").document(video.id)
            batch.set(
                historyRef,
                mapOf(
                    "userId" to uid,
                    "videoId" to video.id,
                    "videoTitle" to video.title.take(120),
                    "thumbnailUrl" to video.thumbnailUrl.take(1000),
                    "channelName" to video.channelName.take(60),
                    "kind" to video.kind,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- LIKES ---

    fun observeLikedVideos(userId: String): Flow<List<LibraryVideoEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$userId/likedVideos"
        emitAll(
            db.collection("users").document(userId).collection("likedVideos")
                .snapshots()
                .map { snap ->
                    snap.toObjects(LibraryVideoEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observeWatchHistory(userId: String): Flow<List<LibraryVideoEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$userId/watchHistory"
        emitAll(
            db.collection("users").document(userId).collection("watchHistory")
                .snapshots()
                .map { snap ->
                    snap.toObjects(LibraryVideoEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    suspend fun toggleLike(video: VideoItem, currentlyLiked: Boolean): Result<Boolean> {
        val path = "videos/${video.id}/likes"
        return try {
            val uid = requireUserId()
            val videoRef = db.collection("videos").document(video.id)
            val likeRef = videoRef.collection("likes").document(uid)
            val userLikeRef = db.collection("users").document(uid)
                .collection("likedVideos").document(video.id)

            val batch = db.batch()
            if (!currentlyLiked) {
                batch.set(
                    likeRef,
                    mapOf(
                        "userId" to uid,
                        "videoId" to video.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    userLikeRef,
                    mapOf(
                        "userId" to uid,
                        "videoId" to video.id,
                        "videoTitle" to video.title.take(120),
                        "thumbnailUrl" to video.thumbnailUrl.take(1000),
                        "channelName" to video.channelName.take(60),
                        "kind" to video.kind,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    videoRef,
                    mapOf(
                        "likesCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.delete(likeRef)
                batch.delete(userLikeRef)
                batch.update(
                    videoRef,
                    mapOf(
                        "likesCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(!currentlyLiked)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- SUBSCRIPTIONS ---

    fun observeSubscriptions(userId: String): Flow<List<SubscriptionItem>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$userId/subscriptions"
        emitAll(
            db.collection("users").document(userId).collection("subscriptions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(SubscriptionItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    suspend fun toggleSubscribe(
        channelId: String,
        channelName: String,
        channelAvatarUrl: String,
        currentlySubscribed: Boolean
    ): Result<Boolean> {
        val path = "channels/$channelId"
        return try {
            val uid = requireUserId()
            val subRef = db.collection("users").document(uid)
                .collection("subscriptions").document(channelId)
            val channelRef = db.collection("channels").document(channelId)

            val batch = db.batch()
            if (!currentlySubscribed) {
                batch.set(
                    subRef,
                    mapOf(
                        "userId" to uid,
                        "channelId" to channelId,
                        "channelName" to channelName.take(60),
                        "channelAvatarUrl" to channelAvatarUrl.take(1000),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    channelRef,
                    mapOf(
                        "subscribersCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.delete(subRef)
                batch.update(
                    channelRef,
                    mapOf(
                        "subscribersCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(!currentlySubscribed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- COMMENTS ---

    fun observeComments(videoId: String): Flow<List<VideoComment>> = flow {
        val uid = requireUserId()
        val path = "videos/$videoId/comments"
        emitAll(
            db.collection("videos").document(videoId).collection("comments")
                .whereEqualTo("videoId", videoId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(VideoComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    suspend fun addComment(
        videoId: String,
        text: String,
        authorName: String,
        authorPhotoUrl: String
    ): Result<Unit> {
        val path = "videos/$videoId/comments"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim()
            require(cleanText.length in 1..1000) { "Comment must be 1–1000 characters." }

            val videoRef = db.collection("videos").document(videoId)
            val commentRef = videoRef.collection("comments").document()
            val payload = mapOf(
                "videoId" to videoId,
                "authorId" to uid,
                "authorName" to authorName.trim().ifEmpty { "Royal Viewer" }.take(80),
                "authorPhotoUrl" to authorPhotoUrl.take(1000),
                "text" to cleanText,
                "likesCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val batch = db.batch()
            batch.set(commentRef, payload)
            batch.update(
                videoRef,
                mapOf(
                    "commentsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteComment(videoId: String, commentId: String): Result<Unit> {
        val path = "videos/$videoId/comments/$commentId"
        return try {
            requireUserId()
            val videoRef = db.collection("videos").document(videoId)
            val commentRef = videoRef.collection("comments").document(commentId)
            val batch = db.batch()
            batch.delete(commentRef)
            batch.update(
                videoRef,
                mapOf(
                    "commentsCount" to FieldValue.increment(-1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- REPORTS ---

    fun observeAllReportsAdmin(): Flow<List<ModerationReport>> = flow {
        val uid = requireUserId()
        val path = "reports"
        emitAll(
            db.collection("reports")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ModerationReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    suspend fun submitReport(
        targetType: String,
        targetId: String,
        targetTitle: String,
        reason: String,
        details: String
    ): Result<Unit> {
        val path = "reports"
        return try {
            val uid = requireUserId()
            require(targetType in listOf("video", "comment", "channel"))
            val reportRef = db.collection("reports").document()
            val batch = db.batch()
            batch.set(
                reportRef,
                mapOf(
                    "reporterId" to uid,
                    "targetType" to targetType,
                    "targetId" to targetId.take(128),
                    "targetTitle" to targetTitle.trim().ifEmpty { "Item" }.take(160),
                    "reason" to reason.trim().take(100),
                    "details" to details.trim().take(500),
                    "status" to "open",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (targetType == "video") {
                batch.update(
                    db.collection("videos").document(targetId),
                    mapOf(
                        "reportsCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateReportStatus(reportId: String, newStatus: String): Result<Unit> {
        val path = "reports/$reportId"
        return try {
            requireUserId()
            require(newStatus in listOf("open", "resolved", "dismissed"))
            db.collection("reports").document(reportId).update(
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
