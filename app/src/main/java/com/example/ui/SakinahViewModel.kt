package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AmbientSoundEngine
import com.example.audio.BackgroundVideoPreloader
import com.example.audio.EpisodeOfflineManager
import com.example.audio.OfflineDownloadsManager
import com.example.audio.ReciterSwitchResumeSpec
import com.example.audio.SakinahPlayerController
import com.example.audio.SurahAvailabilityScanner
import com.example.data.AdminRecord
import com.example.data.AdminUploadLog
import com.example.data.UserProfile
import com.example.data.CachedReciterSurahs
import com.example.data.AmbientChannel
import com.example.data.AmbientChannelState
import com.example.data.AppCustomizationSettings
import com.example.data.AppLanguage
import com.example.data.BackgroundVideo
import com.example.data.Broadcast
import com.example.data.CustomAmbientSound
import com.example.data.DefaultReciters
import com.example.data.DownloadedEpisodeRecord
import com.example.data.DownloadedSurahRecord
import com.example.data.ListeningInsightsUiState
import com.example.data.ManualSurah
import com.example.data.PlayableSurahTrack
import com.example.data.PlayerUiState
import com.example.data.QuranReaderLanguage
import com.example.data.QuranReaderMode
import com.example.data.QuranTafsirRepository
import com.example.data.Reciter
import com.example.data.SakinahRepository
import com.example.data.SakinahThemeMode
import com.example.data.SeriesEpisode
import com.example.data.SleepTimerOption
import com.example.data.SleepTimerUiState
import com.example.data.StoryEpisode
import com.example.data.StoryPlayerBackgroundMode
import com.example.data.StorySeries
import com.example.data.SurahCatalog
import com.example.data.UserFavorite
import com.example.data.WeekdayListeningStatus
import com.google.firebase.auth.FirebaseUser
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import com.example.ui.components.ActiveVerseSyncResult
import com.example.ui.components.buildProportionalVerseTimings
import com.example.ui.components.countTotalArabicChars
import com.example.ui.components.isPartialSurahClip
import com.example.ui.components.resolveUnifiedVerseSync

enum class SakinahTab(val label: String) {
    HOME("Home"),
    RECITERS("Reciters"),
    DOWNLOADS("Offline"),
    STORIES("Stories & Talks"),
    FAVORITES("Favorites"),
    SETTINGS("Settings"),
    ADMIN("Admin Portal")
}

@OptIn(ExperimentalCoroutinesApi::class)
class SakinahViewModel(
    private val repository: SakinahRepository,
    appContext: Context,
    private val firebaseUser: FirebaseUser
) : ViewModel() {

    private val _isAdmin = MutableStateFlow(
        repository.isPrimaryAdminEmail(firebaseUser.email) && firebaseUser.isEmailVerified
    )
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    val ambientEngine = AmbientSoundEngine(appContext)
    val backgroundVideoPreloader = BackgroundVideoPreloader(appContext)
    val offlineDownloadsManager = OfflineDownloadsManager(appContext)
    val episodeOfflineManager = EpisodeOfflineManager(appContext)
    val quranTafsirRepository = QuranTafsirRepository(appContext)

    private val _isSessionActive = MutableStateFlow(true)
    private var listeningTrackerJob: Job? = null

    private val _sleepTimerState = MutableStateFlow(SleepTimerUiState())
    val sleepTimerState: StateFlow<SleepTimerUiState> = _sleepTimerState.asStateFlow()
    private var sleepTimerJob: Job? = null

    val playerController: SakinahPlayerController = SakinahPlayerController(
        context = appContext,
        onRequestNextReciterQueue = { currentReciterId ->
            findNextReciterQueue(currentReciterId)
        },
        onResolveOfflineTrackUri = { trackId ->
            offlineDownloadsManager.getLocalUriIfAvailable(trackId)
        },
        onResolveOfflineEpisodeUri = { episodeId ->
            episodeOfflineManager.getLocalUriIfAvailable(episodeId)
        },
        onResolveReciterPhotoUrl = { reciterId ->
            reciters.value.firstOrNull { it.id == reciterId }?.photoUrl?.takeIf { it.isNotBlank() }
        },
        onEpisodeProgressUpdated = { episodeId, positionMs ->
            if (_isSessionActive.value) {
                viewModelScope.launch {
                    repository.saveEpisodeProgress(episodeId, positionMs, firebaseUser.uid)
                }
            }
        },
        onMainPlaybackActiveChanged = { active ->
            if (active) consecutiveErrorCount = 0
            ambientEngine.setMainPlaybackActive(active)
        },
        onShouldStopAtTrackCompletion = {
            _sleepTimerState.value.selectedOption == SleepTimerOption.END_OF_SURAH
        },
        onSleepEndOfSurahStopped = {
            sleepTimerJob?.cancel()
            sleepTimerJob = null
            _sleepTimerState.value = SleepTimerUiState()
            ambientEngine.setFadeMultiplier(1f)
            playerController.setVolumeScale(1f)
            _toastMessages.tryEmit("Sleep timer finished (End of Surah) — playback paused")
        },
        onQuranTrackLoadError = { failedTrack ->
            handleQuranTrackLoadError(failedTrack)
        },
        onAutoAdvancedToReciter = { nextReciterName ->
            _toastMessages.tryEmit("Now playing: $nextReciterName")
        },
        onResolveReciterSwitchSeekMs = { spec, newDurationMs ->
            resolveReciterSwitchSeekMs(spec, newDurationMs)
        }
    )

    val playerState: StateFlow<PlayerUiState> = playerController.uiState
    val playbackPositionMs: StateFlow<Long> = playerController.playbackPositionMs
    val mainAudioVolume: StateFlow<Float> = playerController.userVolume
    val mainAudioMuted: StateFlow<Boolean> = playerController.isUserMuted
    val ambientMasterVolume: StateFlow<Float> = ambientEngine.masterVolume
    val ambientMasterMuted: StateFlow<Boolean> = ambientEngine.isMasterMuted
    val ambientChannels: StateFlow<List<AmbientChannelState>> = ambientEngine.channels
    val activeCustomAmbientSound: StateFlow<CustomAmbientSound?> = ambientEngine.activeCustomSound
    val customAmbientVolume: StateFlow<Float> = ambientEngine.customVolume
    val offlineDownloads: StateFlow<List<DownloadedSurahRecord>> = offlineDownloadsManager.downloads
    val downloadProgress: StateFlow<Map<String, Int>> = offlineDownloadsManager.activeProgress
    val downloadedEpisodes: StateFlow<List<DownloadedEpisodeRecord>> = episodeOfflineManager.downloads
    val episodeDownloadProgress: StateFlow<Map<String, Int>> = episodeOfflineManager.activeProgress

    val appCustomization: StateFlow<AppCustomizationSettings> = repository.observeAppCustomization()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppCustomizationSettings())

    val activeTheme: StateFlow<SakinahThemeMode> = combine(
        repository.observeUserThemeId(),
        appCustomization
    ) { userOverrideId, globalConfig ->
        SakinahThemeMode.fromId(userOverrideId ?: globalConfig.defaultThemeId)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), SakinahThemeMode.MACOS_SMOKED_GLASS)

    val activeLanguage: StateFlow<AppLanguage> = combine(
        repository.observeUserLanguageCode(),
        appCustomization
    ) { userLangCode, globalConfig ->
        AppLanguage.fromCode(userLangCode ?: globalConfig.defaultLanguageCode)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppLanguage.ENGLISH)

    val quranReaderLanguage: StateFlow<QuranReaderLanguage> = combine(
        repository.observeQuranReaderLanguageCode(firebaseUser.uid),
        activeLanguage
    ) { savedCode, appLang ->
        if (!savedCode.isNullOrBlank()) {
            QuranReaderLanguage.fromCode(savedCode)
        } else if (appLang == AppLanguage.BENGALI) {
            QuranReaderLanguage.BENGALI
        } else {
            QuranReaderLanguage.ENGLISH
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), QuranReaderLanguage.ENGLISH)

    val quranReaderMode: StateFlow<QuranReaderMode> = repository.observeQuranReaderModeCode(firebaseUser.uid)
        .map { code -> QuranReaderMode.fromCode(code) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), QuranReaderMode.TRANSLATION)

    private val verifiedReciterSurahs: StateFlow<Map<String, CachedReciterSurahs>> =
        repository.observeVerifiedReciterSurahs()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    private val _scanningReciterIds = MutableStateFlow<Set<String>>(emptySet())
    val scanningReciterIds: StateFlow<Set<String>> = _scanningReciterIds.asStateFlow()

    private val rawRecitersFlow = _isAdmin
        .flatMapLatest { admin -> repository.observeReciters(admin) }

    val reciters: StateFlow<List<Reciter>> = combine(
        rawRecitersFlow,
        verifiedReciterSurahs
    ) { remoteReciters, verifiedMap ->
        remoteReciters.map { reciter ->
            if (reciter.isUpcoming) {
                reciter.copy(availableSurahs = emptyList())
            } else {
                val cached = verifiedMap[reciter.id]
                val reciterServerNorm = reciter.serverBaseUrl.trim().trimEnd('/')
                val cachedServerNorm = cached?.serverBaseUrl?.trim()?.trimEnd('/')
                if (cached != null && cachedServerNorm.equals(reciterServerNorm, ignoreCase = true)) {
                    reciter.copy(availableSurahs = cached.surahs)
                } else {
                    reciter
                }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DefaultReciters.seededReciters)

    val manualSurahs: StateFlow<List<ManualSurah>> = _isAdmin
        .flatMapLatest { admin -> repository.observeManualSurahs(admin) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val stories: StateFlow<List<StoryEpisode>> = _isAdmin
        .flatMapLatest { admin -> repository.observeStories(admin) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DefaultReciters.seededStories)

    val storySeries: StateFlow<List<StorySeries>> = _isAdmin
        .flatMapLatest { admin -> repository.observeStorySeries(admin) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DefaultReciters.seededStorySeries)

    val seriesEpisodes: StateFlow<List<SeriesEpisode>> = _isAdmin
        .flatMapLatest { admin -> repository.observeSeriesEpisodes(admin) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DefaultReciters.seededSeriesEpisodes)

    val episodeProgressMs: StateFlow<Map<String, Long>> = _isSessionActive
        .flatMapLatest { active ->
            if (active) repository.observeEpisodeProgressMap(firebaseUser.uid) else flowOf(emptyMap())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    val storyBackgroundMode: StateFlow<StoryPlayerBackgroundMode> = repository.observeStoryBackgroundMode()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StoryPlayerBackgroundMode.ARTWORK_GLOW)

    val storyCustomBackgroundUrl: StateFlow<String> = repository.observeStoryCustomBackgroundUrl()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), "")

    val backgroundVideos: StateFlow<List<BackgroundVideo>> = _isAdmin
        .flatMapLatest { admin -> repository.observeBackgroundVideos(admin) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DefaultReciters.seededBackgroundVideos)

    val customAmbientSounds: StateFlow<List<CustomAmbientSound>> = _isAdmin
        .flatMapLatest { admin -> repository.observeCustomAmbientSounds(admin, firebaseUser.uid) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val broadcasts: StateFlow<List<Broadcast>> = _isAdmin
        .flatMapLatest { admin -> repository.observeBroadcasts(admin) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val favorites: StateFlow<List<UserFavorite>> = _isSessionActive
        .flatMapLatest { active ->
            if (active) repository.observeFavorites(firebaseUser.uid) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val seenBroadcastIds: StateFlow<Set<String>> = _isSessionActive
        .flatMapLatest { active ->
            if (active) repository.observeSeenBroadcastIds(firebaseUser.uid) else flowOf(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val uploadLogs: StateFlow<List<AdminUploadLog>> = _isAdmin
        .flatMapLatest { admin -> repository.observeUploadLogs(admin) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val registeredUsers: StateFlow<List<UserProfile>> = _isAdmin
        .flatMapLatest { admin -> repository.observeAllUsers(admin) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val adminRecords: StateFlow<List<AdminRecord>> = _isAdmin
        .flatMapLatest { admin -> repository.observeAdminRecords(admin) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val currentUserUid: String = firebaseUser.uid

    val selectedBackgroundId: StateFlow<String> = repository.observeSelectedBackgroundId()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), "bg_preset_sanctuary")

    val activeBroadcast: StateFlow<Broadcast?> = combine(broadcasts, seenBroadcastIds) { list, seen ->
        list.firstOrNull { it.published && it.id.isNotBlank() && it.id !in seen }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private val _selectedTab = MutableStateFlow(SakinahTab.HOME)
    val selectedTab: StateFlow<SakinahTab> = _selectedTab.asStateFlow()

    private val _lastMainTab = MutableStateFlow(SakinahTab.HOME)
    val lastMainTab: StateFlow<SakinahTab> = _lastMainTab.asStateFlow()

    private val _openedReciterId = MutableStateFlow<String?>(null)
    val openedReciterId: StateFlow<String?> = _openedReciterId.asStateFlow()

    private val _openedSeriesId = MutableStateFlow<String?>(null)
    val openedSeriesId: StateFlow<String?> = _openedSeriesId.asStateFlow()

    private val _isNowPlayingExpanded = MutableStateFlow(false)
    val isNowPlayingExpanded: StateFlow<Boolean> = _isNowPlayingExpanded.asStateFlow()

    private val _isReciterSwitcherOpen = MutableStateFlow(false)
    val isReciterSwitcherOpen: StateFlow<Boolean> = _isReciterSwitcherOpen.asStateFlow()

    private val _activeVideoStory = MutableStateFlow<StoryEpisode?>(null)
    val activeVideoStory: StateFlow<StoryEpisode?> = _activeVideoStory.asStateFlow()

    private val _isShuffleEnabled = MutableStateFlow(false)
    val isShuffleEnabled: StateFlow<Boolean> = _isShuffleEnabled.asStateFlow()

    private val _liveTodayPendingSeconds = MutableStateFlow(0L)
    private val _liveTodayDateKey = MutableStateFlow(currentLocalDateKey())

    val listeningInsights: StateFlow<ListeningInsightsUiState> = _isSessionActive
        .flatMapLatest { active ->
            if (!active) {
                flowOf(buildListeningInsightsState(emptyMap(), 0, currentLocalDateKey(), 0L, 15))
            } else {
                combine(
                    repository.observeDailyListeningSeconds(firebaseUser.uid),
                    repository.observeBestStreakDays(firebaseUser.uid),
                    repository.observeDailyGoalMinutes(firebaseUser.uid),
                    _liveTodayPendingSeconds,
                    _liveTodayDateKey
                ) { savedMap, bestStreak, goalMinutes, pendingSecs, activeDateKey ->
                    buildListeningInsightsState(
                        savedSecondsByDate = savedMap,
                        storedBestStreak = bestStreak,
                        pendingTodayDateKey = activeDateKey,
                        pendingTodaySeconds = pendingSecs,
                        dailyGoalMinutes = goalMinutes
                    )
                }
            }
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            buildListeningInsightsState(emptyMap(), 0, currentLocalDateKey(), 0L, 15)
        )

    private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessages: SharedFlow<String> = _toastMessages.asSharedFlow()

    init {
        viewModelScope.launch {
            try {
                val adminVerified = repository.ensureUserProfileAndCheckAdmin(firebaseUser)
                _isAdmin.value = adminVerified
                if (adminVerified) {
                    repository.seedCatalogIfEmptyAsAdmin()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
            }
        }
        viewModelScope.launch {
            try {
                val isPrimary = repository.isPrimaryAdminEmail(firebaseUser.email) && firebaseUser.isEmailVerified
                repository.observeIsCurrentUserDocAdmin(firebaseUser.uid).collect { isDocAdmin ->
                    val effective = isPrimary || isDocAdmin
                    if (_isAdmin.value != effective) {
                        _isAdmin.value = effective
                        if (effective) {
                            repository.seedCatalogIfEmptyAsAdmin()
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
            }
        }
        viewModelScope.launch {
            try {
                customAmbientSounds.collect { sounds ->
                    ambientEngine.syncCustomCatalog(sounds)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
            }
        }
        viewModelScope.launch {
            try {
                appCustomization.collect { cfg ->
                    backgroundVideoPreloader.setAutoPlayEnabled(cfg.autoPlayBackgroundVideo)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
            }
        }
        viewModelScope.launch {
            try {
                combine(backgroundVideos, selectedBackgroundId) { videos, selectedId ->
                    val active = videos.firstOrNull { it.id == selectedId } ?: videos.firstOrNull()
                    active?.videoUrl?.trim().orEmpty()
                }.collect { url ->
                    backgroundVideoPreloader.preloadVideo(url)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
            }
        }
        viewModelScope.launch {
            try {
                val savedMainVol = repository.observeMainAudioVolume().first()
                val savedMainMuted = repository.observeMainAudioMuted().first()
                val savedAmbientVol = repository.observeAmbientMasterVolume().first()
                val savedAmbientMuted = repository.observeAmbientMasterMuted().first()
                playerController.setUserVolume(savedMainVol)
                playerController.setUserMuted(savedMainMuted)
                ambientEngine.setMasterVolume(savedAmbientVol)
                ambientEngine.setMasterMuted(savedAmbientMuted)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
            }
        }
        // Real-time daily listening tracker: ticks 1s while audio plays, flushes every 5s or on pause
        listeningTrackerJob = viewModelScope.launch {
            var unsavedTicks = 0L
            var trackedDateKey = currentLocalDateKey()
            while (_isSessionActive.value) {
                delay(1000L)
                if (!_isSessionActive.value) break
                val todayKey = currentLocalDateKey()
                if (todayKey != trackedDateKey) {
                    if (unsavedTicks > 0L) {
                        val streakNow = listeningInsights.value.currentStreakDays
                        repository.recordListeningSeconds(trackedDateKey, unsavedTicks, streakNow, firebaseUser.uid)
                        unsavedTicks = 0L
                        _liveTodayPendingSeconds.value = 0L
                    }
                    trackedDateKey = todayKey
                    _liveTodayDateKey.value = todayKey
                }
                if (playerState.value.isPlaying && playerState.value.currentSource != null) {
                    unsavedTicks += 1L
                    _liveTodayPendingSeconds.value = unsavedTicks
                    if (unsavedTicks >= 5L) {
                        val toFlush = unsavedTicks
                        val streakNow = listeningInsights.value.currentStreakDays.coerceAtLeast(1)
                        unsavedTicks = 0L
                        _liveTodayPendingSeconds.value = 0L
                        repository.recordListeningSeconds(trackedDateKey, toFlush, streakNow, firebaseUser.uid)
                    }
                } else if (unsavedTicks > 0L) {
                    val toFlush = unsavedTicks
                    val streakNow = listeningInsights.value.currentStreakDays.coerceAtLeast(1)
                    unsavedTicks = 0L
                    _liveTodayPendingSeconds.value = 0L
                    repository.recordListeningSeconds(trackedDateKey, toFlush, streakNow, firebaseUser.uid)
                }
            }
        }
    }

    /**
     * Immediately resets all in-memory user-scoped session state (Favorites, Insights, recent activity,
     * playback, and navigation) on sign-out so zero previous account data can remain visible or leak
     * into another account.
     */
    fun resetSessionStateOnSignOut() {
        _isSessionActive.value = false
        listeningTrackerJob?.cancel()
        listeningTrackerJob = null
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        _sleepTimerState.value = SleepTimerUiState()
        _liveTodayPendingSeconds.value = 0L
        _isNowPlayingExpanded.value = false
        _isReciterSwitcherOpen.value = false
        _openedReciterId.value = null
        _openedSeriesId.value = null
        _activeVideoStory.value = null
        _selectedTab.value = SakinahTab.HOME
        _lastMainTab.value = SakinahTab.HOME
        playerController.stopPlayback()
        ambientEngine.stopAll()
    }

    fun selectTab(tab: SakinahTab) {
        if (tab == SakinahTab.ADMIN && !_isAdmin.value) return
        if (tab in listOf(SakinahTab.HOME, SakinahTab.RECITERS, SakinahTab.STORIES, SakinahTab.DOWNLOADS)) {
            _lastMainTab.value = tab
        }
        _selectedTab.value = tab
        _openedReciterId.value = null
        _openedSeriesId.value = null
    }

    fun returnToMainTab() {
        _selectedTab.value = _lastMainTab.value
        _openedReciterId.value = null
        _openedSeriesId.value = null
    }

    fun openReciterProfile(reciterId: String) {
        val target = reciters.value.firstOrNull { it.id == reciterId }
        if (target?.isUpcoming == true) {
            _toastMessages.tryEmit("${target.name} is coming soon")
            return
        }
        _openedSeriesId.value = null
        _openedReciterId.value = reciterId
        if (target != null) {
            ensureReciterSurahsDetected(target)
        }
    }

    fun closeReciterProfile() {
        _openedReciterId.value = null
    }

    fun ensureReciterSurahsDetected(reciter: Reciter, forceRescan: Boolean = false) {
        if (reciter.id.isBlank() || reciter.isUpcoming || reciter.serverBaseUrl.isBlank()) return
        val normalizedServer = reciter.serverBaseUrl.trim().trimEnd('/')
        if (!forceRescan) {
            val cached = verifiedReciterSurahs.value[reciter.id]
            if (cached != null && cached.serverBaseUrl.trim().trimEnd('/').equals(normalizedServer, ignoreCase = true)) {
                return
            }
        }
        if (reciter.id in _scanningReciterIds.value) return

        viewModelScope.launch {
            _scanningReciterIds.value = _scanningReciterIds.value + reciter.id
            try {
                val res = SurahAvailabilityScanner.detectAvailableSurahs(reciter.serverBaseUrl)
                res.onSuccess { detected ->
                    repository.saveVerifiedReciterSurahs(
                        reciterId = reciter.id,
                        serverBaseUrl = reciter.serverBaseUrl.trim(),
                        surahs = detected
                    )
                    if (_isAdmin.value && detected != reciter.availableSurahs) {
                        repository.updateReciterAvailableSurahsInCloud(reciter.id, detected)
                    }
                }
            } finally {
                _scanningReciterIds.value = _scanningReciterIds.value - reciter.id
            }
        }
    }

    suspend fun autoDetectSurahsForServerUrl(serverBaseUrl: String): Result<List<Long>> =
        SurahAvailabilityScanner.detectAvailableSurahs(serverBaseUrl)

    private var consecutiveErrorCount = 0
    private var lastErrorReciterId: String? = null

    private fun handleQuranTrackLoadError(failedTrack: PlayableSurahTrack) {
        if (lastErrorReciterId == failedTrack.reciterId) {
            consecutiveErrorCount++
        } else {
            lastErrorReciterId = failedTrack.reciterId
            consecutiveErrorCount = 1
        }

        val reciter = reciters.value.firstOrNull { it.id == failedTrack.reciterId }
        val failedSurahNumber = failedTrack.surahInfo.number.toLong()

        // Exclude this missing Surah number from the reciter's cached availableSurahs immediately
        if (reciter != null && !failedTrack.isManualUpload) {
            val updatedSurahs = reciter.availableSurahs.filter { it != failedSurahNumber }
            viewModelScope.launch {
                repository.saveVerifiedReciterSurahs(
                    reciterId = reciter.id,
                    serverBaseUrl = reciter.serverBaseUrl.trim(),
                    surahs = updatedSurahs
                )
                if (_isAdmin.value) {
                    repository.updateReciterAvailableSurahsInCloud(reciter.id, updatedSurahs)
                }
            }
        }

        if (consecutiveErrorCount == 1) {
            _toastMessages.tryEmit("This Surah is not recorded by this reciter")
        }

        // Prevent runaway skip loops if device is completely offline
        if (consecutiveErrorCount >= 5) {
            consecutiveErrorCount = 0
            playerController.stopPlayback()
            _toastMessages.tryEmit("Unable to stream remaining Surahs. Check your connection.")
            return
        }

        // Advance strictly to this SAME reciter's next available Surah (never cross-reciter fallback)
        val currentState = playerState.value
        val currentQueue = currentState.queue
        val currentIdx = currentState.queueIndex.coerceAtLeast(0)
        val remainingQueue = currentQueue.filterNot {
            it.reciterId == failedTrack.reciterId && it.trackId == failedTrack.trackId
        }

        if (remainingQueue.isEmpty()) {
            consecutiveErrorCount = 0
            playerController.stopPlayback()
            return
        }

        val nextIdx = if (currentIdx < remainingQueue.size) currentIdx else 0
        val keepAmbient = ambientChannels.value.any { it.enabled } || activeCustomAmbientSound.value != null
        playerController.playQuranQueue(
            tracks = remainingQueue,
            startIndex = nextIdx,
            preserveAmbientOnAdvance = keepAmbient
        )
    }

    fun openStorySeries(seriesId: String) {
        _openedReciterId.value = null
        _openedSeriesId.value = seriesId
    }

    fun closeStorySeries() {
        _openedSeriesId.value = null
    }

    fun expandNowPlaying() {
        if (playerState.value.currentSource != null) {
            _isNowPlayingExpanded.value = true
            backgroundVideoPreloader.playSynchronously()
        }
    }

    fun collapseNowPlaying() {
        _isNowPlayingExpanded.value = false
        if (!appCustomization.value.autoPlayBackgroundVideo) {
            backgroundVideoPreloader.pause()
        }
    }

    fun openReciterSwitcher() {
        if (playerState.value.currentSource is com.example.data.PlaybackSource.QuranTrack) {
            _isReciterSwitcherOpen.value = true
        }
    }

    fun closeReciterSwitcher() {
        _isReciterSwitcherOpen.value = false
    }

    fun switchReciterForCurrentSurah(reciter: Reciter) {
        if (reciter.isUpcoming) {
            _toastMessages.tryEmit("${reciter.name} is coming soon")
            return
        }
        val currentTrack = (playerState.value.currentSource as? com.example.data.PlaybackSource.QuranTrack)?.track ?: return
        if (currentTrack.reciterId == reciter.id) {
            _isReciterSwitcherOpen.value = false
            return
        }

        ensureReciterSurahsDetected(reciter)
        val queue = playableTracksForReciter(reciter)
        if (queue.isEmpty()) {
            _toastMessages.tryEmit("${reciter.name} currently has 0 recorded Surahs.")
            return
        }

        val currentSurahNumber = currentTrack.surahInfo.number
        val matchingIndex = queue.indexOfFirst { it.surahInfo.number == currentSurahNumber }
        val targetIndex = if (matchingIndex != -1) matchingIndex else 0
        if (matchingIndex == -1) {
            val firstTrack = queue.first()
            _toastMessages.tryEmit(
                "${reciter.name} hasn't recorded ${currentTrack.surahInfo.englishName} — playing ${firstTrack.surahInfo.englishName}"
            )
        }

        // Capture current playback position, active Ayah (verse_key), progressRatio, and isPlaying BEFORE switching
        val resumeSpec: ReciterSwitchResumeSpec? = if (matchingIndex != -1) {
            val curState = playerState.value
            val currentPosMs = playbackPositionMs.value.coerceAtLeast(0L)
            val currentDurMs = curState.durationMs.coerceAtLeast(0L)
            val progressRatio = if (currentDurMs > 0L) {
                (currentPosMs.toDouble() / currentDurMs.toDouble()).coerceIn(0.0, 1.0)
            } else {
                0.0
            }
            val wasPlaying = curState.isPlaying || (curState.isBuffering && currentPosMs == 0L)

            val cachedPayload = quranTafsirRepository.getCachedIfAvailable(currentSurahNumber)
            val cachedOldExact = quranTafsirRepository
                .getCachedExactTimestamps(currentTrack.reciterName, currentSurahNumber)
                .orEmpty()

            var capturedVerseIndex: Int? = null
            var capturedVerseKey: String? = null
            if (cachedPayload != null && cachedPayload.ayahs.isNotEmpty()) {
                val propTimings = buildProportionalVerseTimings(currentSurahNumber, cachedPayload.ayahs)
                when (
                    val sync = resolveUnifiedVerseSync(
                        positionMs = currentPosMs,
                        durationMs = currentDurMs,
                        payload = cachedPayload,
                        exactTimestamps = cachedOldExact,
                        proportionalTimings = propTimings
                    )
                ) {
                    is ActiveVerseSyncResult.Synced -> {
                        capturedVerseIndex = sync.activeIndex
                        capturedVerseKey = sync.verseKey
                    }
                    ActiveVerseSyncResult.PartialClipFreeRead -> {
                        capturedVerseIndex = null
                        capturedVerseKey = null
                    }
                }
            } else if (cachedOldExact.isNotEmpty()) {
                val matched = cachedOldExact.firstOrNull { currentPosMs >= it.timestampFromMs && currentPosMs < it.timestampToMs }
                    ?: cachedOldExact.lastOrNull { currentPosMs >= it.timestampFromMs }
                    ?: cachedOldExact.first()
                capturedVerseKey = matched.verseKey
                capturedVerseIndex = (matched.numberInSurah - 1).coerceAtLeast(0)
            } else if (progressRatio > 0.0) {
                val estAyah = ((progressRatio * currentTrack.surahInfo.ayahCount).toInt() + 1)
                    .coerceIn(1, currentTrack.surahInfo.ayahCount)
                capturedVerseIndex = estAyah - 1
                capturedVerseKey = "$currentSurahNumber:$estAyah"
            }

            // Prefetch Surah text & new reciter's Quran.com v4 exact timestamps while audio prepares
            viewModelScope.launch {
                runCatching { quranTafsirRepository.getSurahReaderData(currentSurahNumber) }
            }
            viewModelScope.launch {
                runCatching { quranTafsirRepository.getExactTimestampsForReciter(reciter.name, currentSurahNumber) }
            }

            ReciterSwitchResumeSpec(
                surahNumber = currentSurahNumber,
                newReciterName = reciter.name,
                savedVerseKey = capturedVerseKey,
                savedVerseIndex = capturedVerseIndex,
                savedTimeMs = currentPosMs,
                progressRatio = progressRatio,
                preserveIsPlaying = wasPlaying
            )
        } else {
            null
        }

        consecutiveErrorCount = 0
        val keepAmbient = ambientChannels.value.any { it.enabled } || activeCustomAmbientSound.value != null
        _isReciterSwitcherOpen.value = false
        if (resumeSpec == null || resumeSpec.preserveIsPlaying) {
            backgroundVideoPreloader.playSynchronously()
        }
        playerController.playQuranQueue(
            tracks = queue,
            startIndex = targetIndex,
            preserveAmbientOnAdvance = keepAmbient,
            resumeSpec = resumeSpec
        )
    }

    /**
     * Resolves exact seek position (ms) once the newly selected reciter's audio metadata loads:
     * 1) If new track is a partial/mid-Surah clip (`totalArabicChars / newDurationSec > 35`), start safely at 0.
     * 2) If exact Quran.com v4 timestamps exist for the new reciter & saved verse_key matches, seek directly to timestamp_from.
     * 3) Otherwise, seek proportionally to `min(progressRatio * newDurationMs, max(0, newDurationMs - 2000))`.
     */
    private suspend fun resolveReciterSwitchSeekMs(
        spec: ReciterSwitchResumeSpec,
        newDurationMs: Long
    ): Long {
        if (newDurationMs <= 0L) return 0L

        val payload = quranTafsirRepository.getCachedIfAvailable(spec.surahNumber)
            ?: withTimeoutOrNull(1_200L) {
                quranTafsirRepository.getSurahReaderData(spec.surahNumber).getOrNull()
            }
        val totalArabicChars = payload?.let { countTotalArabicChars(it.ayahs) }
            ?: (SurahCatalog.getByNumber(spec.surahNumber).ayahCount * 65)

        // 1) Guard against partial/mid-Surah clips so we never seek out of bounds
        if (isPartialSurahClip(totalArabicChars, newDurationMs)) {
            return 0L
        }

        // 2) Exact Quran.com v4 timestamp seek if supported reciter & saved verse_key exists
        val exactTimestamps = quranTafsirRepository.getCachedExactTimestamps(spec.newReciterName, spec.surahNumber)
            ?: withTimeoutOrNull(1_400L) {
                quranTafsirRepository.getExactTimestampsForReciter(spec.newReciterName, spec.surahNumber)
            }.orEmpty()

        if (exactTimestamps.isNotEmpty() && !spec.savedVerseKey.isNullOrBlank()) {
            val matched = exactTimestamps.firstOrNull { it.verseKey == spec.savedVerseKey }
                ?: spec.savedVerseIndex?.let { idx ->
                    exactTimestamps.firstOrNull { it.numberInSurah == idx + 1 }
                }
            if (matched != null && matched.timestampFromMs in 0L until newDurationMs) {
                return matched.timestampFromMs
            }
        }

        // 3) Proportional seek fallback for custom or unmapped full-Surah reciters
        return if (spec.progressRatio > 0.0) {
            minOf((spec.progressRatio * newDurationMs).toLong(), maxOf(0L, newDurationMs - 2_000L))
        } else {
            0L
        }
    }

    fun togglePlayPauseSynced() {
        val willStart = !playerState.value.isPlaying
        if (willStart) {
            backgroundVideoPreloader.playSynchronously()
        }
        playerController.togglePlayPause()
    }

    fun openVideoStory(episode: StoryEpisode) {
        playerController.pauseIfPlaying()
        backgroundVideoPreloader.pause()
        _activeVideoStory.value = episode
    }

    fun closeVideoStory() {
        _activeVideoStory.value = null
        if (appCustomization.value.autoPlayBackgroundVideo) {
            backgroundVideoPreloader.playSynchronously()
        }
    }

    fun playableTracksForReciter(reciter: Reciter): List<PlayableSurahTrack> =
        DefaultReciters.resolvePlayableTracks(reciter, manualSurahs.value)

    fun surahCountForReciter(reciter: Reciter): Int =
        DefaultReciters.countDistinctAvailableSurahs(reciter, manualSurahs.value)

    fun playReciterSurah(reciter: Reciter, startTrackIndex: Int = 0) {
        if (reciter.isUpcoming) {
            _toastMessages.tryEmit("${reciter.name} is coming soon")
            return
        }
        ensureReciterSurahsDetected(reciter)
        val queue = playableTracksForReciter(reciter)
        if (queue.isEmpty()) {
            _toastMessages.tryEmit("${reciter.name} currently has 0 recorded Surahs.")
            return
        }
        consecutiveErrorCount = 0
        backgroundVideoPreloader.playSynchronously()
        playerController.playQuranQueue(queue, startTrackIndex)
    }

    fun toggleShuffleForReciter(reciter: Reciter) {
        if (reciter.isUpcoming) {
            _toastMessages.tryEmit("${reciter.name} is coming soon")
            return
        }
        val nextShuffle = !_isShuffleEnabled.value
        _isShuffleEnabled.value = nextShuffle
        if (nextShuffle) {
            val queue = playableTracksForReciter(reciter)
            if (queue.isNotEmpty()) {
                val shuffledQueue = queue.shuffled()
                consecutiveErrorCount = 0
                backgroundVideoPreloader.playSynchronously()
                playerController.playQuranQueue(shuffledQueue, 0)
                _toastMessages.tryEmit("Shuffle on • Playing ${reciter.name}")
            } else {
                _toastMessages.tryEmit("Shuffle enabled")
            }
        } else {
            _toastMessages.tryEmit("Shuffle off")
        }
    }

    fun playOrToggleReciterPrimary(reciter: Reciter) {
        if (reciter.isUpcoming) {
            _toastMessages.tryEmit("${reciter.name} is coming soon")
            return
        }
        val activeQuran = (playerState.value.currentSource as? com.example.data.PlaybackSource.QuranTrack)?.track
        if (activeQuran != null && activeQuran.reciterId == reciter.id) {
            togglePlayPauseSynced()
            return
        }
        ensureReciterSurahsDetected(reciter)
        val queue = playableTracksForReciter(reciter)
        if (queue.isEmpty()) {
            _toastMessages.tryEmit("${reciter.name} currently has 0 recorded Surahs.")
            return
        }
        consecutiveErrorCount = 0
        val targetQueue = if (_isShuffleEnabled.value) queue.shuffled() else queue
        backgroundVideoPreloader.playSynchronously()
        playerController.playQuranQueue(targetQueue, 0)
    }

    fun continueListening() {
        val current = playerState.value.currentSource
        if (current != null) {
            if (!playerState.value.isPlaying) {
                togglePlayPauseSynced()
            }
            expandNowPlaying()
            return
        }
        val firstReciter = reciters.value
            .filter { it.published && !it.isUpcoming }
            .sortedBy { it.orderIndex }
            .firstOrNull { DefaultReciters.countDistinctAvailableSurahs(it, manualSurahs.value) > 0 }
        if (firstReciter != null) {
            playReciterSurah(firstReciter, 0)
            expandNowPlaying()
        } else {
            _toastMessages.tryEmit("Select a reciter or story to begin listening.")
        }
    }

    private fun currentLocalDateKey(calendar: Calendar = Calendar.getInstance()): String {
        val year = calendar.get(Calendar.YEAR)
        val month = calendar.get(Calendar.MONTH) + 1
        val day = calendar.get(Calendar.DAY_OF_MONTH)
        return String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
    }

    fun setDailyGoalMinutes(minutes: Int) {
        if (!_isSessionActive.value) return
        val clamped = minutes.coerceIn(5, 240)
        viewModelScope.launch {
            repository.saveDailyGoalMinutes(clamped, explicitUid = firebaseUser.uid)
            _toastMessages.tryEmit("Daily goal updated to $clamped min")
        }
    }

    private fun buildListeningInsightsState(
        savedSecondsByDate: Map<String, Long>,
        storedBestStreak: Int,
        pendingTodayDateKey: String,
        pendingTodaySeconds: Long,
        dailyGoalMinutes: Int = 15
    ): ListeningInsightsUiState {
        val merged = LinkedHashMap<String, Long>(savedSecondsByDate)
        if (pendingTodaySeconds > 0L) {
            merged[pendingTodayDateKey] = (merged[pendingTodayDateKey] ?: 0L) + pendingTodaySeconds
        }

        val todayCal = Calendar.getInstance()
        val todayKey = currentLocalDateKey(todayCal)
        val todaySeconds = merged[todayKey] ?: 0L

        // Build Mon..Sun week statuses
        val dow = todayCal.get(Calendar.DAY_OF_WEEK) // Sunday = 1, Monday = 2, ..., Saturday = 7
        val offsetFromMonday = if (dow == Calendar.SUNDAY) 6 else dow - Calendar.MONDAY
        val mondayCal = (todayCal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, -offsetFromMonday)
        }
        val dayLabels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        val weekDays = dayLabels.mapIndexed { index, label ->
            val cal = (mondayCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, index)
            }
            val key = currentLocalDateKey(cal)
            WeekdayListeningStatus(
                shortLabel = label,
                dateKey = key,
                secondsListened = merged[key] ?: 0L,
                isToday = index == offsetFromMonday,
                isFuture = index > offsetFromMonday
            )
        }
        val thisWeekSeconds = weekDays.sumOf { it.secondsListened }

        // Compute current streak (consecutive days ending today, or ending yesterday if today hasn't started yet)
        val streakCursor = todayCal.clone() as Calendar
        if ((merged[todayKey] ?: 0L) <= 0L) {
            streakCursor.add(Calendar.DAY_OF_YEAR, -1)
        }
        var currentStreak = 0
        while (currentStreak < 365) {
            val k = currentLocalDateKey(streakCursor)
            if ((merged[k] ?: 0L) > 0L) {
                currentStreak += 1
                streakCursor.add(Calendar.DAY_OF_YEAR, -1)
            } else {
                break
            }
        }

        val recordStreak = maxOf(storedBestStreak, currentStreak)
        return ListeningInsightsUiState(
            todaySeconds = todaySeconds,
            dailyGoalSeconds = dailyGoalMinutes.coerceIn(5, 240) * 60L,
            currentStreakDays = currentStreak,
            thisWeekSeconds = thisWeekSeconds,
            recordStreakDays = recordStreak,
            weekDays = weekDays
        )
    }

    fun playOfflineRecord(record: DownloadedSurahRecord) {
        val reciter = reciters.value.firstOrNull { it.id == record.reciterId }
        val surahInfo = SurahCatalog.getByNumber(record.surahNumber)
        val offlineTrack = PlayableSurahTrack(
            trackId = record.trackId,
            reciterId = record.reciterId,
            reciterName = record.reciterName,
            reciterArabicName = record.reciterArabicName,
            surahInfo = surahInfo,
            audioUrl = android.net.Uri.fromFile(java.io.File(record.localFilePath)).toString(),
            customTitle = record.customTitle
        )
        val allOfflineTracks = offlineDownloads.value.map { r ->
            PlayableSurahTrack(
                trackId = r.trackId,
                reciterId = r.reciterId,
                reciterName = r.reciterName,
                reciterArabicName = r.reciterArabicName,
                surahInfo = SurahCatalog.getByNumber(r.surahNumber),
                audioUrl = android.net.Uri.fromFile(java.io.File(r.localFilePath)).toString(),
                customTitle = r.customTitle
            )
        }.ifEmpty { listOf(offlineTrack) }
        val idx = allOfflineTracks.indexOfFirst { it.trackId == record.trackId }.coerceAtLeast(0)
        backgroundVideoPreloader.playSynchronously()
        playerController.playQuranQueue(allOfflineTracks, idx)
    }

    fun playTrackInCurrentQueue(index: Int) {
        val queue = playerState.value.queue
        if (queue.isNotEmpty() && index in queue.indices) {
            backgroundVideoPreloader.playSynchronously()
            playerController.playQuranQueue(queue, index)
        }
    }

    fun playAudioStory(episode: StoryEpisode) {
        backgroundVideoPreloader.playSynchronously()
        playerController.playAudioStory(episode)
    }

    fun episodesForSeries(seriesId: String, includeDrafts: Boolean = false): List<SeriesEpisode> =
        seriesEpisodes.value
            .filter { it.seriesId == seriesId && (includeDrafts || it.published) }
            .sortedWith(compareBy({ it.orderIndex }, { it.episodeNumber }))

    fun playSeriesEpisode(series: StorySeries, episode: SeriesEpisode) {
        val queue = episodesForSeries(series.id, includeDrafts = _isAdmin.value)
            .ifEmpty { listOf(episode) }
        val index = queue.indexOfFirst { it.id == episode.id }.coerceAtLeast(0)
        val resumeMs = episodeProgressMs.value[episode.id] ?: 0L
        backgroundVideoPreloader.playSynchronously()
        playerController.playSeriesEpisodeQueue(
            series = series,
            episodes = queue,
            startIndex = index,
            resumePositionMs = resumeMs
        )
    }

    fun playSeriesPrimaryAction(series: StorySeries) {
        val current = playerState.value.currentSource
        if (current is com.example.data.PlaybackSource.SeriesEpisodeTrack && current.series.id == series.id) {
            togglePlayPauseSynced()
            return
        }
        val queue = episodesForSeries(series.id, includeDrafts = _isAdmin.value)
        if (queue.isEmpty()) {
            _toastMessages.tryEmit("No episodes published for ${series.title} yet.")
            return
        }
        val progressMap = episodeProgressMs.value
        val inProgressIndex = queue.indexOfFirst { (progressMap[it.id] ?: 0L) > 0L }
        val startIndex = if (inProgressIndex >= 0) inProgressIndex else 0
        val startEp = queue[startIndex]
        backgroundVideoPreloader.playSynchronously()
        playerController.playSeriesEpisodeQueue(
            series = series,
            episodes = queue,
            startIndex = startIndex,
            resumePositionMs = progressMap[startEp.id] ?: 0L
        )
    }

    fun playEpisodeInCurrentQueue(index: Int) {
        val state = playerState.value
        val series = state.episodeQueueSeries ?: return
        val queue = state.episodeQueue
        if (queue.isNotEmpty() && index in queue.indices) {
            val ep = queue[index]
            val resumeMs = episodeProgressMs.value[ep.id] ?: 0L
            backgroundVideoPreloader.playSynchronously()
            playerController.playSeriesEpisodeQueue(
                series = series,
                episodes = queue,
                startIndex = index,
                resumePositionMs = resumeMs
            )
        }
    }

    fun playOfflineEpisodeRecord(record: DownloadedEpisodeRecord) {
        val series = storySeries.value.firstOrNull { it.id == record.seriesId } ?: StorySeries(
            id = record.seriesId,
            title = record.seriesTitle,
            narrator = record.narrator,
            coverUrl = record.coverUrl
        )
        val episode = seriesEpisodes.value.firstOrNull { it.id == record.episodeId } ?: SeriesEpisode(
            id = record.episodeId,
            seriesId = record.seriesId,
            episodeNumber = record.episodeNumber,
            title = record.episodeTitle,
            coverUrl = record.coverUrl,
            audioUrl = android.net.Uri.fromFile(java.io.File(record.localFilePath)).toString(),
            durationLabel = record.durationLabel
        )
        playSeriesEpisode(series, episode)
    }

    fun downloadEpisodeOffline(series: StorySeries, episode: SeriesEpisode) {
        viewModelScope.launch {
            episodeOfflineManager.downloadEpisode(series, episode)
                .onSuccess {
                    _toastMessages.tryEmit("${episode.title} saved for offline playback")
                }
                .onFailure { err ->
                    _toastMessages.tryEmit("Episode download failed: ${err.localizedMessage ?: "Connection error"}")
                }
        }
    }

    fun downloadEntireSeriesOffline(series: StorySeries) {
        val episodes = episodesForSeries(series.id, includeDrafts = false)
        if (episodes.isEmpty()) {
            _toastMessages.tryEmit("No episodes available to download")
            return
        }
        val toDownload = episodes.filterNot { episodeOfflineManager.isDownloaded(it.id) }
        if (toDownload.isEmpty()) {
            _toastMessages.tryEmit("All episodes of ${series.title} are already offline")
            return
        }
        _toastMessages.tryEmit("Downloading ${toDownload.size} episode(s) for offline playback...")
        viewModelScope.launch {
            var ok = 0
            for (ep in toDownload) {
                val res = episodeOfflineManager.downloadEpisode(series, ep)
                if (res.isSuccess) ok++
            }
            _toastMessages.tryEmit("Saved $ok/${toDownload.size} episodes of ${series.title} offline")
        }
    }

    fun deleteOfflineEpisode(episodeId: String) {
        viewModelScope.launch {
            if (episodeOfflineManager.deleteDownload(episodeId)) {
                _toastMessages.tryEmit("Removed offline episode")
            }
        }
    }

    // --- Dual Volume & Story Background Controls ---

    fun setMainAudioVolume(volume: Float) {
        playerController.setUserVolume(volume)
        viewModelScope.launch {
            repository.setMainAudioVolume(volume)
            if (volume > 0.01f) repository.setMainAudioMuted(false)
        }
    }

    fun toggleMainAudioMute() {
        playerController.toggleUserMute()
        val muted = playerController.isUserMuted.value
        viewModelScope.launch {
            repository.setMainAudioMuted(muted)
        }
    }

    fun setAmbientMasterVolume(volume: Float) {
        ambientEngine.setMasterVolume(volume)
        viewModelScope.launch {
            repository.setAmbientMasterVolume(volume)
            if (volume > 0.01f) repository.setAmbientMasterMuted(false)
        }
    }

    fun toggleAmbientMasterMute() {
        ambientEngine.toggleMasterMute()
        val muted = ambientEngine.isMasterMuted.value
        viewModelScope.launch {
            repository.setAmbientMasterMuted(muted)
        }
    }

    fun setStoryBackgroundMode(mode: StoryPlayerBackgroundMode) {
        viewModelScope.launch {
            repository.setStoryBackgroundMode(mode)
        }
    }

    fun setStoryCustomBackgroundUrl(url: String) {
        viewModelScope.launch {
            repository.setStoryCustomBackgroundUrl(url)
            if (url.isNotBlank()) {
                repository.setStoryBackgroundMode(StoryPlayerBackgroundMode.CUSTOM_MEDIA)
            }
        }
    }

    private fun findNextReciterQueue(currentReciterId: String): List<PlayableSurahTrack> {
        val ordered = reciters.value
            .filter { it.published && !it.isUpcoming }
            .sortedBy { it.orderIndex }
        if (ordered.isEmpty()) return emptyList()
        val currentIdx = ordered.indexOfFirst { it.id == currentReciterId }
        val startSearch = if (currentIdx == -1) 0 else currentIdx + 1
        for (offset in ordered.indices) {
            val idx = (startSearch + offset) % ordered.size
            val candidate = ordered[idx]
            if (candidate.id == currentReciterId && ordered.size > 1) continue
            val candidateQueue = playableTracksForReciter(candidate)
            if (candidateQueue.isNotEmpty()) {
                ensureReciterSurahsDetected(candidate)
                return candidateQueue
            }
        }
        return emptyList()
    }

    // --- Offline In-App Downloads & Device Export ---

    fun downloadSurahInApp(track: PlayableSurahTrack) {
        viewModelScope.launch {
            val res = offlineDownloadsManager.downloadTrackInApp(track)
            res.onSuccess {
                _toastMessages.tryEmit("${track.surahInfo.englishName} saved for offline playback")
            }.onFailure { err ->
                _toastMessages.tryEmit("Offline download failed: ${err.localizedMessage ?: "Connection error"}")
            }
        }
    }

    fun downloadAllReciterSurahs(reciter: Reciter) {
        viewModelScope.launch {
            val tracks = playableTracksForReciter(reciter)
            if (tracks.isEmpty()) {
                _toastMessages.tryEmit("No downloadable Surahs available for ${reciter.name}")
                return@launch
            }
            val alreadySaved = offlineDownloads.value.map { it.trackId }.toSet()
            val pending = tracks.filterNot { it.trackId in alreadySaved }
            if (pending.isEmpty()) {
                _toastMessages.tryEmit("All ${tracks.size} Surahs for ${reciter.name} are already saved offline")
                return@launch
            }
            _toastMessages.tryEmit("Downloading ${pending.size} Surahs for ${reciter.name}...")
            var savedCount = 0
            pending.forEach { track ->
                val res = offlineDownloadsManager.downloadTrackInApp(track)
                if (res.isSuccess) savedCount += 1
            }
            if (savedCount > 0) {
                _toastMessages.tryEmit("Saved $savedCount Surahs for ${reciter.name} offline")
            }
        }
    }

    fun exportSurahMp3ToDevice(track: PlayableSurahTrack) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            val localUri = offlineDownloadsManager.getLocalUriIfAvailable(track.trackId)
            val exportTrack = if (localUri != null) track.copy(audioUrl = localUri) else track
            val result = playerController.downloadSurahMp3(exportTrack)
            result.onSuccess { msg -> _toastMessages.tryEmit(msg) }
                .onFailure { err -> _toastMessages.tryEmit("Save failed: ${err.localizedMessage ?: "Unavailable"}") }
        }
    }

    fun exportOfflineRecordToDevice(record: DownloadedSurahRecord) {
        val track = PlayableSurahTrack(
            trackId = record.trackId,
            reciterId = record.reciterId,
            reciterName = record.reciterName,
            reciterArabicName = record.reciterArabicName,
            surahInfo = SurahCatalog.getByNumber(record.surahNumber),
            audioUrl = android.net.Uri.fromFile(java.io.File(record.localFilePath)).toString(),
            customTitle = record.customTitle
        )
        exportSurahMp3ToDevice(track)
    }

    fun deleteOfflineSurah(trackId: String) {
        viewModelScope.launch {
            if (offlineDownloadsManager.deleteDownload(trackId)) {
                _toastMessages.tryEmit("Removed offline Surah")
            }
        }
    }

    fun clearAllOfflineSurahs() {
        viewModelScope.launch {
            offlineDownloadsManager.clearAllDownloads()
            _toastMessages.tryEmit("Cleared all offline Surah downloads")
        }
    }

    // --- Theme, Language & App Customization ---

    fun setThemeMode(mode: SakinahThemeMode) {
        viewModelScope.launch {
            repository.setUserThemeId(mode.id)
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            repository.setUserLanguageCode(language.code)
        }
    }

    fun setQuranReaderLanguage(language: QuranReaderLanguage) {
        viewModelScope.launch {
            repository.setQuranReaderLanguageCode(language.code, firebaseUser.uid)
        }
    }

    fun setQuranReaderMode(mode: QuranReaderMode) {
        viewModelScope.launch {
            repository.setQuranReaderModeCode(mode.code, firebaseUser.uid)
        }
    }

    fun saveAppCustomization(settings: AppCustomizationSettings) {
        viewModelScope.launch {
            repository.saveAppCustomization(settings)
                .onSuccess {
                    _toastMessages.tryEmit("Global app settings saved")
                }
                .onFailure { err ->
                    _toastMessages.tryEmit("Settings error: ${err.localizedMessage}")
                }
        }
    }

    // --- Ambient & Sleep Timer ---

    fun toggleAmbientChannel(channel: AmbientChannel) = ambientEngine.toggleChannel(channel)

    fun setAmbientVolume(channel: AmbientChannel, volume: Float) = ambientEngine.setVolume(channel, volume)

    fun toggleCustomAmbientSound(sound: CustomAmbientSound) = ambientEngine.toggleCustomSound(sound)

    fun setCustomAmbientVolume(volume: Float) = ambientEngine.setCustomVolume(volume)

    fun turnOffAllAmbient() = ambientEngine.stopAll()

    fun setSleepTimer(option: SleepTimerOption) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        playerController.setVolumeScale(1f)
        ambientEngine.setFadeMultiplier(1f)

        when (option) {
            SleepTimerOption.OFF -> {
                _sleepTimerState.value = SleepTimerUiState()
                _toastMessages.tryEmit("Sleep timer turned off")
            }
            SleepTimerOption.END_OF_SURAH -> {
                _sleepTimerState.value = SleepTimerUiState(
                    selectedOption = SleepTimerOption.END_OF_SURAH,
                    remainingMs = 0L
                )
                _toastMessages.tryEmit("Sleep timer set: End of Current Surah")
            }
            else -> {
                val totalMs = (option.minutes ?: 15) * 60_000L
                _sleepTimerState.value = SleepTimerUiState(
                    selectedOption = option,
                    remainingMs = totalMs
                )
                _toastMessages.tryEmit("Sleep timer started: ${option.label}")
                sleepTimerJob = viewModelScope.launch {
                    var remaining = totalMs
                    while (remaining > 0L) {
                        delay(1000L)
                        remaining = (remaining - 1000L).coerceAtLeast(0L)
                        _sleepTimerState.value = SleepTimerUiState(
                            selectedOption = option,
                            remainingMs = remaining
                        )
                        if (remaining in 1L..3000L) {
                            val scale = (remaining / 3000f).coerceIn(0.05f, 1f)
                            playerController.setVolumeScale(scale)
                            ambientEngine.setFadeMultiplier(scale)
                        }
                    }
                    playerController.pauseIfPlaying()
                    ambientEngine.setMainPlaybackActive(false)
                    playerController.setVolumeScale(1f)
                    ambientEngine.setFadeMultiplier(1f)
                    _sleepTimerState.value = SleepTimerUiState()
                    _toastMessages.tryEmit("Sleep timer finished — playback paused")
                }
            }
        }
    }

    fun selectBackgroundVideo(videoId: String) {
        val chosen = backgroundVideos.value.firstOrNull { it.id == videoId }
        if (chosen != null) {
            backgroundVideoPreloader.preloadVideo(chosen.videoUrl.trim(), forceReload = true)
            if (_isNowPlayingExpanded.value && chosen.videoUrl.isNotBlank()) {
                backgroundVideoPreloader.playSynchronously()
            }
        }
        viewModelScope.launch {
            repository.setSelectedBackgroundId(videoId)
        }
    }

    fun toggleFavoriteReciter(reciter: Reciter) {
        val isFav = favorites.value.any { it.favType == "reciter" && it.targetId == reciter.id }
        viewModelScope.launch {
            repository.toggleFavoriteReciter(reciter, isFav)
                .onSuccess {
                    _toastMessages.tryEmit(
                        if (isFav) "Removed ${reciter.name} from favourites" else "Added ${reciter.name} to favourites"
                    )
                }
                .onFailure { _toastMessages.tryEmit("Unable to update favorite.") }
        }
    }

    fun toggleFavoriteSurah(track: PlayableSurahTrack) {
        val isFav = favorites.value.any {
            it.favType == "surah" && it.reciterId == track.reciterId && it.surahNumber == track.surahInfo.number.toLong()
        }
        viewModelScope.launch {
            repository.toggleFavoriteSurah(track, isFav)
                .onSuccess {
                    val label = track.customTitle ?: track.surahInfo.englishName
                    _toastMessages.tryEmit(
                        if (isFav) "Removed $label from saved" else "Saved $label"
                    )
                }
                .onFailure { _toastMessages.tryEmit("Unable to update favorite.") }
        }
    }

    fun toggleFavoriteSeriesEpisode(series: StorySeries, episode: SeriesEpisode) {
        val isFav = favorites.value.any { it.favType == "story" && it.targetId == episode.id }
        viewModelScope.launch {
            repository.toggleFavoriteSeriesEpisode(series, episode, isFav)
                .onSuccess {
                    _toastMessages.tryEmit(
                        if (isFav) "Removed ${episode.title} from saved stories" else "Saved ${episode.title}"
                    )
                }
                .onFailure { _toastMessages.tryEmit("Unable to save story.") }
        }
    }

    fun toggleFavoriteAudioStory(episode: StoryEpisode) {
        val isFav = favorites.value.any { it.favType == "story" && it.targetId == episode.id }
        viewModelScope.launch {
            repository.toggleFavoriteAudioStory(episode, isFav)
                .onSuccess {
                    _toastMessages.tryEmit(
                        if (isFav) "Removed ${episode.title} from saved stories" else "Saved ${episode.title}"
                    )
                }
                .onFailure { _toastMessages.tryEmit("Unable to save story.") }
        }
    }

    fun removeFavorite(fav: UserFavorite) {
        viewModelScope.launch {
            repository.removeFavoriteById(fav.id)
                .onSuccess { _toastMessages.tryEmit("Removed ${fav.title} from saved") }
                .onFailure { _toastMessages.tryEmit("Unable to remove favorite.") }
        }
    }

    fun dismissBroadcast(broadcastId: String) {
        viewModelScope.launch {
            repository.markBroadcastSeen(broadcastId, firebaseUser.uid)
        }
    }

    // --- Admin Actions ---

    fun saveReciter(reciter: Reciter, onDone: (Boolean) -> Unit = {}) {
        val isUpdate = reciter.id.isNotBlank()
        viewModelScope.launch {
            val res = repository.upsertReciter(reciter)
            res.onSuccess {
                _toastMessages.tryEmit(if (isUpdate) "Reciter updated" else "Added ${reciter.name}")
                onDone(true)
            }.onFailure { err ->
                _toastMessages.tryEmit("Failed: ${err.localizedMessage}")
                onDone(false)
            }
        }
    }

    fun deleteReciter(reciter: Reciter) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.deleteReciter(reciter.id)
                .onSuccess {
                    val activeQuran = (playerState.value.currentSource as? com.example.data.PlaybackSource.QuranTrack)?.track
                    if (activeQuran?.reciterId == reciter.id) {
                        playerController.stopPlayback()
                        _isNowPlayingExpanded.value = false
                    }
                    if (_openedReciterId.value == reciter.id) {
                        _openedReciterId.value = null
                    }
                    _toastMessages.tryEmit("Deleted ${reciter.name}")
                }
                .onFailure { err ->
                    _toastMessages.tryEmit("Delete failed: ${err.localizedMessage ?: "Unavailable"}")
                }
        }
    }

    fun setUserAdminStatus(targetUser: UserProfile, makeAdmin: Boolean, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            repository.setUserAdminStatus(targetUser, makeAdmin)
                .onSuccess {
                    val nameLabel = targetUser.displayName.ifBlank { targetUser.email ?: "User" }
                    _toastMessages.tryEmit(
                        if (makeAdmin) "$nameLabel is now an Admin" else "Removed Admin access from $nameLabel"
                    )
                    onDone(true)
                }
                .onFailure { err ->
                    _toastMessages.tryEmit(err.localizedMessage ?: "Unable to update admin role.")
                    onDone(false)
                }
        }
    }

    fun moveReciterOrder(reciter: Reciter, direction: Int) {
        val sorted = reciters.value.sortedBy { it.orderIndex }
        val index = sorted.indexOfFirst { it.id == reciter.id }
        val targetIndex = index + direction
        if (index == -1 || targetIndex !in sorted.indices) return
        val other = sorted[targetIndex]
        viewModelScope.launch {
            repository.swapReciterOrder(reciter, other)
        }
    }

    fun publishManualSurah(
        reciter: Reciter,
        surahNumber: Int,
        title: String,
        audioUrl: String,
        durationLabel: String?,
        onDone: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.publishManualSurah(reciter, surahNumber, title, audioUrl, durationLabel)
            res.onSuccess {
                _toastMessages.tryEmit("Published Surah $surahNumber for ${reciter.name}")
                onDone(true)
            }.onFailure { err ->
                _toastMessages.tryEmit("Upload failed: ${err.localizedMessage}")
                onDone(false)
            }
        }
    }

    fun deleteManualSurah(manualSurah: ManualSurah) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            if (manualSurah.audioUrl.startsWith("file://")) {
                try {
                    android.net.Uri.parse(manualSurah.audioUrl).path?.let { java.io.File(it).delete() }
                } catch (_: Exception) {
                }
            }
            repository.deleteManualSurah(manualSurah.id)
                .onSuccess {
                    val activeQuran = (playerState.value.currentSource as? com.example.data.PlaybackSource.QuranTrack)?.track
                    if (activeQuran != null && activeQuran.isManualUpload && activeQuran.audioUrl == manualSurah.audioUrl) {
                        playerController.stopPlayback()
                        _isNowPlayingExpanded.value = false
                    }
                    _toastMessages.tryEmit("Deleted ${manualSurah.title}")
                }
                .onFailure { err ->
                    _toastMessages.tryEmit("Delete failed: ${err.localizedMessage ?: "Unavailable"}")
                }
        }
    }

    fun saveStoryEpisode(episode: StoryEpisode, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.saveStoryEpisode(episode)
            res.onSuccess {
                val label = if (episode.published) "Published" else "Saved draft"
                _toastMessages.tryEmit("$label: ${episode.title}")
                onDone(true)
            }.onFailure { err ->
                _toastMessages.tryEmit("Error saving episode: ${err.localizedMessage}")
                onDone(false)
            }
        }
    }

    fun deleteStoryEpisode(storyId: String) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.deleteStoryEpisode(storyId)
                .onSuccess {
                    val activeStory = (playerState.value.currentSource as? com.example.data.PlaybackSource.AudioStory)?.episode
                    if (activeStory?.id == storyId) {
                        playerController.stopPlayback()
                        _isNowPlayingExpanded.value = false
                    }
                    if (_activeVideoStory.value?.id == storyId) {
                        _activeVideoStory.value = null
                    }
                    _toastMessages.tryEmit("Deleted episode")
                }
                .onFailure { err ->
                    _toastMessages.tryEmit("Delete failed: ${err.localizedMessage ?: "Unavailable"}")
                }
        }
    }

    fun saveStorySeries(series: StorySeries, onDone: (StorySeries?) -> Unit = {}) {
        viewModelScope.launch {
            repository.saveStorySeries(series)
                .onSuccess { saved ->
                    val label = if (saved.published) "Published" else "Saved draft"
                    _toastMessages.tryEmit("$label ${saved.seriesType}: ${saved.title}")
                    onDone(saved)
                }
                .onFailure { err ->
                    _toastMessages.tryEmit("Error saving series: ${err.localizedMessage}")
                    onDone(null)
                }
        }
    }

    fun deleteStorySeries(series: StorySeries) {
        if (!_isAdmin.value) return
        val childIds = seriesEpisodes.value.filter { it.seriesId == series.id }.map { it.id }
        viewModelScope.launch {
            repository.deleteStorySeries(series.id, childIds)
                .onSuccess {
                    val activeEpTrack = playerState.value.currentSource as? com.example.data.PlaybackSource.SeriesEpisodeTrack
                    if (activeEpTrack?.series?.id == series.id) {
                        playerController.stopPlayback()
                        _isNowPlayingExpanded.value = false
                    }
                    if (_openedSeriesId.value == series.id) {
                        _openedSeriesId.value = null
                    }
                    _toastMessages.tryEmit("Deleted ${series.title}")
                }
                .onFailure { err ->
                    _toastMessages.tryEmit("Delete failed: ${err.localizedMessage ?: "Unavailable"}")
                }
        }
    }

    fun saveSeriesEpisode(episode: SeriesEpisode, onDone: (SeriesEpisode?) -> Unit = {}) {
        viewModelScope.launch {
            repository.saveSeriesEpisode(episode)
                .onSuccess { saved ->
                    _toastMessages.tryEmit("Saved ${saved.title}")
                    onDone(saved)
                }
                .onFailure { err ->
                    _toastMessages.tryEmit("Error saving episode: ${err.localizedMessage}")
                    onDone(null)
                }
        }
    }

    fun deleteSeriesEpisode(episode: SeriesEpisode) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            if (episode.audioUrl.startsWith("file://")) {
                try {
                    android.net.Uri.parse(episode.audioUrl).path?.let { java.io.File(it).delete() }
                } catch (_: Exception) {
                }
            }
            repository.deleteSeriesEpisode(episode.id)
                .onSuccess {
                    val activeEpTrack = playerState.value.currentSource as? com.example.data.PlaybackSource.SeriesEpisodeTrack
                    if (activeEpTrack?.episode?.id == episode.id) {
                        playerController.stopPlayback()
                        _isNowPlayingExpanded.value = false
                    }
                    _toastMessages.tryEmit("Deleted ${episode.title}")
                }
                .onFailure { err ->
                    _toastMessages.tryEmit("Delete failed: ${err.localizedMessage ?: "Unavailable"}")
                }
        }
    }

    fun moveSeriesEpisodeOrder(episode: SeriesEpisode, direction: Int) {
        val sorted = episodesForSeries(episode.seriesId, includeDrafts = true)
        val idx = sorted.indexOfFirst { it.id == episode.id }
        val target = idx + direction
        if (idx == -1 || target !in sorted.indices) return
        val other = sorted[target]
        viewModelScope.launch {
            repository.swapSeriesEpisodeOrder(episode, other)
        }
    }

    fun saveBackgroundVideo(title: String, videoUrl: String, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            repository.saveBackgroundVideo(title, videoUrl)
                .onSuccess {
                    _toastMessages.tryEmit("Added background video: $title")
                    onDone(true)
                }
                .onFailure { err ->
                    _toastMessages.tryEmit("Error: ${err.localizedMessage}")
                    onDone(false)
                }
        }
    }

    fun deleteBackgroundVideo(video: BackgroundVideo) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            if (video.videoUrl.startsWith("file://")) {
                try {
                    android.net.Uri.parse(video.videoUrl).path?.let { java.io.File(it).delete() }
                } catch (_: Exception) {
                }
            }
            val wasSelected = selectedBackgroundId.value == video.id
            val fallback = backgroundVideos.value.firstOrNull { it.id != video.id }
            repository.deleteBackgroundVideo(video.id)
                .onSuccess {
                    if (wasSelected) {
                        val fallbackId = fallback?.id ?: "bg_preset_sanctuary"
                        repository.setSelectedBackgroundId(fallbackId)
                        backgroundVideoPreloader.preloadVideo(fallback?.videoUrl?.trim().orEmpty(), forceReload = true)
                    }
                    _toastMessages.tryEmit("Deleted ${video.title}")
                }
                .onFailure { err ->
                    _toastMessages.tryEmit("Delete failed: ${err.localizedMessage ?: "Unavailable"}")
                }
        }
    }

    fun saveCustomAmbientSound(
        soundId: String,
        title: String,
        subtitle: String?,
        audioUrl: String,
        fileExtension: String?,
        iconName: String,
        onDone: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.saveCustomAmbientSound(
                soundId = soundId,
                title = title,
                subtitle = subtitle,
                audioUrl = audioUrl,
                fileExtension = fileExtension,
                iconName = iconName
            ).onSuccess {
                val msg = if (soundId.isBlank()) "Published ambient sound: $title" else "Updated ambient sound: $title"
                _toastMessages.tryEmit(msg)
                onDone(true)
            }.onFailure { err ->
                _toastMessages.tryEmit("Failed to save ambient sound: ${err.localizedMessage}")
                onDone(false)
            }
        }
    }

    fun deleteCustomAmbientSound(sound: CustomAmbientSound) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.deleteCustomAmbientSound(sound.id)
                .onSuccess {
                    if (activeCustomAmbientSound.value?.id == sound.id) {
                        ambientEngine.stopAll()
                    }
                    _toastMessages.tryEmit("Deleted ${sound.title}")
                }
                .onFailure { err ->
                    _toastMessages.tryEmit("Failed to delete: ${err.localizedMessage}")
                }
        }
    }

    fun publishBroadcast(title: String, message: String, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            repository.publishBroadcast(title, message)
                .onSuccess {
                    _toastMessages.tryEmit("Broadcast published to listeners")
                    onDone(true)
                }
                .onFailure { err ->
                    _toastMessages.tryEmit("Error: ${err.localizedMessage}")
                    onDone(false)
                }
        }
    }

    fun deleteBroadcast(broadcast: Broadcast) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.deleteBroadcast(broadcast.id)
                .onSuccess {
                    _toastMessages.tryEmit("Deleted ${broadcast.title}")
                }
                .onFailure { err ->
                    _toastMessages.tryEmit("Delete failed: ${err.localizedMessage ?: "Unavailable"}")
                }
        }
    }

    fun buildBackupJson(): String = repository.buildBackupJson(
        reciters = reciters.value,
        manualSurahs = manualSurahs.value,
        stories = stories.value,
        backgroundVideos = backgroundVideos.value,
        broadcasts = broadcasts.value,
        customAmbientSounds = customAmbientSounds.value,
        storySeries = storySeries.value,
        seriesEpisodes = seriesEpisodes.value
    )

    override fun onCleared() {
        super.onCleared()
        _isSessionActive.value = false
        listeningTrackerJob?.cancel()
        sleepTimerJob?.cancel()
        playerController.release()
        ambientEngine.release()
        backgroundVideoPreloader.release()
    }
}
