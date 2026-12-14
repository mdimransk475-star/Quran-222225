package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.config.FirebaseConfig
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

import kotlinx.coroutines.flow.combine

private val Context.sakinahDataStore by preferencesDataStore(name = "sakinah_preferences")

data class CachedReciterSurahs(
    val serverBaseUrl: String,
    val surahs: List<Long>
)

class SakinahRepository(
    private val db: FirebaseFirestore,
    private val appContext: Context,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    constructor(context: Context) : this(
        db = FirebaseConfig.getFirestoreInstance(context),
        appContext = context.applicationContext
    )

    private object PrefKeys {
        val SELECTED_BG_ID = stringPreferencesKey("selected_bg_id")
        val USER_THEME_ID = stringPreferencesKey("user_theme_id")
        val USER_LANGUAGE_CODE = stringPreferencesKey("user_language_code")
        val LOCAL_APP_CONFIG_JSON = stringPreferencesKey("local_app_config_json")
        val LOCAL_AMBIENT_SOUNDS_JSON = stringPreferencesKey("local_ambient_sounds_json")
        val LOCAL_STORY_SERIES_JSON = stringPreferencesKey("local_story_series_json")
        val LOCAL_SERIES_EPISODES_JSON = stringPreferencesKey("local_series_episodes_json")
        val LOCAL_DELETED_SERIES_IDS = stringSetPreferencesKey("local_deleted_series_ids")
        val LOCAL_DELETED_EPISODE_IDS = stringSetPreferencesKey("local_deleted_episode_ids")
        val LOCAL_DELETED_RECITER_IDS = stringSetPreferencesKey("local_deleted_reciter_ids")
        val LOCAL_DELETED_BG_VIDEO_IDS = stringSetPreferencesKey("local_deleted_bg_video_ids")
        val MAIN_AUDIO_VOLUME = floatPreferencesKey("main_audio_volume")
        val MAIN_AUDIO_MUTED = booleanPreferencesKey("main_audio_muted")
        val AMBIENT_MASTER_VOLUME = floatPreferencesKey("ambient_master_volume")
        val AMBIENT_MASTER_MUTED = booleanPreferencesKey("ambient_master_muted")
        val STORY_BG_MODE = stringPreferencesKey("story_bg_mode")
        val STORY_CUSTOM_BG_URL = stringPreferencesKey("story_custom_bg_url")
        val VERIFIED_RECITER_SURAHS_JSON = stringPreferencesKey("sakinah_verified_reciter_surahs_v1")

        // Per-user scoped keys (never share unscoped keys across accounts)
        fun seenBroadcastsKey(scopeId: String) = stringSetPreferencesKey("seen_broadcasts_$scopeId")
        fun episodeProgressKey(scopeId: String) = stringPreferencesKey("episode_progress_$scopeId")
        fun favRecitersCleanKey(scopeId: String) = stringPreferencesKey("fav_reciters_clean_$scopeId")
        fun localFavoritesKey(scopeId: String) = stringPreferencesKey("favorites_$scopeId")
        fun localRemovedFavIdsKey(scopeId: String) = stringSetPreferencesKey("removed_favorites_$scopeId")
        fun dailyListeningSecondsKey(scopeId: String) = stringPreferencesKey("insights_$scopeId")
        fun bestListeningStreakKey(scopeId: String) = intPreferencesKey("insights_best_streak_$scopeId")
        fun dailyGoalMinutesKey(scopeId: String) = intPreferencesKey("insights_daily_goal_mins_$scopeId")
        fun quranReaderLanguageKey(scopeId: String) = stringPreferencesKey("quran_reader_lang_$scopeId")
        fun quranReaderModeKey(scopeId: String) = stringPreferencesKey("quran_reader_mode_$scopeId")
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in with Google.")

    private fun resolveUserScopeId(explicitUid: String? = null): String {
        val raw = explicitUid?.trim()?.takeIf { it.isNotBlank() }
            ?: auth.currentUser?.uid?.trim()?.takeIf { it.isNotBlank() }
            ?: auth.currentUser?.email?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
            ?: "guest"
        return raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
    }

    fun isPrimaryAdminEmail(email: String?): Boolean =
        email?.equals(FirebaseConfig.ADMIN_EMAIL, ignoreCase = true) == true

    suspend fun ensureUserProfileAndCheckAdmin(user: FirebaseUser): Boolean {
        val uid = user.uid
        val isEmailAdmin = isPrimaryAdminEmail(user.email) && user.isEmailVerified
        var isDocAdmin = false

        try {
            val adminSnap = db.collection("admins").document(uid).get().await()
            isDocAdmin = adminSnap.exists()
        } catch (_: Exception) {
        }

        val isAdmin = isEmailAdmin || isDocAdmin
        val userRef = db.collection("users").document(uid)
        try {
            val snap = userRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to (user.displayName?.takeIf { it.isNotBlank() } ?: "Listener"),
                    "email" to user.email,
                    "role" to if (isAdmin) "admin" else "listener",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                userRef.set(payload).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
        }
        return isAdmin
    }

    fun observeIsCurrentUserDocAdmin(uid: String): Flow<Boolean> = flow {
        if (uid.isBlank()) {
            emit(false)
            return@flow
        }
        emitAll(
            db.collection("admins").document(uid).snapshots()
                .map { snap -> snap.exists() }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    emit(false)
                }
        )
    }

    fun observeAllUsers(isAdmin: Boolean): Flow<List<UserProfile>> = flow {
        if (!isAdmin) {
            emit(emptyList())
            return@flow
        }
        val uid = requireUserId()
        emitAll(
            db.collection("users").snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<UserProfile> { it.role.equals("admin", ignoreCase = true) }
                                .thenBy { it.displayName.lowercase() }
                        )
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "users")
                    }
                    emit(emptyList())
                }
        )
    }

    fun observeAdminRecords(isAdmin: Boolean): Flow<List<AdminRecord>> = flow {
        if (!isAdmin) {
            emit(emptyList())
            return@flow
        }
        val uid = requireUserId()
        emitAll(
            db.collection("admins").snapshots()
                .map { snap ->
                    snap.toObjects(AdminRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "admins")
                    }
                    emit(emptyList())
                }
        )
    }

    suspend fun setUserAdminStatus(targetUser: UserProfile, makeAdmin: Boolean): Result<Unit> {
        val targetUid = targetUser.userId.ifBlank { targetUser.id }.trim()
        if (targetUid.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid user ID"))
        }
        if (!makeAdmin && isPrimaryAdminEmail(targetUser.email)) {
            return Result.failure(IllegalStateException("Primary owner admin cannot be removed."))
        }
        val path = "admins/$targetUid"
        return try {
            val actingUid = requireUserId()
            if (!makeAdmin && targetUid == actingUid) {
                return Result.failure(IllegalStateException("You cannot remove your own admin access."))
            }
            val adminRef = db.collection("admins").document(targetUid)
            val userRef = db.collection("users").document(targetUid)
            val safeEmail = targetUser.email?.trim()?.takeIf { it.length >= 3 }?.take(200) ?: "user@sakinah.app"

            if (makeAdmin) {
                adminRef.set(
                    mapOf(
                        "uid" to targetUid,
                        "email" to safeEmail,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                adminRef.delete().await()
            }

            val userSnap = userRef.get().await()
            if (userSnap.exists()) {
                userRef.update(
                    mapOf(
                        "role" to if (makeAdmin) "admin" else "listener",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val logId = "log_${System.currentTimeMillis()}"
            db.collection("admin_upload_logs").document(logId).set(
                mapOf(
                    "action" to if (makeAdmin) "ADMIN_ROLE_GRANTED" else "ADMIN_ROLE_REVOKED",
                    "targetName" to "${targetUser.displayName.ifBlank { safeEmail }} ($safeEmail)".take(160),
                    "adminUid" to actingUid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun seedCatalogIfEmptyAsAdmin() {
        try {
            val existingReciters = db.collection("reciters").limit(1).get().await()
            if (existingReciters.isEmpty) {
                DefaultReciters.seededReciters.forEach { reciter ->
                    val payload = mapOf(
                        "name" to reciter.name,
                        "arabicName" to reciter.arabicName,
                        "country" to reciter.country,
                        "bio" to reciter.bio,
                        "photoUrl" to reciter.photoUrl,
                        "serverBaseUrl" to reciter.serverBaseUrl,
                        "availableSurahs" to reciter.availableSurahs,
                        "orderIndex" to reciter.orderIndex,
                        "published" to reciter.published,
                        "reciterStatus" to reciter.normalizedStatus,
                        "upcomingNote" to reciter.upcomingNote.trim().take(200),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                    db.collection("reciters").document(reciter.id).set(payload).await()
                }
            }

            val existingStories = db.collection("stories").limit(1).get().await()
            if (existingStories.isEmpty) {
                DefaultReciters.seededStories.forEach { story ->
                    val payload = mapOf(
                        "title" to story.title,
                        "speaker" to story.speaker,
                        "category" to story.category,
                        "mediaType" to story.mediaType,
                        "mediaUrl" to story.mediaUrl,
                        "coverUrl" to story.coverUrl,
                        "description" to story.description,
                        "durationLabel" to story.durationLabel,
                        "published" to story.published,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                    db.collection("stories").document(story.id).set(payload).await()
                }
            }

            val existingBg = db.collection("background_videos").limit(1).get().await()
            if (existingBg.isEmpty) {
                DefaultReciters.seededBackgroundVideos.forEach { video ->
                    val payload = mapOf(
                        "title" to video.title,
                        "videoUrl" to video.videoUrl,
                        "presetKey" to video.presetKey,
                        "published" to video.published,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                    db.collection("background_videos").document(video.id).set(payload).await()
                }
            }

            val existingSeries = db.collection("story_series").limit(1).get().await()
            if (existingSeries.isEmpty) {
                DefaultReciters.seededStorySeries.forEach { series ->
                    val payload = mapOf(
                        "title" to series.title,
                        "seriesType" to series.seriesType,
                        "narrator" to series.narrator,
                        "coverUrl" to series.coverUrl,
                        "description" to series.description,
                        "defaultBackgroundUrl" to series.defaultBackgroundUrl,
                        "published" to series.published,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                    db.collection("story_series").document(series.id).set(payload).await()
                }
            }

            val existingSeriesEpisodes = db.collection("series_episodes").limit(1).get().await()
            if (existingSeriesEpisodes.isEmpty) {
                DefaultReciters.seededSeriesEpisodes.forEach { ep ->
                    val payload = mapOf(
                        "seriesId" to ep.seriesId,
                        "episodeNumber" to ep.episodeNumber,
                        "title" to ep.title,
                        "coverUrl" to ep.coverUrl,
                        "audioUrl" to ep.audioUrl,
                        "durationLabel" to ep.durationLabel,
                        "orderIndex" to ep.orderIndex,
                        "published" to ep.published,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                    db.collection("series_episodes").document(ep.id).set(payload).await()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "seedCatalog")
        }
    }

    // --- Real-time Observers ---

    fun observeReciters(isAdmin: Boolean): Flow<List<Reciter>> = flow {
        val uid = requireUserId()
        val query = if (isAdmin) {
            db.collection("reciters")
        } else {
            db.collection("reciters").whereEqualTo("published", true)
        }
        val remoteFlow = query.snapshots()
            .map { snap ->
                snap.toObjects(Reciter::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.orderIndex }
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, "reciters")
                }
                emit(DefaultReciters.seededReciters)
            }
        val deletedIdsFlow = appContext.sakinahDataStore.data.map { prefs ->
            prefs[PrefKeys.LOCAL_DELETED_RECITER_IDS] ?: emptySet()
        }
        emitAll(
            combine(remoteFlow, deletedIdsFlow) { remote, deletedIds ->
                val filtered = remote.filterNot { it.id in deletedIds }
                if (filtered.isEmpty() && !isAdmin) {
                    DefaultReciters.seededReciters.filterNot { it.id in deletedIds }
                } else {
                    filtered
                }
            }
        )
    }

    fun observeManualSurahs(isAdmin: Boolean): Flow<List<ManualSurah>> = flow {
        val uid = requireUserId()
        val query = if (isAdmin) {
            db.collection("manual_surahs")
        } else {
            db.collection("manual_surahs").whereEqualTo("published", true)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(ManualSurah::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.surahNumber }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "manual_surahs")
                    }
                    emit(emptyList())
                }
        )
    }

    fun observeStories(isAdmin: Boolean): Flow<List<StoryEpisode>> = flow {
        val uid = requireUserId()
        val query = if (isAdmin) {
            db.collection("stories")
        } else {
            db.collection("stories").whereEqualTo("published", true)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    val list = snap.toObjects(StoryEpisode::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    if (list.isEmpty() && !isAdmin) DefaultReciters.seededStories else list
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "stories")
                    }
                    emit(DefaultReciters.seededStories)
                }
        )
    }

    fun observeStorySeries(isAdmin: Boolean): Flow<List<StorySeries>> = flow {
        val uid = requireUserId()
        val query = if (isAdmin) {
            db.collection("story_series")
        } else {
            db.collection("story_series").whereEqualTo("published", true)
        }
        val remoteFlow = query.snapshots()
            .map { snap ->
                snap.toObjects(StorySeries::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, "story_series")
                }
                emit(emptyList())
            }
        val localFlow = appContext.sakinahDataStore.data.map { prefs ->
            Pair(
                decodeLocalStorySeries(prefs[PrefKeys.LOCAL_STORY_SERIES_JSON]),
                prefs[PrefKeys.LOCAL_DELETED_SERIES_IDS] ?: emptySet()
            )
        }
        emitAll(
            combine(remoteFlow, localFlow) { remote, (local, deletedIds) ->
                val byId = LinkedHashMap<String, StorySeries>()
                remote.filterNot { it.id in deletedIds }.forEach { byId[it.id] = it }
                local.filterNot { it.id in deletedIds }.forEach { item ->
                    if (!byId.containsKey(item.id)) byId[item.id] = item
                }
                val merged = byId.values.filter { isAdmin || it.published }
                if (merged.isEmpty()) {
                    DefaultReciters.seededStorySeries.filterNot { it.id in deletedIds }
                } else {
                    merged
                }
            }
        )
    }

    fun observeSeriesEpisodes(isAdmin: Boolean): Flow<List<SeriesEpisode>> = flow {
        val uid = requireUserId()
        val query = if (isAdmin) {
            db.collection("series_episodes")
        } else {
            db.collection("series_episodes").whereEqualTo("published", true)
        }
        val remoteFlow = query.snapshots()
            .map { snap ->
                snap.toObjects(SeriesEpisode::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, "series_episodes")
                }
                emit(emptyList())
            }
        val localFlow = appContext.sakinahDataStore.data.map { prefs ->
            Pair(
                decodeLocalSeriesEpisodes(prefs[PrefKeys.LOCAL_SERIES_EPISODES_JSON]),
                prefs[PrefKeys.LOCAL_DELETED_EPISODE_IDS] ?: emptySet()
            )
        }
        emitAll(
            combine(remoteFlow, localFlow) { remote, (local, deletedIds) ->
                val byId = LinkedHashMap<String, SeriesEpisode>()
                remote.filterNot { it.id in deletedIds }.forEach { byId[it.id] = it }
                local.filterNot { it.id in deletedIds }.forEach { item ->
                    if (!byId.containsKey(item.id)) byId[item.id] = item
                }
                val merged = byId.values
                    .filter { isAdmin || it.published }
                    .sortedWith(compareBy({ it.seriesId }, { it.orderIndex }, { it.episodeNumber }))
                if (merged.isEmpty()) {
                    DefaultReciters.seededSeriesEpisodes
                        .filterNot { it.id in deletedIds }
                        .sortedWith(compareBy({ it.seriesId }, { it.orderIndex }, { it.episodeNumber }))
                } else {
                    merged
                }
            }
        )
    }

    fun observeBackgroundVideos(isAdmin: Boolean): Flow<List<BackgroundVideo>> = flow {
        val uid = requireUserId()
        val query = if (isAdmin) {
            db.collection("background_videos")
        } else {
            db.collection("background_videos").whereEqualTo("published", true)
        }
        val remoteFlow = query.snapshots()
            .map { snap ->
                snap.toObjects(BackgroundVideo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, "background_videos")
                }
                emit(DefaultReciters.seededBackgroundVideos)
            }
        val deletedIdsFlow = appContext.sakinahDataStore.data.map { prefs ->
            prefs[PrefKeys.LOCAL_DELETED_BG_VIDEO_IDS] ?: emptySet()
        }
        emitAll(
            combine(remoteFlow, deletedIdsFlow) { remote, deletedIds ->
                val filtered = remote.filterNot { it.id in deletedIds }
                if (filtered.isEmpty() && deletedIds.isEmpty()) {
                    DefaultReciters.seededBackgroundVideos
                } else {
                    filtered
                }
            }
        )
    }

    fun observeBroadcasts(isAdmin: Boolean): Flow<List<Broadcast>> = flow {
        val uid = requireUserId()
        val query = if (isAdmin) {
            db.collection("broadcasts")
        } else {
            db.collection("broadcasts").whereEqualTo("published", true)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(Broadcast::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "broadcasts")
                    }
                    emit(emptyList())
                }
        )
    }

    fun observeFavorites(explicitUid: String? = null): Flow<List<UserFavorite>> = flow {
        val uid = explicitUid?.trim()?.takeIf { it.isNotBlank() } ?: requireUserId()
        val scopeId = resolveUserScopeId(uid)
        val localFlow = appContext.sakinahDataStore.data.map { prefs ->
            Pair(
                decodeLocalFavorites(prefs[PrefKeys.localFavoritesKey(scopeId)])
                    .filter { it.userId.isBlank() || it.userId == uid },
                prefs[PrefKeys.localRemovedFavIdsKey(scopeId)] ?: emptySet()
            )
        }
        val remoteFlow = db.collection("users").document(uid).collection("favorites")
            .snapshots()
            .map { snap ->
                snap.toObjects(UserFavorite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, "users/$uid/favorites")
                }
                emit(emptyList())
            }
        emitAll(
            combine(remoteFlow, localFlow) { remote, (local, removedIds) ->
                val merged = LinkedHashMap<String, UserFavorite>()
                remote.forEach { fav ->
                    if (fav.id.isNotBlank() && fav.id !in removedIds) {
                        merged[fav.id] = fav
                    }
                }
                local.forEach { fav ->
                    if (fav.id.isNotBlank() && fav.id !in removedIds) {
                        merged[fav.id] = fav
                    }
                }
                merged.values.sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
        )
    }

    fun observeSeenBroadcastIds(explicitUid: String? = null): Flow<Set<String>> = flow {
        val uid = explicitUid?.trim()?.takeIf { it.isNotBlank() } ?: requireUserId()
        val scopeId = resolveUserScopeId(uid)
        val localFlow = appContext.sakinahDataStore.data.map { prefs ->
            prefs[PrefKeys.seenBroadcastsKey(scopeId)] ?: emptySet()
        }
        val remoteFlow = db.collection("users").document(uid).collection("seen_broadcasts")
            .snapshots()
            .map { snap -> snap.documents.map { it.id }.toSet() }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, "users/$uid/seen_broadcasts")
                }
                emit(emptySet())
            }
        emitAll(combine(remoteFlow, localFlow) { remote, local -> remote + local })
    }

    fun observeUploadLogs(isAdmin: Boolean): Flow<List<AdminUploadLog>> = flow {
        if (!isAdmin) {
            emit(emptyList())
            return@flow
        }
        val uid = requireUserId()
        emitAll(
            db.collection("admin_upload_logs")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AdminUploadLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "admin_upload_logs")
                    }
                    emit(emptyList())
                }
        )
    }

    fun observeCustomAmbientSounds(isAdmin: Boolean, explicitUid: String? = null): Flow<List<CustomAmbientSound>> = flow {
        val uid = explicitUid?.trim()?.takeIf { it.isNotBlank() } ?: requireUserId()
        val query = if (isAdmin) {
            db.collection("ambient_sounds")
        } else {
            db.collection("ambient_sounds").whereEqualTo("published", true)
        }
        val remoteFlow = query.snapshots()
            .map { snap ->
                snap.toObjects(CustomAmbientSound::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, "ambient_sounds")
                }
                emit(emptyList())
            }
        val localFlow = appContext.sakinahDataStore.data.map { prefs ->
            decodeLocalAmbientSounds(prefs[PrefKeys.LOCAL_AMBIENT_SOUNDS_JSON])
        }
        emitAll(
            combine(remoteFlow, localFlow) { remote, local ->
                if (remote.isEmpty() && local.isEmpty()) emptyList()
                else {
                    val byId = LinkedHashMap<String, CustomAmbientSound>()
                    remote.forEach { byId[it.id] = it }
                    local.forEach { sound ->
                        // Admin-published ambient sounds are visible to all users; any personal/unpublished local entry is strictly scoped to its owner UID
                        val visibleToUser = sound.published || isAdmin || sound.uploadedBy == uid
                        if (visibleToUser && !byId.containsKey(sound.id)) {
                            byId[sound.id] = sound
                        }
                    }
                    byId.values.filter { isAdmin || it.published || it.uploadedBy == uid }
                }
            }
        )
    }

    fun observeAppCustomization(): Flow<AppCustomizationSettings> = flow {
        val uid = requireUserId()
        val remoteFlow = db.collection("app_config").document("global")
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(AppCustomizationSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else null
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(fsErr ?: error, OperationType.GET, "app_config/global")
                }
                emit(null)
            }
        val localFlow = appContext.sakinahDataStore.data.map { prefs ->
            decodeAppConfig(prefs[PrefKeys.LOCAL_APP_CONFIG_JSON])
        }
        emitAll(
            combine(remoteFlow, localFlow) { remote, local ->
                remote ?: local ?: AppCustomizationSettings()
            }
        )
    }

    fun observeSelectedBackgroundId(): Flow<String> =
        appContext.sakinahDataStore.data.map { prefs ->
            prefs[PrefKeys.SELECTED_BG_ID] ?: "bg_preset_sanctuary"
        }

    suspend fun setSelectedBackgroundId(id: String) {
        appContext.sakinahDataStore.edit { prefs ->
            prefs[PrefKeys.SELECTED_BG_ID] = id
        }
    }

    fun observeUserThemeId(): Flow<String?> =
        appContext.sakinahDataStore.data.map { prefs ->
            prefs[PrefKeys.USER_THEME_ID]
        }

    suspend fun setUserThemeId(themeId: String) {
        appContext.sakinahDataStore.edit { prefs ->
            prefs[PrefKeys.USER_THEME_ID] = themeId
        }
    }

    fun observeUserLanguageCode(): Flow<String?> =
        appContext.sakinahDataStore.data.map { prefs ->
            prefs[PrefKeys.USER_LANGUAGE_CODE]
        }

    suspend fun setUserLanguageCode(languageCode: String) {
        appContext.sakinahDataStore.edit { prefs ->
            prefs[PrefKeys.USER_LANGUAGE_CODE] = languageCode
        }
    }

    fun observeQuranReaderLanguageCode(explicitUid: String? = null): Flow<String?> {
        val key = PrefKeys.quranReaderLanguageKey(resolveUserScopeId(explicitUid))
        return appContext.sakinahDataStore.data.map { prefs -> prefs[key] }
    }

    suspend fun setQuranReaderLanguageCode(code: String, explicitUid: String? = null) {
        val key = PrefKeys.quranReaderLanguageKey(resolveUserScopeId(explicitUid))
        appContext.sakinahDataStore.edit { prefs ->
            prefs[key] = code
        }
    }

    fun observeQuranReaderModeCode(explicitUid: String? = null): Flow<String?> {
        val key = PrefKeys.quranReaderModeKey(resolveUserScopeId(explicitUid))
        return appContext.sakinahDataStore.data.map { prefs -> prefs[key] }
    }

    suspend fun setQuranReaderModeCode(code: String, explicitUid: String? = null) {
        val key = PrefKeys.quranReaderModeKey(resolveUserScopeId(explicitUid))
        appContext.sakinahDataStore.edit { prefs ->
            prefs[key] = code
        }
    }

    // --- Dual Volume, Background & Episode Progress Preferences ---

    fun observeMainAudioVolume(): Flow<Float> =
        appContext.sakinahDataStore.data.map { prefs ->
            (prefs[PrefKeys.MAIN_AUDIO_VOLUME] ?: 1.0f).coerceIn(0f, 1f)
        }

    suspend fun setMainAudioVolume(volume: Float) {
        appContext.sakinahDataStore.edit { prefs ->
            prefs[PrefKeys.MAIN_AUDIO_VOLUME] = volume.coerceIn(0f, 1f)
        }
    }

    fun observeMainAudioMuted(): Flow<Boolean> =
        appContext.sakinahDataStore.data.map { prefs ->
            prefs[PrefKeys.MAIN_AUDIO_MUTED] ?: false
        }

    suspend fun setMainAudioMuted(muted: Boolean) {
        appContext.sakinahDataStore.edit { prefs ->
            prefs[PrefKeys.MAIN_AUDIO_MUTED] = muted
        }
    }

    fun observeAmbientMasterVolume(): Flow<Float> =
        appContext.sakinahDataStore.data.map { prefs ->
            (prefs[PrefKeys.AMBIENT_MASTER_VOLUME] ?: 1.0f).coerceIn(0f, 1f)
        }

    suspend fun setAmbientMasterVolume(volume: Float) {
        appContext.sakinahDataStore.edit { prefs ->
            prefs[PrefKeys.AMBIENT_MASTER_VOLUME] = volume.coerceIn(0f, 1f)
        }
    }

    fun observeAmbientMasterMuted(): Flow<Boolean> =
        appContext.sakinahDataStore.data.map { prefs ->
            prefs[PrefKeys.AMBIENT_MASTER_MUTED] ?: false
        }

    suspend fun setAmbientMasterMuted(muted: Boolean) {
        appContext.sakinahDataStore.edit { prefs ->
            prefs[PrefKeys.AMBIENT_MASTER_MUTED] = muted
        }
    }

    fun observeStoryBackgroundMode(): Flow<StoryPlayerBackgroundMode> =
        appContext.sakinahDataStore.data.map { prefs ->
            StoryPlayerBackgroundMode.fromId(prefs[PrefKeys.STORY_BG_MODE])
        }

    suspend fun setStoryBackgroundMode(mode: StoryPlayerBackgroundMode) {
        appContext.sakinahDataStore.edit { prefs ->
            prefs[PrefKeys.STORY_BG_MODE] = mode.id
        }
    }

    fun observeStoryCustomBackgroundUrl(): Flow<String> =
        appContext.sakinahDataStore.data.map { prefs ->
            prefs[PrefKeys.STORY_CUSTOM_BG_URL] ?: ""
        }

    suspend fun setStoryCustomBackgroundUrl(url: String) {
        appContext.sakinahDataStore.edit { prefs ->
            prefs[PrefKeys.STORY_CUSTOM_BG_URL] = url.trim().take(2000)
        }
    }

    fun observeEpisodeProgressMap(explicitUid: String? = null): Flow<Map<String, Long>> = flow {
        val scopeId = resolveUserScopeId(explicitUid)
        emitAll(
            appContext.sakinahDataStore.data.map { prefs ->
                decodeEpisodeProgressMap(prefs[PrefKeys.episodeProgressKey(scopeId)])
            }
        )
    }

    suspend fun saveEpisodeProgress(episodeId: String, positionMs: Long, explicitUid: String? = null) {
        if (episodeId.isBlank()) return
        val scopeId = resolveUserScopeId(explicitUid)
        try {
            appContext.sakinahDataStore.edit { prefs ->
                val key = PrefKeys.episodeProgressKey(scopeId)
                val current = decodeEpisodeProgressMap(prefs[key]).toMutableMap()
                if (positionMs <= 0L) {
                    current.remove(episodeId)
                } else {
                    current[episodeId] = positionMs
                }
                prefs[key] = encodeEpisodeProgressMap(current)
            }
        } catch (_: Exception) {
        }
    }

    // --- User Mutations ---

    suspend fun toggleFavoriteReciter(reciter: Reciter, currentlyFavorite: Boolean): Result<Unit> {
        val favId = "rec_${reciter.id}".replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/favorites/$favId"
        val favRecord = UserFavorite(
            id = favId,
            userId = uid,
            favType = "reciter",
            targetId = reciter.id,
            reciterId = reciter.id,
            surahNumber = 0L,
            title = reciter.name,
            subtitle = "${reciter.arabicName} • ${reciter.country}"
        )
        upsertOrDeleteLocalFavorite(favRecord, remove = currentlyFavorite)
        return try {
            val docRef = db.collection("users").document(uid).collection("favorites").document(favId)
            if (currentlyFavorite) {
                docRef.delete().await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "favType" to "reciter",
                    "targetId" to reciter.id,
                    "reciterId" to reciter.id,
                    "surahNumber" to 0L,
                    "title" to reciter.name,
                    "subtitle" to "${reciter.arabicName} • ${reciter.country}",
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.success(Unit)
        }
    }

    suspend fun toggleFavoriteSurah(track: PlayableSurahTrack, currentlyFavorite: Boolean): Result<Unit> {
        val favId = "sur_${track.reciterId}_${track.surahInfo.number}".replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/favorites/$favId"
        val title = track.customTitle ?: track.surahInfo.englishName
        val subtitle = "${track.reciterName} • ${track.surahInfo.arabicName}"
        val favRecord = UserFavorite(
            id = favId,
            userId = uid,
            favType = "surah",
            targetId = track.trackId,
            reciterId = track.reciterId,
            surahNumber = track.surahInfo.number.toLong(),
            title = title,
            subtitle = subtitle
        )
        upsertOrDeleteLocalFavorite(favRecord, remove = currentlyFavorite)
        return try {
            val docRef = db.collection("users").document(uid).collection("favorites").document(favId)
            if (currentlyFavorite) {
                docRef.delete().await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "favType" to "surah",
                    "targetId" to track.trackId,
                    "reciterId" to track.reciterId,
                    "surahNumber" to track.surahInfo.number.toLong(),
                    "title" to title,
                    "subtitle" to subtitle,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.success(Unit)
        }
    }

    suspend fun toggleFavoriteSeriesEpisode(
        series: StorySeries,
        episode: SeriesEpisode,
        currentlyFavorite: Boolean
    ): Result<Unit> {
        val favId = "story_${episode.id}".replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/favorites/$favId"
        val subtitle = listOfNotNull(
            series.title.takeIf { it.isNotBlank() },
            episode.durationLabel?.takeIf { it.isNotBlank() } ?: series.narrator.takeIf { it.isNotBlank() }
        ).joinToString(" • ").take(200)
        val favRecord = UserFavorite(
            id = favId,
            userId = uid,
            favType = "story",
            targetId = episode.id,
            reciterId = series.id,
            surahNumber = 0L,
            title = episode.title.take(160),
            subtitle = subtitle
        )
        upsertOrDeleteLocalFavorite(favRecord, remove = currentlyFavorite)
        return try {
            val docRef = db.collection("users").document(uid).collection("favorites").document(favId)
            if (currentlyFavorite) {
                docRef.delete().await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "favType" to "story",
                    "targetId" to episode.id,
                    "reciterId" to series.id,
                    "surahNumber" to 0L,
                    "title" to favRecord.title,
                    "subtitle" to subtitle,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.success(Unit)
        }
    }

    suspend fun toggleFavoriteAudioStory(
        episode: StoryEpisode,
        currentlyFavorite: Boolean
    ): Result<Unit> {
        val favId = "story_${episode.id}".replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/favorites/$favId"
        val subtitle = listOfNotNull(
            episode.speaker.takeIf { it.isNotBlank() },
            episode.category.takeIf { it.isNotBlank() }
        ).joinToString(" • ").take(200)
        val favRecord = UserFavorite(
            id = favId,
            userId = uid,
            favType = "story",
            targetId = episode.id,
            reciterId = "",
            surahNumber = 0L,
            title = episode.title.take(160),
            subtitle = subtitle
        )
        upsertOrDeleteLocalFavorite(favRecord, remove = currentlyFavorite)
        return try {
            val docRef = db.collection("users").document(uid).collection("favorites").document(favId)
            if (currentlyFavorite) {
                docRef.delete().await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "favType" to "story",
                    "targetId" to episode.id,
                    "reciterId" to "",
                    "surahNumber" to 0L,
                    "title" to favRecord.title,
                    "subtitle" to subtitle,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.success(Unit)
        }
    }

    suspend fun removeFavoriteById(favId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/favorites/$favId"
        upsertOrDeleteLocalFavorite(UserFavorite(id = favId, userId = uid), remove = true)
        return try {
            db.collection("users").document(uid).collection("favorites").document(favId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.success(Unit)
        }
    }

    private suspend fun upsertOrDeleteLocalFavorite(fav: UserFavorite, remove: Boolean) {
        val scopeId = resolveUserScopeId(fav.userId)
        try {
            appContext.sakinahDataStore.edit { prefs ->
                val favKey = PrefKeys.localFavoritesKey(scopeId)
                val removedKey = PrefKeys.localRemovedFavIdsKey(scopeId)
                val reciterIdsKey = PrefKeys.favRecitersCleanKey(scopeId)
                val current = decodeLocalFavorites(prefs[favKey]).toMutableList()
                current.removeAll { it.id == fav.id }
                val removedIds = (prefs[removedKey] ?: emptySet()).toMutableSet()
                if (remove) {
                    removedIds.add(fav.id)
                } else {
                    removedIds.remove(fav.id)
                    current.add(0, fav)
                }
                prefs[favKey] = encodeLocalFavorites(current)
                prefs[removedKey] = removedIds
                val reciterIdsJson = JSONArray().apply {
                    current.filter { it.favType == "reciter" }.forEach { put(it.targetId) }
                }.toString()
                prefs[reciterIdsKey] = reciterIdsJson
            }
        } catch (_: Exception) {
        }
    }

    private fun encodeLocalFavorites(list: List<UserFavorite>): String {
        val arr = JSONArray()
        list.forEach { fav ->
            arr.put(
                JSONObject().apply {
                    put("id", fav.id)
                    put("userId", fav.userId)
                    put("favType", fav.favType)
                    put("targetId", fav.targetId)
                    put("reciterId", fav.reciterId.orEmpty())
                    put("surahNumber", fav.surahNumber ?: 0L)
                    put("title", fav.title)
                    put("subtitle", fav.subtitle.orEmpty())
                }
            )
        }
        return arr.toString()
    }

    private fun decodeLocalFavorites(raw: String?): List<UserFavorite> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id", "").trim()
                    val favType = o.optString("favType", "").trim()
                    val targetId = o.optString("targetId", "").trim()
                    if (id.isNotBlank() && favType.isNotBlank() && targetId.isNotBlank()) {
                        add(
                            UserFavorite(
                                id = id,
                                userId = o.optString("userId", ""),
                                favType = favType,
                                targetId = targetId,
                                reciterId = o.optString("reciterId", "").ifBlank { null },
                                surahNumber = o.optLong("surahNumber", 0L),
                                title = o.optString("title", ""),
                                subtitle = o.optString("subtitle", "").ifBlank { null }
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun markBroadcastSeen(broadcastId: String, explicitUid: String? = null): Result<Unit> {
        val uid = explicitUid?.trim()?.takeIf { it.isNotBlank() } ?: auth.currentUser?.uid
        val scopeId = resolveUserScopeId(uid)
        appContext.sakinahDataStore.edit { prefs ->
            val key = PrefKeys.seenBroadcastsKey(scopeId)
            val current = prefs[key] ?: emptySet()
            prefs[key] = current + broadcastId
        }
        val activeUid = uid ?: return Result.success(Unit)
        val safeId = broadcastId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val path = "users/$activeUid/seen_broadcasts/$safeId"
        return try {
            db.collection("users").document(activeUid).collection("seen_broadcasts").document(safeId)
                .set(
                    mapOf(
                        "broadcastId" to safeId,
                        "seenAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Admin Mutations ---

    suspend fun upsertReciter(reciter: Reciter): Result<Unit> {
        val docId = reciter.id.ifBlank { "rec_${System.currentTimeMillis()}" }
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val path = "reciters/$docId"
        return try {
            requireUserId()
            val docRef = db.collection("reciters").document(docId)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "name" to reciter.name.trim().take(120),
                    "arabicName" to reciter.arabicName.trim().take(120),
                    "country" to reciter.country.trim().take(80),
                    "bio" to reciter.bio.trim().take(1000),
                    "photoUrl" to reciter.photoUrl.orEmpty().trim().take(2000),
                    "serverBaseUrl" to reciter.serverBaseUrl.trim().take(500),
                    "availableSurahs" to reciter.availableSurahs.distinct().sorted().take(114),
                    "orderIndex" to reciter.orderIndex,
                    "published" to reciter.published,
                    "reciterStatus" to reciter.normalizedStatus,
                    "upcomingNote" to reciter.upcomingNote.trim().take(200),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            } else {
                val payload = mapOf(
                    "name" to reciter.name.trim().take(120),
                    "arabicName" to reciter.arabicName.trim().take(120),
                    "country" to reciter.country.trim().take(80),
                    "bio" to reciter.bio.trim().take(1000),
                    "photoUrl" to reciter.photoUrl?.takeIf { it.isNotBlank() }?.take(2000),
                    "serverBaseUrl" to reciter.serverBaseUrl.trim().take(500),
                    "availableSurahs" to reciter.availableSurahs.distinct().sorted().take(114),
                    "orderIndex" to reciter.orderIndex,
                    "published" to reciter.published,
                    "reciterStatus" to reciter.normalizedStatus,
                    "upcomingNote" to reciter.upcomingNote.trim().take(200),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            val cleanedSurahs = reciter.availableSurahs.distinct().sorted().take(114)
            if (reciter.isUpcoming || cleanedSurahs.size in 1..113) {
                saveVerifiedReciterSurahs(
                    reciterId = docId,
                    serverBaseUrl = reciter.serverBaseUrl.trim(),
                    surahs = cleanedSurahs
                )
            } else {
                clearVerifiedReciterSurahs(docId)
            }
            try {
                appContext.sakinahDataStore.edit { prefs ->
                    val deleted = prefs[PrefKeys.LOCAL_DELETED_RECITER_IDS] ?: emptySet()
                    if (docId in deleted) prefs[PrefKeys.LOCAL_DELETED_RECITER_IDS] = deleted - docId
                }
            } catch (_: Exception) {
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteReciter(reciterId: String): Result<Unit> {
        if (reciterId.isBlank()) return Result.failure(IllegalArgumentException("Invalid reciter ID"))
        clearVerifiedReciterSurahs(reciterId)
        try {
            appContext.sakinahDataStore.edit { prefs ->
                val deleted = prefs[PrefKeys.LOCAL_DELETED_RECITER_IDS] ?: emptySet()
                prefs[PrefKeys.LOCAL_DELETED_RECITER_IDS] = deleted + reciterId
            }
        } catch (_: Exception) {
        }
        val path = "reciters/$reciterId"
        return try {
            requireUserId()
            db.collection("reciters").document(reciterId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun swapReciterOrder(first: Reciter, second: Reciter): Result<Unit> {
        return try {
            requireUserId()
            val batch = db.batch()
            val ref1 = db.collection("reciters").document(first.id)
            val ref2 = db.collection("reciters").document(second.id)
            batch.update(ref1, mapOf("orderIndex" to second.orderIndex, "updatedAt" to FieldValue.serverTimestamp()))
            batch.update(ref2, mapOf("orderIndex" to first.orderIndex, "updatedAt" to FieldValue.serverTimestamp()))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "reciters/reorder")
            Result.failure(e)
        }
    }

    suspend fun publishManualSurah(
        reciter: Reciter,
        surahNumber: Int,
        title: String,
        audioUrl: String,
        durationLabel: String?
    ): Result<Unit> {
        val docId = "man_${reciter.id}_${surahNumber}_${System.currentTimeMillis()}"
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val path = "manual_surahs/$docId"
        return try {
            val uid = requireUserId()
            val payload = mapOf(
                "reciterId" to reciter.id,
                "surahNumber" to surahNumber.toLong(),
                "title" to title.trim().take(120),
                "audioUrl" to audioUrl.trim().take(2000),
                "durationLabel" to durationLabel?.takeIf { it.isNotBlank() }?.take(40),
                "published" to true,
                "uploadedBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("manual_surahs").document(docId).set(payload).await()

            val logId = "log_${System.currentTimeMillis()}"
            db.collection("admin_upload_logs").document(logId).set(
                mapOf(
                    "action" to "MANUAL_SURAH_PUBLISHED",
                    "targetName" to "${reciter.name} • Surah $surahNumber ($title)".take(160),
                    "adminUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteManualSurah(manualSurahId: String): Result<Unit> {
        if (manualSurahId.isBlank()) return Result.failure(IllegalArgumentException("Invalid manual Surah ID"))
        val path = "manual_surahs/$manualSurahId"
        return try {
            requireUserId()
            db.collection("manual_surahs").document(manualSurahId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveStoryEpisode(episode: StoryEpisode): Result<Unit> {
        val docId = episode.id.ifBlank { "story_${System.currentTimeMillis()}" }
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val path = "stories/$docId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("stories").document(docId)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "title" to episode.title.trim().take(140),
                    "speaker" to episode.speaker.trim().take(100),
                    "category" to episode.category.trim().take(60),
                    "mediaType" to episode.mediaType,
                    "mediaUrl" to episode.mediaUrl.trim().take(2000),
                    "description" to episode.description.trim().take(2000),
                    "published" to episode.published,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                episode.coverUrl?.takeIf { it.isNotBlank() }?.let { updates["coverUrl"] = it.take(2000) }
                episode.durationLabel?.takeIf { it.isNotBlank() }?.let { updates["durationLabel"] = it.take(40) }
                docRef.update(updates).await()
            } else {
                val payload = mapOf(
                    "title" to episode.title.trim().take(140),
                    "speaker" to episode.speaker.trim().take(100),
                    "category" to episode.category.trim().take(60),
                    "mediaType" to episode.mediaType,
                    "mediaUrl" to episode.mediaUrl.trim().take(2000),
                    "coverUrl" to episode.coverUrl?.takeIf { it.isNotBlank() }?.take(2000),
                    "description" to episode.description.trim().take(2000),
                    "durationLabel" to episode.durationLabel?.takeIf { it.isNotBlank() }?.take(40),
                    "published" to episode.published,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            }

            if (episode.published) {
                db.collection("admin_upload_logs").document("log_${System.currentTimeMillis()}").set(
                    mapOf(
                        "action" to "STORY_${episode.mediaType}_PUBLISHED",
                        "targetName" to episode.title.take(160),
                        "adminUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStoryEpisode(storyId: String): Result<Unit> {
        val path = "stories/$storyId"
        return try {
            requireUserId()
            db.collection("stories").document(storyId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Multi-Episode Story & Podcast Series CRUD ---

    suspend fun saveStorySeries(series: StorySeries): Result<StorySeries> {
        val docId = series.id.ifBlank { "series_${System.currentTimeMillis()}" }
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val validType = if (series.seriesType.equals("Podcast", ignoreCase = true)) "Podcast" else "Story"
        val clean = series.copy(
            id = docId,
            title = series.title.trim().take(140),
            seriesType = validType,
            narrator = series.narrator.trim().take(100),
            coverUrl = series.coverUrl?.trim()?.takeIf { it.isNotBlank() }?.take(2000),
            description = series.description.trim().take(2000),
            defaultBackgroundUrl = series.defaultBackgroundUrl?.trim()?.takeIf { it.isNotBlank() }?.take(2000),
            published = series.published
        )
        saveLocalStorySeriesFallback(clean)

        val path = "story_series/$docId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("story_series").document(docId)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "title" to clean.title,
                    "seriesType" to clean.seriesType,
                    "narrator" to clean.narrator,
                    "description" to clean.description,
                    "published" to clean.published,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                updates["coverUrl"] = clean.coverUrl ?: FieldValue.delete()
                updates["defaultBackgroundUrl"] = clean.defaultBackgroundUrl ?: FieldValue.delete()
                docRef.update(updates).await()
            } else {
                val payload = mapOf(
                    "title" to clean.title,
                    "seriesType" to clean.seriesType,
                    "narrator" to clean.narrator,
                    "coverUrl" to clean.coverUrl,
                    "description" to clean.description,
                    "defaultBackgroundUrl" to clean.defaultBackgroundUrl,
                    "published" to clean.published,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            if (clean.published) {
                db.collection("admin_upload_logs").document("log_${System.currentTimeMillis()}").set(
                    mapOf(
                        "action" to "SERIES_${validType.uppercase()}_SAVED",
                        "targetName" to clean.title.take(160),
                        "adminUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(clean)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            // Already saved to local DataStore fallback
            Result.success(clean)
        }
    }

    suspend fun deleteStorySeries(seriesId: String, childEpisodeIds: List<String>): Result<Unit> {
        removeLocalStorySeriesFallback(seriesId)
        childEpisodeIds.forEach { removeLocalSeriesEpisodeFallback(it) }
        val path = "story_series/$seriesId"
        return try {
            requireUserId()
            val batch = db.batch()
            batch.delete(db.collection("story_series").document(seriesId))
            childEpisodeIds.forEach { epId ->
                batch.delete(db.collection("series_episodes").document(epId))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.success(Unit)
        }
    }

    suspend fun saveSeriesEpisode(episode: SeriesEpisode): Result<SeriesEpisode> {
        val docId = episode.id.ifBlank { "ep_${episode.seriesId}_${System.currentTimeMillis()}" }
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val clean = episode.copy(
            id = docId,
            seriesId = episode.seriesId.trim().take(120),
            episodeNumber = episode.episodeNumber.coerceIn(1L, 1000L),
            title = episode.title.trim().take(160),
            coverUrl = episode.coverUrl?.trim()?.takeIf { it.isNotBlank() }?.take(2000),
            audioUrl = episode.audioUrl.trim().take(2000),
            durationLabel = episode.durationLabel?.trim()?.takeIf { it.isNotBlank() }?.take(40),
            orderIndex = episode.orderIndex.coerceIn(0L, 10000L),
            published = episode.published
        )
        saveLocalSeriesEpisodeFallback(clean)

        val path = "series_episodes/$docId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("series_episodes").document(docId)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "episodeNumber" to clean.episodeNumber,
                    "title" to clean.title,
                    "audioUrl" to clean.audioUrl,
                    "orderIndex" to clean.orderIndex,
                    "published" to clean.published,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                updates["coverUrl"] = clean.coverUrl ?: FieldValue.delete()
                updates["durationLabel"] = clean.durationLabel ?: FieldValue.delete()
                docRef.update(updates).await()
            } else {
                val payload = mapOf(
                    "seriesId" to clean.seriesId,
                    "episodeNumber" to clean.episodeNumber,
                    "title" to clean.title,
                    "coverUrl" to clean.coverUrl,
                    "audioUrl" to clean.audioUrl,
                    "durationLabel" to clean.durationLabel,
                    "orderIndex" to clean.orderIndex,
                    "published" to clean.published,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            if (clean.published) {
                db.collection("admin_upload_logs").document("log_${System.currentTimeMillis()}").set(
                    mapOf(
                        "action" to "SERIES_EPISODE_SAVED",
                        "targetName" to "Ep ${clean.episodeNumber}: ${clean.title}".take(160),
                        "adminUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(clean)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.success(clean)
        }
    }

    suspend fun deleteSeriesEpisode(episodeId: String): Result<Unit> {
        removeLocalSeriesEpisodeFallback(episodeId)
        val path = "series_episodes/$episodeId"
        return try {
            requireUserId()
            db.collection("series_episodes").document(episodeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.success(Unit)
        }
    }

    suspend fun swapSeriesEpisodeOrder(first: SeriesEpisode, second: SeriesEpisode): Result<Unit> {
        val updatedFirst = first.copy(orderIndex = second.orderIndex, episodeNumber = second.episodeNumber)
        val updatedSecond = second.copy(orderIndex = first.orderIndex, episodeNumber = first.episodeNumber)
        saveLocalSeriesEpisodeFallback(updatedFirst)
        saveLocalSeriesEpisodeFallback(updatedSecond)
        return try {
            requireUserId()
            val batch = db.batch()
            batch.update(
                db.collection("series_episodes").document(first.id),
                mapOf(
                    "orderIndex" to updatedFirst.orderIndex,
                    "episodeNumber" to updatedFirst.episodeNumber,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("series_episodes").document(second.id),
                mapOf(
                    "orderIndex" to updatedSecond.orderIndex,
                    "episodeNumber" to updatedSecond.episodeNumber,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "series_episodes/reorder")
            Result.success(Unit)
        }
    }

    suspend fun saveBackgroundVideo(title: String, videoUrl: String, presetKey: String? = null): Result<Unit> {
        val docId = "bg_${System.currentTimeMillis()}"
        val path = "background_videos/$docId"
        return try {
            val uid = requireUserId()
            val payload = mapOf(
                "title" to title.trim().take(100),
                "videoUrl" to videoUrl.trim().take(2000),
                "presetKey" to presetKey?.takeIf { it.isNotBlank() }?.take(60),
                "published" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("background_videos").document(docId).set(payload).await()
            db.collection("admin_upload_logs").document("log_${System.currentTimeMillis()}").set(
                mapOf(
                    "action" to "BACKGROUND_VIDEO_ADDED",
                    "targetName" to title.take(160),
                    "adminUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBackgroundVideo(videoId: String): Result<Unit> {
        if (videoId.isBlank()) return Result.failure(IllegalArgumentException("Invalid video ID"))
        try {
            appContext.sakinahDataStore.edit { prefs ->
                val deleted = prefs[PrefKeys.LOCAL_DELETED_BG_VIDEO_IDS] ?: emptySet()
                prefs[PrefKeys.LOCAL_DELETED_BG_VIDEO_IDS] = deleted + videoId
            }
        } catch (_: Exception) {
        }
        val path = "background_videos/$videoId"
        return try {
            requireUserId()
            db.collection("background_videos").document(videoId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBroadcast(broadcastId: String): Result<Unit> {
        if (broadcastId.isBlank()) return Result.failure(IllegalArgumentException("Invalid broadcast ID"))
        val path = "broadcasts/$broadcastId"
        return try {
            requireUserId()
            db.collection("broadcasts").document(broadcastId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveCustomAmbientSound(
        soundId: String = "",
        title: String,
        subtitle: String? = null,
        audioUrl: String,
        fileExtension: String? = null,
        iconName: String? = null
    ): Result<Unit> {
        val isUpdate = soundId.isNotBlank()
        val docId = (if (isUpdate) soundId else "amb_${System.currentTimeMillis()}")
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val path = "ambient_sounds/$docId"
        val cleanTitle = title.trim().take(100)
        val cleanSubtitle = subtitle?.trim()?.takeIf { it.isNotBlank() }?.take(160)
        val cleanUrl = audioUrl.trim().take(2000)
        val cleanExt = fileExtension?.trim()?.lowercase()?.takeIf { it.isNotBlank() }?.take(20)
        val cleanIcon = iconName?.trim()?.takeIf { it.isNotBlank() }?.take(60) ?: "Volume2"
        val uid = auth.currentUser?.uid ?: "local_admin"

        // Always save to local DataStore fallback immediately
        saveLocalAmbientSoundFallback(
            CustomAmbientSound(
                id = docId,
                title = cleanTitle,
                subtitle = cleanSubtitle,
                audioUrl = cleanUrl,
                fileExtension = cleanExt,
                iconName = cleanIcon,
                published = true,
                uploadedBy = uid
            )
        )

        return try {
            val authUid = requireUserId()
            val docRef = db.collection("ambient_sounds").document(docId)
            val snap = if (isUpdate) docRef.get().await() else null
            if (snap != null && snap.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "title" to cleanTitle,
                    "audioUrl" to cleanUrl,
                    "iconName" to cleanIcon,
                    "published" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                updates["subtitle"] = cleanSubtitle ?: FieldValue.delete()
                if (cleanExt != null) updates["fileExtension"] = cleanExt
                docRef.update(updates).await()
            } else {
                val payload = mapOf(
                    "title" to cleanTitle,
                    "subtitle" to cleanSubtitle,
                    "audioUrl" to cleanUrl,
                    "fileExtension" to cleanExt,
                    "iconName" to cleanIcon,
                    "published" to true,
                    "uploadedBy" to authUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            db.collection("admin_upload_logs").document("log_${System.currentTimeMillis()}").set(
                mapOf(
                    "action" to if (isUpdate) "CUSTOM_AMBIENT_UPDATED" else "CUSTOM_AMBIENT_PUBLISHED",
                    "targetName" to cleanTitle.take(160),
                    "adminUid" to authUid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            // Fallback already saved locally so UI updates smoothly even offline
            Result.success(Unit)
        }
    }

    suspend fun deleteCustomAmbientSound(soundId: String): Result<Unit> {
        val path = "ambient_sounds/$soundId"
        removeLocalAmbientSoundFallback(soundId)
        return try {
            requireUserId()
            db.collection("ambient_sounds").document(soundId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.success(Unit)
        }
    }

    suspend fun saveAppCustomization(settings: AppCustomizationSettings): Result<Unit> {
        val clean = settings.copy(
            id = "global",
            contactEmail = settings.contactEmail.trim().take(200),
            whatsapp = settings.whatsapp.trim().take(120),
            telegram = settings.telegram.trim().take(120),
            websiteUrl = settings.websiteUrl.trim().take(500),
            socialLink = settings.socialLink.trim().take(500),
            aboutText = settings.aboutText.trim().take(1000),
            defaultThemeId = settings.defaultThemeId.trim().ifBlank { "smoked_glass" }.take(40),
            defaultLanguageCode = settings.defaultLanguageCode.trim().ifBlank { "en" }.take(16),
            customAppTitle = settings.customAppTitle.trim().ifBlank { FirebaseConfig.APP_NAME }.take(60),
            customAppSubtitle = settings.customAppSubtitle.trim().take(120)
        )
        saveAppConfigLocal(clean)

        val path = "app_config/global"
        return try {
            requireUserId()
            val payload = mapOf(
                "contactEmail" to clean.contactEmail,
                "whatsapp" to clean.whatsapp,
                "telegram" to clean.telegram,
                "websiteUrl" to clean.websiteUrl,
                "socialLink" to clean.socialLink,
                "aboutText" to clean.aboutText,
                "defaultThemeId" to clean.defaultThemeId,
                "defaultLanguageCode" to clean.defaultLanguageCode,
                "customAppTitle" to clean.customAppTitle,
                "customAppSubtitle" to clean.customAppSubtitle,
                "autoPlayBackgroundVideo" to clean.autoPlayBackgroundVideo,
                "showStoriesSection" to clean.showStoriesSection,
                "showAmbientMixerOnHome" to clean.showAmbientMixerOnHome,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("app_config").document("global").set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            // Already persisted locally in DataStore fallback
            Result.success(Unit)
        }
    }

    suspend fun publishBroadcast(title: String, message: String): Result<Unit> {
        val docId = "bcast_${System.currentTimeMillis()}"
        val path = "broadcasts/$docId"
        return try {
            requireUserId()
            val payload = mapOf(
                "title" to title.trim().take(120),
                "message" to message.trim().take(600),
                "published" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("broadcasts").document(docId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun buildBackupJson(
        reciters: List<Reciter>,
        manualSurahs: List<ManualSurah>,
        stories: List<StoryEpisode>,
        backgroundVideos: List<BackgroundVideo>,
        broadcasts: List<Broadcast>,
        customAmbientSounds: List<CustomAmbientSound> = emptyList(),
        storySeries: List<StorySeries> = emptyList(),
        seriesEpisodes: List<SeriesEpisode> = emptyList()
    ): String {
        val root = JSONObject()
        root.put("appName", FirebaseConfig.APP_NAME)
        root.put("version", FirebaseConfig.APP_VERSION)
        root.put("exportedAtMillis", System.currentTimeMillis())

        root.put("reciters", JSONArray().apply {
            reciters.forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id)
                    put("name", r.name)
                    put("arabicName", r.arabicName)
                    put("country", r.country)
                    put("bio", r.bio)
                    put("photoUrl", r.photoUrl ?: "")
                    put("serverBaseUrl", r.serverBaseUrl)
                    put("availableSurahs", JSONArray(r.availableSurahs))
                    put("orderIndex", r.orderIndex)
                    put("published", r.published)
                })
            }
        })

        root.put("manualSurahs", JSONArray().apply {
            manualSurahs.forEach { m ->
                put(JSONObject().apply {
                    put("id", m.id)
                    put("reciterId", m.reciterId)
                    put("surahNumber", m.surahNumber)
                    put("title", m.title)
                    put("audioUrl", m.audioUrl)
                    put("durationLabel", m.durationLabel ?: "")
                    put("published", m.published)
                })
            }
        })

        root.put("stories", JSONArray().apply {
            stories.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id)
                    put("title", s.title)
                    put("speaker", s.speaker)
                    put("category", s.category)
                    put("mediaType", s.mediaType)
                    put("mediaUrl", s.mediaUrl)
                    put("coverUrl", s.coverUrl ?: "")
                    put("description", s.description)
                    put("published", s.published)
                })
            }
        })

        root.put("storySeries", JSONArray().apply {
            storySeries.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id)
                    put("title", s.title)
                    put("seriesType", s.seriesType)
                    put("narrator", s.narrator)
                    put("coverUrl", s.coverUrl ?: "")
                    put("description", s.description)
                    put("defaultBackgroundUrl", s.defaultBackgroundUrl ?: "")
                    put("published", s.published)
                })
            }
        })

        root.put("seriesEpisodes", JSONArray().apply {
            seriesEpisodes.forEach { ep ->
                put(JSONObject().apply {
                    put("id", ep.id)
                    put("seriesId", ep.seriesId)
                    put("episodeNumber", ep.episodeNumber)
                    put("title", ep.title)
                    put("coverUrl", ep.coverUrl ?: "")
                    put("audioUrl", ep.audioUrl)
                    put("durationLabel", ep.durationLabel ?: "")
                    put("orderIndex", ep.orderIndex)
                    put("published", ep.published)
                })
            }
        })

        root.put("backgroundVideos", JSONArray().apply {
            backgroundVideos.forEach { v ->
                put(JSONObject().apply {
                    put("id", v.id)
                    put("title", v.title)
                    put("videoUrl", v.videoUrl)
                    put("presetKey", v.presetKey ?: "")
                    put("published", v.published)
                })
            }
        })

        root.put("broadcasts", JSONArray().apply {
            broadcasts.forEach { b ->
                put(JSONObject().apply {
                    put("id", b.id)
                    put("title", b.title)
                    put("message", b.message)
                    put("published", b.published)
                })
            }
        })

        root.put("customAmbientSounds", JSONArray().apply {
            customAmbientSounds.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id)
                    put("title", s.title)
                    put("subtitle", s.subtitle ?: "")
                    put("audioUrl", s.audioUrl)
                    put("fileExtension", s.fileExtension ?: "")
                    put("iconName", s.iconName ?: "Volume2")
                    put("published", s.published)
                })
            }
        })

        return root.toString(2)
    }

    private suspend fun saveLocalAmbientSoundFallback(sound: CustomAmbientSound) {
        try {
            appContext.sakinahDataStore.edit { prefs ->
                val current = decodeLocalAmbientSounds(prefs[PrefKeys.LOCAL_AMBIENT_SOUNDS_JSON]).toMutableList()
                val idx = current.indexOfFirst { it.id == sound.id }
                if (idx >= 0) current[idx] = sound else current.add(0, sound)
                prefs[PrefKeys.LOCAL_AMBIENT_SOUNDS_JSON] = encodeLocalAmbientSounds(current)
            }
        } catch (_: Exception) {
        }
    }

    private suspend fun removeLocalAmbientSoundFallback(soundId: String) {
        try {
            appContext.sakinahDataStore.edit { prefs ->
                val current = decodeLocalAmbientSounds(prefs[PrefKeys.LOCAL_AMBIENT_SOUNDS_JSON])
                    .filterNot { it.id == soundId }
                prefs[PrefKeys.LOCAL_AMBIENT_SOUNDS_JSON] = encodeLocalAmbientSounds(current)
            }
        } catch (_: Exception) {
        }
    }

    private fun decodeLocalAmbientSounds(raw: String?): List<CustomAmbientSound> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        CustomAmbientSound(
                            id = o.optString("id"),
                            title = o.optString("title"),
                            subtitle = o.optString("subtitle").takeIf { it.isNotBlank() },
                            audioUrl = o.optString("audioUrl"),
                            fileExtension = o.optString("fileExtension").takeIf { it.isNotBlank() },
                            iconName = o.optString("iconName").takeIf { it.isNotBlank() } ?: "Volume2",
                            published = o.optBoolean("published", true),
                            uploadedBy = o.optString("uploadedBy")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeLocalAmbientSounds(list: List<CustomAmbientSound>): String {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("title", s.title)
                put("subtitle", s.subtitle ?: "")
                put("audioUrl", s.audioUrl)
                put("fileExtension", s.fileExtension ?: "")
                put("iconName", s.iconName ?: "Volume2")
                put("published", s.published)
                put("uploadedBy", s.uploadedBy)
            })
        }
        return arr.toString()
    }

    private suspend fun saveAppConfigLocal(settings: AppCustomizationSettings) {
        try {
            val obj = JSONObject().apply {
                put("contactEmail", settings.contactEmail)
                put("whatsapp", settings.whatsapp)
                put("telegram", settings.telegram)
                put("websiteUrl", settings.websiteUrl)
                put("socialLink", settings.socialLink)
                put("aboutText", settings.aboutText)
                put("defaultThemeId", settings.defaultThemeId)
                put("defaultLanguageCode", settings.defaultLanguageCode)
                put("customAppTitle", settings.customAppTitle)
                put("customAppSubtitle", settings.customAppSubtitle)
                put("autoPlayBackgroundVideo", settings.autoPlayBackgroundVideo)
                put("showStoriesSection", settings.showStoriesSection)
                put("showAmbientMixerOnHome", settings.showAmbientMixerOnHome)
            }
            appContext.sakinahDataStore.edit { prefs ->
                prefs[PrefKeys.LOCAL_APP_CONFIG_JSON] = obj.toString()
            }
        } catch (_: Exception) {
        }
    }

    private fun decodeAppConfig(raw: String?): AppCustomizationSettings? {
        if (raw.isNullOrBlank()) return null
        return try {
            val o = JSONObject(raw)
            AppCustomizationSettings(
                contactEmail = o.optString("contactEmail", "support@sakinah.app"),
                whatsapp = o.optString("whatsapp", ""),
                telegram = o.optString("telegram", ""),
                websiteUrl = o.optString("websiteUrl", ""),
                socialLink = o.optString("socialLink", ""),
                aboutText = o.optString("aboutText", "Sakinah — Quran recitation, ambient soundscapes, and Prophet stories."),
                defaultThemeId = o.optString("defaultThemeId", "smoked_glass"),
                defaultLanguageCode = o.optString("defaultLanguageCode", "en"),
                customAppTitle = o.optString("customAppTitle", FirebaseConfig.APP_NAME),
                customAppSubtitle = o.optString("customAppSubtitle", FirebaseConfig.APP_SUBTITLE),
                autoPlayBackgroundVideo = o.optBoolean("autoPlayBackgroundVideo", true),
                showStoriesSection = o.optBoolean("showStoriesSection", true),
                showAmbientMixerOnHome = o.optBoolean("showAmbientMixerOnHome", true)
            )
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun saveLocalStorySeriesFallback(series: StorySeries) {
        try {
            appContext.sakinahDataStore.edit { prefs ->
                val current = decodeLocalStorySeries(prefs[PrefKeys.LOCAL_STORY_SERIES_JSON]).toMutableList()
                val idx = current.indexOfFirst { it.id == series.id }
                if (idx >= 0) current[idx] = series else current.add(0, series)
                prefs[PrefKeys.LOCAL_STORY_SERIES_JSON] = encodeLocalStorySeries(current)
                val deleted = prefs[PrefKeys.LOCAL_DELETED_SERIES_IDS] ?: emptySet()
                if (series.id in deleted) {
                    prefs[PrefKeys.LOCAL_DELETED_SERIES_IDS] = deleted - series.id
                }
            }
        } catch (_: Exception) {
        }
    }

    private suspend fun removeLocalStorySeriesFallback(seriesId: String) {
        try {
            appContext.sakinahDataStore.edit { prefs ->
                val current = decodeLocalStorySeries(prefs[PrefKeys.LOCAL_STORY_SERIES_JSON])
                    .filterNot { it.id == seriesId }
                prefs[PrefKeys.LOCAL_STORY_SERIES_JSON] = encodeLocalStorySeries(current)
                val deleted = prefs[PrefKeys.LOCAL_DELETED_SERIES_IDS] ?: emptySet()
                prefs[PrefKeys.LOCAL_DELETED_SERIES_IDS] = deleted + seriesId
            }
        } catch (_: Exception) {
        }
    }

    private fun decodeLocalStorySeries(raw: String?): List<StorySeries> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        StorySeries(
                            id = o.optString("id"),
                            title = o.optString("title"),
                            seriesType = o.optString("seriesType", "Story"),
                            narrator = o.optString("narrator"),
                            coverUrl = o.optString("coverUrl").takeIf { it.isNotBlank() },
                            description = o.optString("description"),
                            defaultBackgroundUrl = o.optString("defaultBackgroundUrl").takeIf { it.isNotBlank() },
                            published = o.optBoolean("published", true)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeLocalStorySeries(list: List<StorySeries>): String {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("title", s.title)
                put("seriesType", s.seriesType)
                put("narrator", s.narrator)
                put("coverUrl", s.coverUrl ?: "")
                put("description", s.description)
                put("defaultBackgroundUrl", s.defaultBackgroundUrl ?: "")
                put("published", s.published)
            })
        }
        return arr.toString()
    }

    private suspend fun saveLocalSeriesEpisodeFallback(episode: SeriesEpisode) {
        try {
            appContext.sakinahDataStore.edit { prefs ->
                val current = decodeLocalSeriesEpisodes(prefs[PrefKeys.LOCAL_SERIES_EPISODES_JSON]).toMutableList()
                val idx = current.indexOfFirst { it.id == episode.id }
                if (idx >= 0) current[idx] = episode else current.add(episode)
                prefs[PrefKeys.LOCAL_SERIES_EPISODES_JSON] = encodeLocalSeriesEpisodes(current)
                val deleted = prefs[PrefKeys.LOCAL_DELETED_EPISODE_IDS] ?: emptySet()
                if (episode.id in deleted) {
                    prefs[PrefKeys.LOCAL_DELETED_EPISODE_IDS] = deleted - episode.id
                }
            }
        } catch (_: Exception) {
        }
    }

    private suspend fun removeLocalSeriesEpisodeFallback(episodeId: String) {
        try {
            appContext.sakinahDataStore.edit { prefs ->
                val current = decodeLocalSeriesEpisodes(prefs[PrefKeys.LOCAL_SERIES_EPISODES_JSON])
                    .filterNot { it.id == episodeId }
                prefs[PrefKeys.LOCAL_SERIES_EPISODES_JSON] = encodeLocalSeriesEpisodes(current)
                val deleted = prefs[PrefKeys.LOCAL_DELETED_EPISODE_IDS] ?: emptySet()
                prefs[PrefKeys.LOCAL_DELETED_EPISODE_IDS] = deleted + episodeId
            }
        } catch (_: Exception) {
        }
    }

    private fun decodeLocalSeriesEpisodes(raw: String?): List<SeriesEpisode> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        SeriesEpisode(
                            id = o.optString("id"),
                            seriesId = o.optString("seriesId"),
                            episodeNumber = o.optLong("episodeNumber", 1L),
                            title = o.optString("title"),
                            coverUrl = o.optString("coverUrl").takeIf { it.isNotBlank() },
                            audioUrl = o.optString("audioUrl"),
                            durationLabel = o.optString("durationLabel").takeIf { it.isNotBlank() },
                            orderIndex = o.optLong("orderIndex", 0L),
                            published = o.optBoolean("published", true)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeLocalSeriesEpisodes(list: List<SeriesEpisode>): String {
        val arr = JSONArray()
        list.forEach { ep ->
            arr.put(JSONObject().apply {
                put("id", ep.id)
                put("seriesId", ep.seriesId)
                put("episodeNumber", ep.episodeNumber)
                put("title", ep.title)
                put("coverUrl", ep.coverUrl ?: "")
                put("audioUrl", ep.audioUrl)
                put("durationLabel", ep.durationLabel ?: "")
                put("orderIndex", ep.orderIndex)
                put("published", ep.published)
            })
        }
        return arr.toString()
    }

    private fun decodeEpisodeProgressMap(raw: String?): Map<String, Long> {
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val result = LinkedHashMap<String, Long>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val v = obj.optLong(key, 0L)
                if (v > 0L) result[key] = v
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun encodeEpisodeProgressMap(map: Map<String, Long>): String {
        val obj = JSONObject()
        map.forEach { (k, v) ->
            if (v > 0L) obj.put(k, v)
        }
        return obj.toString()
    }

    fun observeDailyListeningSeconds(explicitUid: String? = null): Flow<Map<String, Long>> = flow {
        val uid = explicitUid?.trim()?.takeIf { it.isNotBlank() } ?: auth.currentUser?.uid
        val scopeId = resolveUserScopeId(uid)
        val localFlow = appContext.sakinahDataStore.data.map { prefs ->
            decodeEpisodeProgressMap(prefs[PrefKeys.dailyListeningSecondsKey(scopeId)])
        }
        if (uid.isNullOrBlank()) {
            emitAll(localFlow)
            return@flow
        }
        val remoteFlow = db.collection("users").document(uid).collection("insights").document("summary")
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    decodeEpisodeProgressMap(snap.getString("dailySecondsJson"))
                } else {
                    emptyMap()
                }
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(fsErr ?: error, OperationType.GET, "users/$uid/insights/summary")
                }
                emit(emptyMap())
            }
        emitAll(
            combine(remoteFlow, localFlow) { remote, local ->
                if (remote.isEmpty() && local.isEmpty()) {
                    emptyMap()
                } else {
                    val merged = LinkedHashMap<String, Long>(remote)
                    local.forEach { (dateKey, secs) ->
                        merged[dateKey] = maxOf(merged[dateKey] ?: 0L, secs)
                    }
                    merged
                }
            }
        )
    }

    fun observeBestStreakDays(explicitUid: String? = null): Flow<Int> = flow {
        val uid = explicitUid?.trim()?.takeIf { it.isNotBlank() } ?: auth.currentUser?.uid
        val scopeId = resolveUserScopeId(uid)
        val localFlow = appContext.sakinahDataStore.data.map { prefs ->
            prefs[PrefKeys.bestListeningStreakKey(scopeId)] ?: 0
        }
        if (uid.isNullOrBlank()) {
            emitAll(localFlow)
            return@flow
        }
        val remoteFlow = db.collection("users").document(uid).collection("insights").document("summary")
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    (snap.get("bestStreakDays") as? Number)?.toInt()?.coerceIn(0, 3650) ?: 0
                } else {
                    0
                }
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(0)
            }
        emitAll(combine(remoteFlow, localFlow) { remote, local -> maxOf(remote, local) })
    }

    fun observeDailyGoalMinutes(explicitUid: String? = null): Flow<Int> = flow {
        val uid = explicitUid?.trim()?.takeIf { it.isNotBlank() } ?: auth.currentUser?.uid
        val scopeId = resolveUserScopeId(uid)
        val localFlow = appContext.sakinahDataStore.data.map { prefs ->
            prefs[PrefKeys.dailyGoalMinutesKey(scopeId)]?.coerceIn(5, 240)
        }
        if (uid.isNullOrBlank()) {
            emitAll(localFlow.map { it ?: 15 })
            return@flow
        }
        val remoteFlow = db.collection("users").document(uid).collection("insights").document("summary")
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    (snap.get("dailyGoalMinutes") as? Number)?.toInt()?.coerceIn(5, 240)
                } else {
                    null
                }
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(null)
            }
        emitAll(combine(remoteFlow, localFlow) { remote, local -> remote ?: local ?: 15 })
    }

    suspend fun saveDailyGoalMinutes(
        minutes: Int,
        explicitUid: String? = null
    ) {
        val safeMinutes = minutes.coerceIn(5, 240)
        val uid = explicitUid?.trim()?.takeIf { it.isNotBlank() } ?: auth.currentUser?.uid
        val scopeId = resolveUserScopeId(uid)
        var localDailyMap: Map<String, Long> = emptyMap()
        var localBestStreak = 0
        try {
            appContext.sakinahDataStore.edit { prefs ->
                prefs[PrefKeys.dailyGoalMinutesKey(scopeId)] = safeMinutes
                localDailyMap = decodeEpisodeProgressMap(prefs[PrefKeys.dailyListeningSecondsKey(scopeId)])
                localBestStreak = (prefs[PrefKeys.bestListeningStreakKey(scopeId)] ?: 0).coerceIn(0, 3650)
            }
        } catch (_: Exception) {
        }

        if (!uid.isNullOrBlank() && auth.currentUser?.uid == uid) {
            val path = "users/$uid/insights/summary"
            val docRef = db.collection("users").document(uid).collection("insights").document("summary")
            try {
                val existingSnap = runCatching { docRef.get().await() }.getOrNull()
                val remoteMap = if (existingSnap != null && existingSnap.exists()) {
                    decodeEpisodeProgressMap(existingSnap.getString("dailySecondsJson"))
                } else {
                    emptyMap()
                }
                val remoteBest = if (existingSnap != null && existingSnap.exists()) {
                    (existingSnap.get("bestStreakDays") as? Number)?.toInt()?.coerceIn(0, 3650) ?: 0
                } else {
                    0
                }
                val mergedMap = LinkedHashMap<String, Long>(remoteMap)
                localDailyMap.forEach { (k, v) ->
                    mergedMap[k] = maxOf(mergedMap[k] ?: 0L, v)
                }
                val trimmed = if (mergedMap.size > 120) {
                    mergedMap.entries.sortedByDescending { it.key }.take(120).associate { it.key to it.value }
                } else {
                    mergedMap
                }
                val mergedJson = encodeEpisodeProgressMap(trimmed).take(20000)
                val mergedBest = maxOf(remoteBest, localBestStreak).coerceIn(0, 3650)
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "dailySecondsJson" to mergedJson,
                        "bestStreakDays" to mergedBest,
                        "dailyGoalMinutes" to safeMinutes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, path)
            }
        }
    }

    suspend fun recordListeningSeconds(
        dateKey: String,
        deltaSeconds: Long,
        currentStreakDays: Int,
        explicitUid: String? = null
    ) {
        if (dateKey.isBlank() || deltaSeconds <= 0L) return
        val uid = explicitUid?.trim()?.takeIf { it.isNotBlank() } ?: auth.currentUser?.uid
        val scopeId = resolveUserScopeId(uid)
        var savedJson = "{}"
        var savedBestStreak = currentStreakDays.coerceIn(0, 3650)
        var savedDailyGoalMinutes = 15
        try {
            appContext.sakinahDataStore.edit { prefs ->
                val dailyKey = PrefKeys.dailyListeningSecondsKey(scopeId)
                val bestKey = PrefKeys.bestListeningStreakKey(scopeId)
                val goalKey = PrefKeys.dailyGoalMinutesKey(scopeId)
                val map = decodeEpisodeProgressMap(prefs[dailyKey]).toMutableMap()
                map[dateKey] = (map[dateKey] ?: 0L) + deltaSeconds
                // Keep at most the most recent 120 days to bound preference size
                val trimmed = if (map.size > 120) {
                    map.entries.sortedByDescending { it.key }.take(120).associate { it.key to it.value }
                } else {
                    map
                }
                savedJson = encodeEpisodeProgressMap(trimmed).take(20000)
                prefs[dailyKey] = savedJson
                val prevBest = prefs[bestKey] ?: 0
                savedBestStreak = maxOf(prevBest, currentStreakDays).coerceIn(0, 3650)
                prefs[bestKey] = savedBestStreak
                savedDailyGoalMinutes = (prefs[goalKey] ?: 15).coerceIn(5, 240)
            }
        } catch (_: Exception) {
        }

        if (!uid.isNullOrBlank() && auth.currentUser?.uid == uid) {
            val path = "users/$uid/insights/summary"
            try {
                db.collection("users").document(uid).collection("insights").document("summary")
                    .set(
                        mapOf(
                            "userId" to uid,
                            "dailySecondsJson" to savedJson,
                            "bestStreakDays" to savedBestStreak,
                            "dailyGoalMinutes" to savedDailyGoalMinutes,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, path)
            }
        }
    }

    // --- Verified Available Surahs Per Reciter (Local Cache + Optional Admin Cloud Sync) ---

    fun observeVerifiedReciterSurahs(): Flow<Map<String, CachedReciterSurahs>> =
        appContext.sakinahDataStore.data.map { prefs ->
            decodeVerifiedReciterSurahs(prefs[PrefKeys.VERIFIED_RECITER_SURAHS_JSON])
        }

    suspend fun saveVerifiedReciterSurahs(
        reciterId: String,
        serverBaseUrl: String,
        surahs: List<Long>
    ) {
        if (reciterId.isBlank()) return
        val normalized = surahs.filter { it in 1L..114L }.distinct().sorted()
        try {
            appContext.sakinahDataStore.edit { prefs ->
                val map = decodeVerifiedReciterSurahs(prefs[PrefKeys.VERIFIED_RECITER_SURAHS_JSON]).toMutableMap()
                map[reciterId] = CachedReciterSurahs(
                    serverBaseUrl = serverBaseUrl.trim(),
                    surahs = normalized
                )
                prefs[PrefKeys.VERIFIED_RECITER_SURAHS_JSON] = encodeVerifiedReciterSurahs(map)
            }
        } catch (_: Exception) {
        }
    }

    suspend fun clearVerifiedReciterSurahs(reciterId: String) {
        if (reciterId.isBlank()) return
        try {
            appContext.sakinahDataStore.edit { prefs ->
                val map = decodeVerifiedReciterSurahs(prefs[PrefKeys.VERIFIED_RECITER_SURAHS_JSON]).toMutableMap()
                if (map.remove(reciterId) != null) {
                    prefs[PrefKeys.VERIFIED_RECITER_SURAHS_JSON] = encodeVerifiedReciterSurahs(map)
                }
            }
        } catch (_: Exception) {
        }
    }

    suspend fun updateReciterAvailableSurahsInCloud(reciterId: String, surahs: List<Long>) {
        if (reciterId.isBlank()) return
        try {
            requireUserId()
            val normalized = surahs.filter { it in 1L..114L }.distinct().sorted()
            val docRef = db.collection("reciters").document(reciterId)
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "availableSurahs" to normalized,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Non-admin or transient offline failure — local DataStore cache already persisted
        }
    }

    private fun decodeVerifiedReciterSurahs(raw: String?): Map<String, CachedReciterSurahs> {
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            val root = JSONObject(raw)
            val result = LinkedHashMap<String, CachedReciterSurahs>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val reciterId = keys.next()
                val entry = root.optJSONObject(reciterId) ?: continue
                val server = entry.optString("server", "")
                val arr = entry.optJSONArray("surahs") ?: continue
                val list = ArrayList<Long>(arr.length())
                for (i in 0 until arr.length()) {
                    val n = arr.optLong(i, -1L)
                    if (n in 1L..114L) list.add(n)
                }
                result[reciterId] = CachedReciterSurahs(
                    serverBaseUrl = server,
                    surahs = list.distinct().sorted()
                )
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun encodeVerifiedReciterSurahs(map: Map<String, CachedReciterSurahs>): String {
        val root = JSONObject()
        map.forEach { (reciterId, entry) ->
            val obj = JSONObject()
            obj.put("server", entry.serverBaseUrl)
            val arr = JSONArray()
            entry.surahs.forEach { arr.put(it) }
            obj.put("surahs", arr)
            root.put(reciterId, obj)
        }
        return root.toString()
    }
}
