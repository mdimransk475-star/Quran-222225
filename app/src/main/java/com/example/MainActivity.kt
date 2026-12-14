package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.core.content.ContextCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Podcasts
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.example.data.AppLanguage
import com.example.data.PlaybackSource
import com.example.data.SakinahRepository
import com.example.data.SakinahThemeMode
import com.example.ui.SakinahTab
import com.example.ui.SakinahViewModel
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.NowPlayingScreen
import com.example.ui.components.ObsidianBackdrop
import com.example.ui.components.PersistentCinematicBackgroundHost
import com.example.ui.components.QuickReciterSwitcherDialog
import com.example.ui.components.SakinahFluidEasing
import com.example.ui.components.SakinahLogo
import com.example.ui.components.pressableScale
import com.example.ui.screens.AdminPortalScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ReciterAvatar
import com.example.ui.screens.ReciterProfileScreen
import com.example.ui.screens.RecitersScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StoriesScreen
import com.example.ui.screens.StorySeriesDetailScreen
import com.example.ui.screens.VideoStoryPlayerScreen
import com.example.ui.screens.signOutUser
import com.example.ui.theme.LocalSakinahPalette
import com.example.ui.theme.LocalSakinahStrings
import com.example.ui.theme.SakinahTheme
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private sealed interface MainViewportDest {
    data class ReciterDetail(val reciterId: String) : MainViewportDest
    data class SeriesDetail(val seriesId: String) : MainViewportDest
    data class TabView(val tab: SakinahTab) : MainViewportDest
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseApp.initializeApp(this)
            }
        } catch (_: Throwable) {
        }
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        setContent {
            SakinahAppContent()
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun SakinahAppContent() {
    var currentUser by remember {
        mutableStateOf(runCatching { Firebase.auth.currentUser }.getOrNull())
    }
    var sessionEpoch by remember { mutableIntStateOf(0) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val nextUser = auth.currentUser
            val prevUid = currentUser?.uid
            val nextUid = nextUser?.uid
            if (prevUid != nextUid) {
                sessionEpoch += 1
            }
            currentUser = nextUser
        }
        try {
            Firebase.auth.addAuthStateListener(listener)
        } catch (_: Throwable) {
        }
        onDispose {
            try {
                Firebase.auth.removeAuthStateListener(listener)
            } catch (_: Throwable) {
            }
        }
    }

    val user = currentUser
    if (user == null) {
        SakinahTheme(
            themeMode = SakinahThemeMode.MACOS_SMOKED_GLASS,
            language = AppLanguage.ENGLISH
        ) {
            AuthScreen(onAuthSuccess = {
                val signedInUser = runCatching { Firebase.auth.currentUser }.getOrNull()
                if (signedInUser?.uid != currentUser?.uid) {
                    sessionEpoch += 1
                }
                currentUser = signedInUser
            })
        }
    } else {
        key("${user.uid}_$sessionEpoch") {
            AuthenticatedSakinahShell(user = user, sessionEpoch = sessionEpoch)
        }
    }
}

@Composable
private fun AuthenticatedSakinahShell(user: FirebaseUser, sessionEpoch: Int) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val vm: SakinahViewModel = viewModel(
        key = "${user.uid}_$sessionEpoch",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val repo = SakinahRepository(app)
                SakinahViewModel(repo, app, user)
            }
        }
    )

    val isAdmin by vm.isAdmin.collectAsStateWithLifecycle()
    val reciters by vm.reciters.collectAsStateWithLifecycle()
    val manualSurahs by vm.manualSurahs.collectAsStateWithLifecycle()
    val stories by vm.stories.collectAsStateWithLifecycle()
    val storySeries by vm.storySeries.collectAsStateWithLifecycle()
    val seriesEpisodes by vm.seriesEpisodes.collectAsStateWithLifecycle()
    val backgroundVideos by vm.backgroundVideos.collectAsStateWithLifecycle()
    val customAmbientSounds by vm.customAmbientSounds.collectAsStateWithLifecycle()
    val broadcasts by vm.broadcasts.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val uploadLogs by vm.uploadLogs.collectAsStateWithLifecycle()
    val selectedBackgroundId by vm.selectedBackgroundId.collectAsStateWithLifecycle()
    val isBackgroundBuffering by remember(vm.backgroundVideoPreloader) {
        vm.backgroundVideoPreloader.doubleBufferState
            .map { it.isBuffering }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = false)
    val activeBroadcast by vm.activeBroadcast.collectAsStateWithLifecycle()
    val playerState by vm.playerState.collectAsStateWithLifecycle()
    val ambientChannels by vm.ambientChannels.collectAsStateWithLifecycle()
    val activeCustomAmbientSound by vm.activeCustomAmbientSound.collectAsStateWithLifecycle()
    val customAmbientVolume by vm.customAmbientVolume.collectAsStateWithLifecycle()
    val mainAudioVolume by vm.mainAudioVolume.collectAsStateWithLifecycle()
    val mainAudioMuted by vm.mainAudioMuted.collectAsStateWithLifecycle()
    val ambientMasterVolume by vm.ambientMasterVolume.collectAsStateWithLifecycle()
    val ambientMasterMuted by vm.ambientMasterMuted.collectAsStateWithLifecycle()
    val storyBackgroundMode by vm.storyBackgroundMode.collectAsStateWithLifecycle()
    val storyCustomBackgroundUrl by vm.storyCustomBackgroundUrl.collectAsStateWithLifecycle()
    val sleepTimerState by vm.sleepTimerState.collectAsStateWithLifecycle()
    val offlineDownloads by vm.offlineDownloads.collectAsStateWithLifecycle()
    val downloadProgress by vm.downloadProgress.collectAsStateWithLifecycle()
    val downloadedEpisodes by vm.downloadedEpisodes.collectAsStateWithLifecycle()
    val episodeDownloadProgress by vm.episodeDownloadProgress.collectAsStateWithLifecycle()
    val episodeProgressMs by vm.episodeProgressMs.collectAsStateWithLifecycle()
    val appCustomization by vm.appCustomization.collectAsStateWithLifecycle()
    val activeTheme by vm.activeTheme.collectAsStateWithLifecycle()
    val activeLanguage by vm.activeLanguage.collectAsStateWithLifecycle()
    val quranReaderLanguage by vm.quranReaderLanguage.collectAsStateWithLifecycle()
    val quranReaderMode by vm.quranReaderMode.collectAsStateWithLifecycle()
    val listeningInsights by vm.listeningInsights.collectAsStateWithLifecycle()

    val selectedTab by vm.selectedTab.collectAsStateWithLifecycle()
    val openedReciterId by vm.openedReciterId.collectAsStateWithLifecycle()
    val openedSeriesId by vm.openedSeriesId.collectAsStateWithLifecycle()
    val isNowPlayingExpanded by vm.isNowPlayingExpanded.collectAsStateWithLifecycle()
    val isReciterSwitcherOpen by vm.isReciterSwitcherOpen.collectAsStateWithLifecycle()
    val activeVideoStory by vm.activeVideoStory.collectAsStateWithLifecycle()
    val isShuffleEnabled by vm.isShuffleEnabled.collectAsStateWithLifecycle()
    val scanningReciterIds by vm.scanningReciterIds.collectAsStateWithLifecycle()
    val registeredUsers by vm.registeredUsers.collectAsStateWithLifecycle()
    val adminRecords by vm.adminRecords.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var askedNotificationPermission by remember { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Granted or denied gracefully; MediaSession remains active regardless */ }

    LaunchedEffect(playerState.currentSource != null) {
        if (playerState.currentSource != null && !askedNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            askedNotificationPermission = true
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(Unit) {
        vm.toastMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Clean 4-tab bottom floating pill bar: Home, Reciters, Stories, Offline (Saved lives inside Offline)
    val bottomNavTabs = remember(appCustomization.showStoriesSection) {
        if (appCustomization.showStoriesSection) {
            listOf(SakinahTab.HOME, SakinahTab.RECITERS, SakinahTab.STORIES, SakinahTab.DOWNLOADS)
        } else {
            listOf(SakinahTab.HOME, SakinahTab.RECITERS, SakinahTab.DOWNLOADS)
        }
    }

    // Guard Admin tab exclusively for admins; allow Settings & Admin without bouncing back to Home
    LaunchedEffect(isAdmin, appCustomization.showStoriesSection, selectedTab) {
        if (selectedTab == SakinahTab.ADMIN && !isAdmin) {
            vm.selectTab(SakinahTab.HOME)
        } else if (selectedTab == SakinahTab.STORIES && !appCustomization.showStoriesSection) {
            vm.selectTab(SakinahTab.HOME)
        }
    }

    val showNowPlaying = isNowPlayingExpanded && playerState.currentSource != null
    val activeBg = remember(backgroundVideos, selectedBackgroundId) {
        backgroundVideos.firstOrNull { it.id == selectedBackgroundId }
            ?: backgroundVideos.firstOrNull()
    }

    val bottomPaddingForLists = if (playerState.currentSource != null) 118.dp else 28.dp

    // Intercept system Back on any non-Home tab so Back returns smoothly to Home instead of exiting the app
    BackHandler(enabled = selectedTab != SakinahTab.HOME) {
        vm.selectTab(SakinahTab.HOME)
    }

    SakinahTheme(themeMode = activeTheme, language = activeLanguage) {
        val palette = LocalSakinahPalette.current
        val strings = LocalSakinahStrings.current

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 720.dp
            val isLandscapeOrientation = maxWidth > maxHeight && maxWidth >= 520.dp
            var wasLandscape by remember { mutableStateOf(isLandscapeOrientation) }
            var isLandscapeTafsirOpen by remember { mutableStateOf(true) }
            var isPortraitLyricsOpen by remember { mutableStateOf(false) }
            val hostView = LocalView.current

            // True immersive cinema fullscreen in Landscape: hide Android status bar (clock, Wi-Fi, battery)
            // and navigation bars, restoring them cleanly when rotating back to Portrait.
            DisposableEffect(isLandscapeOrientation, hostView) {
                val window = hostView.context.findActivity()?.window
                if (window != null) {
                    val controller = WindowCompat.getInsetsController(window, hostView)
                    controller.systemBarsBehavior =
                        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    if (isLandscapeOrientation) {
                        controller.hide(WindowInsetsCompat.Type.systemBars())
                    } else {
                        controller.show(WindowInsetsCompat.Type.systemBars())
                    }
                }
                onDispose {
                    val w = hostView.context.findActivity()?.window
                    if (w != null && isLandscapeOrientation) {
                        WindowCompat.getInsetsController(w, hostView)
                            .show(WindowInsetsCompat.Type.systemBars())
                    }
                }
            }

            LaunchedEffect(isLandscapeOrientation) {
                if (isLandscapeOrientation && !wasLandscape) {
                    isPortraitLyricsOpen = false
                    isLandscapeTafsirOpen = true
                    if (playerState.currentSource != null && !isNowPlayingExpanded) {
                        vm.expandNowPlaying()
                    }
                }
                wasLandscape = isLandscapeOrientation
            }

            // Persistent mounted background host: preloads video and applies smooth full-screen
            // smoked-glass blur when Portrait Lyrics (bg-black/40, blur-xl) or Landscape Tafsir (bg-black/35, blur-md) is active.
            val isPortraitBlurred = showNowPlaying && !isLandscapeOrientation && isPortraitLyricsOpen
            val isLandscapeBlurred = showNowPlaying && isLandscapeOrientation && isLandscapeTafsirOpen
            val bgLayerAlpha by androidx.compose.animation.core.animateFloatAsState(
                targetValue = if (showNowPlaying) 1f else 0f,
                animationSpec = tween(durationMillis = 260, easing = SakinahFluidEasing),
                label = "now_playing_bg_z"
            )
            PersistentCinematicBackgroundHost(
                videoId = activeBg?.id.orEmpty(),
                videoUrl = activeBg?.videoUrl?.trim().orEmpty(),
                presetKey = activeBg?.presetKey ?: "SANCTUARY_NIGHT",
                preloader = vm.backgroundVideoPreloader,
                isVisible = showNowPlaying,
                isBlurred = isPortraitBlurred || isLandscapeBlurred,
                blurDp = if (isPortraitBlurred) 16.dp else 10.dp,
                smokedOverlayAlphaTarget = if (isPortraitBlurred) 0.40f else 0.35f,
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(if (showNowPlaying || bgLayerAlpha > 0.01f) 1f else -1f)
            )

            ObsidianBackdrop(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(0f)
            ) {
                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = {
                        SnackbarHost(snackbarHostState) { data ->
                            Snackbar(
                                snackbarData = data,
                                containerColor = palette.glassSurfaceElevated,
                                contentColor = palette.textPrimary,
                                actionColor = palette.accent
                            )
                        }
                    },
                    bottomBar = {
                        if (!useNavigationRail) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                            ) {
                                AnimatedVisibility(
                                    visible = playerState.currentSource != null && !showNowPlaying,
                                    enter = fadeIn(tween(220, easing = SakinahFluidEasing)) +
                                        scaleIn(initialScale = 0.95f, animationSpec = tween(240, easing = SakinahFluidEasing)) +
                                        expandVertically(animationSpec = tween(240, easing = SakinahFluidEasing), expandFrom = Alignment.Bottom),
                                    exit = fadeOut(tween(180)) +
                                        scaleOut(targetScale = 0.96f, animationSpec = tween(180)) +
                                        shrinkVertically(animationSpec = tween(200, easing = SakinahFluidEasing), shrinkTowards = Alignment.Bottom)
                                ) {
                                    MiniPlayerBar(
                                        playerState = playerState,
                                        playbackPositionMsFlow = vm.playbackPositionMs,
                                        reciters = reciters,
                                        ambientChannels = ambientChannels,
                                        hasCustomAmbientActive = activeCustomAmbientSound != null,
                                        sleepTimerState = sleepTimerState,
                                        onExpand = vm::expandNowPlaying,
                                        onTogglePlayPause = vm::togglePlayPauseSynced,
                                        onSkipNext = vm.playerController::skipNext
                                    )
                                }
                                SakinahBottomNavBar(
                                    tabs = bottomNavTabs,
                                    selectedTab = selectedTab,
                                    onSelectTab = vm::selectTab
                                )
                            }
                        } else {
                            AnimatedVisibility(
                                visible = playerState.currentSource != null && !showNowPlaying,
                                enter = fadeIn(tween(220, easing = SakinahFluidEasing)) +
                                    scaleIn(initialScale = 0.95f, animationSpec = tween(240, easing = SakinahFluidEasing)) +
                                    expandVertically(animationSpec = tween(240, easing = SakinahFluidEasing), expandFrom = Alignment.Bottom),
                                exit = fadeOut(tween(180)) +
                                    scaleOut(targetScale = 0.96f, animationSpec = tween(180)) +
                                    shrinkVertically(animationSpec = tween(200, easing = SakinahFluidEasing), shrinkTowards = Alignment.Bottom)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .navigationBarsPadding()
                                        .padding(start = 88.dp, end = 16.dp, bottom = 8.dp)
                                ) {
                                    MiniPlayerBar(
                                        playerState = playerState,
                                        playbackPositionMsFlow = vm.playbackPositionMs,
                                        reciters = reciters,
                                        ambientChannels = ambientChannels,
                                        hasCustomAmbientActive = activeCustomAmbientSound != null,
                                        sleepTimerState = sleepTimerState,
                                        onExpand = vm::expandNowPlaying,
                                        onTogglePlayPause = vm::togglePlayPauseSynced,
                                        onSkipNext = vm.playerController::skipNext
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useNavigationRail) {
                            SakinahNavRail(
                                tabs = bottomNavTabs,
                                selectedTab = selectedTab,
                                onSelectTab = vm::selectTab
                            )
                        }

                        val openedReciter = openedReciterId?.let { id ->
                            reciters.firstOrNull { it.id == id }
                        }
                        val openedSeries = openedSeriesId?.let { id ->
                            storySeries.firstOrNull { it.id == id }
                        }

                        val viewportDest: MainViewportDest = when {
                            openedReciter != null -> MainViewportDest.ReciterDetail(openedReciter.id)
                            openedSeries != null -> MainViewportDest.SeriesDetail(openedSeries.id)
                            else -> MainViewportDest.TabView(selectedTab)
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(if (openedReciter == null) Modifier.statusBarsPadding() else Modifier)
                        ) {
                            AnimatedVisibility(
                                visible = openedSeries == null && openedReciter == null,
                                enter = fadeIn(tween(200, easing = SakinahFluidEasing)) +
                                    expandVertically(tween(220, easing = SakinahFluidEasing)),
                                exit = fadeOut(tween(150)) +
                                    shrinkVertically(tween(200, easing = SakinahFluidEasing))
                            ) {
                                SakinahTopHeader(
                                    user = user,
                                    isAdmin = isAdmin,
                                    appTitle = appCustomization.customAppTitle,
                                    appSubtitle = appCustomization.customAppSubtitle,
                                    onOpenSettings = { vm.selectTab(SakinahTab.SETTINGS) },
                                    onOpenAdmin = { if (isAdmin) vm.selectTab(SakinahTab.ADMIN) },
                                    onSignOut = {
                                        vm.resetSessionStateOnSignOut()
                                        signOutUser(credentialManager, scope)
                                    }
                                )
                            }

                            AnimatedContent(
                                targetState = viewportDest,
                                transitionSpec = {
                                    val enteringDetail =
                                        initialState is MainViewportDest.TabView &&
                                            (targetState is MainViewportDest.ReciterDetail || targetState is MainViewportDest.SeriesDetail)
                                    val leavingDetail =
                                        (initialState is MainViewportDest.ReciterDetail || initialState is MainViewportDest.SeriesDetail) &&
                                            targetState is MainViewportDest.TabView

                                    when {
                                        enteringDetail -> {
                                            (fadeIn(tween(220, easing = SakinahFluidEasing)) +
                                                slideInHorizontally(tween(240, easing = SakinahFluidEasing)) { (it * 0.06f).toInt().coerceAtMost(42) })
                                                .togetherWith(
                                                    fadeOut(tween(160)) +
                                                        slideOutHorizontally(tween(200, easing = SakinahFluidEasing)) { -(it * 0.03f).toInt().coerceAtMost(20) }
                                                )
                                        }
                                        leavingDetail -> {
                                            (fadeIn(tween(220, easing = SakinahFluidEasing)) +
                                                slideInHorizontally(tween(220, easing = SakinahFluidEasing)) { -(it * 0.04f).toInt().coerceAtMost(28) })
                                                .togetherWith(
                                                    fadeOut(tween(180)) +
                                                        slideOutHorizontally(tween(200, easing = SakinahFluidEasing)) { (it * 0.06f).toInt().coerceAtMost(42) }
                                                )
                                        }
                                        else -> {
                                            (fadeIn(tween(220, easing = SakinahFluidEasing)) +
                                                slideInVertically(tween(220, easing = SakinahFluidEasing)) { (it * 0.02f).toInt().coerceAtMost(24) })
                                                .togetherWith(fadeOut(tween(150)))
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                label = "sakinah_viewport_transition"
                            ) { dest ->
                                when (dest) {
                                    is MainViewportDest.ReciterDetail -> {
                                        val reciterForDest = reciters.firstOrNull { it.id == dest.reciterId }
                                        if (reciterForDest != null) {
                                            ReciterProfileScreen(
                                                reciter = reciterForDest,
                                                manualSurahs = manualSurahs,
                                                favorites = favorites,
                                                playerState = playerState,
                                                offlineDownloads = offlineDownloads,
                                                downloadProgress = downloadProgress,
                                                isShuffleEnabled = isShuffleEnabled,
                                                isScanningSurahs = reciterForDest.id in scanningReciterIds,
                                                isAdmin = isAdmin,
                                                onBack = vm::closeReciterProfile,
                                                onPlayPrimary = { vm.playOrToggleReciterPrimary(reciterForDest) },
                                                onToggleShuffle = { vm.toggleShuffleForReciter(reciterForDest) },
                                                onPlayTrackIndex = { idx -> vm.playReciterSurah(reciterForDest, idx) },
                                                onDownloadInApp = vm::downloadSurahInApp,
                                                onDownloadAllSurahs = { vm.downloadAllReciterSurahs(reciterForDest) },
                                                onExportMp3ToDevice = vm::exportSurahMp3ToDevice,
                                                onDeleteOfflineTrack = vm::deleteOfflineSurah,
                                                onToggleFavoriteReciter = { vm.toggleFavoriteReciter(reciterForDest) },
                                                onToggleFavoriteSurah = vm::toggleFavoriteSurah,
                                                bottomContentPadding = bottomPaddingForLists
                                            )
                                        }
                                    }

                                    is MainViewportDest.SeriesDetail -> {
                                        val seriesForDest = storySeries.firstOrNull { it.id == dest.seriesId }
                                        if (seriesForDest != null) {
                                            val detailEpisodes = remember(seriesEpisodes, seriesForDest.id, isAdmin) {
                                                vm.episodesForSeries(seriesForDest.id, includeDrafts = isAdmin)
                                            }
                                            StorySeriesDetailScreen(
                                                series = seriesForDest,
                                                episodes = detailEpisodes,
                                                playerState = playerState,
                                                downloadedEpisodes = downloadedEpisodes,
                                                episodeDownloadProgress = episodeDownloadProgress,
                                                episodeProgressMs = episodeProgressMs,
                                                onBack = vm::closeStorySeries,
                                                onPlayPrimary = { vm.playSeriesPrimaryAction(seriesForDest) },
                                                onPlayEpisode = { ep ->
                                                    vm.playSeriesEpisode(seriesForDest, ep)
                                                    vm.expandNowPlaying()
                                                },
                                                onOpenNowPlaying = vm::expandNowPlaying,
                                                onDownloadSeries = { vm.downloadEntireSeriesOffline(seriesForDest) },
                                                onDownloadEpisode = { ep -> vm.downloadEpisodeOffline(seriesForDest, ep) },
                                                onDeleteOfflineEpisode = vm::deleteOfflineEpisode,
                                                bottomContentPadding = bottomPaddingForLists
                                            )
                                        }
                                    }

                                    is MainViewportDest.TabView -> {
                                        when (dest.tab) {
                                        SakinahTab.HOME -> HomeScreen(
                                            userDisplayName = user.displayName ?: "Friend",
                                            reciters = reciters,
                                            manualSurahs = manualSurahs,
                                            favorites = favorites,
                                            storySeries = storySeries,
                                            seriesEpisodes = seriesEpisodes,
                                            listeningInsights = listeningInsights,
                                            activeBroadcast = activeBroadcast,
                                            showStoriesSection = appCustomization.showStoriesSection,
                                            onDismissBroadcast = vm::dismissBroadcast,
                                            onOpenReciter = { vm.openReciterProfile(it.id) },
                                            onPlayReciterNow = {
                                                vm.playReciterSurah(it, 0)
                                                vm.expandNowPlaying()
                                            },
                                            onContinueListening = vm::continueListening,
                                            onSetDailyGoalMinutes = vm::setDailyGoalMinutes,
                                            onSeeAllFavourites = { vm.selectTab(SakinahTab.FAVORITES) },
                                            onSeeAllReciters = { vm.selectTab(SakinahTab.RECITERS) },
                                            onOpenSeries = vm::openStorySeries,
                                            onSeeAllStories = { vm.selectTab(SakinahTab.STORIES) },
                                            bottomContentPadding = bottomPaddingForLists
                                        )

                                        SakinahTab.RECITERS -> RecitersScreen(
                                            reciters = reciters,
                                            manualSurahs = manualSurahs,
                                            favorites = favorites,
                                            onOpenReciter = { vm.openReciterProfile(it.id) },
                                            onPlayReciter = { vm.playReciterSurah(it, 0) },
                                            onToggleFavoriteReciter = vm::toggleFavoriteReciter,
                                            bottomContentPadding = bottomPaddingForLists
                                        )

                                        SakinahTab.DOWNLOADS -> DownloadsScreen(
                                            downloads = offlineDownloads,
                                            downloadedEpisodes = downloadedEpisodes,
                                            favorites = favorites,
                                            reciters = reciters,
                                            manualSurahs = manualSurahs,
                                            downloadProgress = downloadProgress,
                                            playerState = playerState,
                                            isAdmin = isAdmin,
                                            onPlayOfflineRecord = vm::playOfflineRecord,
                                            onExportRecordToDevice = vm::exportOfflineRecordToDevice,
                                            onDeleteRecord = { record -> vm.deleteOfflineSurah(record.trackId) },
                                            onClearAll = vm::clearAllOfflineSurahs,
                                            onPlayOfflineEpisode = vm::playOfflineEpisodeRecord,
                                            onDeleteOfflineEpisode = vm::deleteOfflineEpisode,
                                            onOpenReciter = { vm.openReciterProfile(it.id) },
                                            onPlayFavoriteSurah = { rec, idx -> vm.playReciterSurah(rec, idx) },
                                            onDownloadInApp = vm::downloadSurahInApp,
                                            onRemoveFavoriteReciter = vm::toggleFavoriteReciter,
                                            bottomContentPadding = bottomPaddingForLists,
                                            storySeries = storySeries,
                                            seriesEpisodes = seriesEpisodes,
                                            stories = stories,
                                            onPlayFavoriteSeriesEpisode = { series, ep ->
                                                vm.playSeriesEpisode(series, ep)
                                                vm.expandNowPlaying()
                                            },
                                            onPlayFavoriteAudioStory = { ep ->
                                                vm.playAudioStory(ep)
                                                vm.expandNowPlaying()
                                            },
                                            onRemoveFavorite = vm::removeFavorite,
                                            onBackToHome = { vm.selectTab(SakinahTab.HOME) }
                                        )

                                        SakinahTab.STORIES -> StoriesScreen(
                                            storySeries = storySeries,
                                            seriesEpisodes = seriesEpisodes,
                                            onOpenSeries = vm::openStorySeries,
                                            onPlaySeries = { series -> vm.playSeriesPrimaryAction(series) },
                                            bottomContentPadding = bottomPaddingForLists
                                        )

                                        SakinahTab.FAVORITES -> FavoritesScreen(
                                            favorites = favorites,
                                            reciters = reciters,
                                            manualSurahs = manualSurahs,
                                            offlineDownloads = offlineDownloads,
                                            downloadProgress = downloadProgress,
                                            onOpenReciter = { vm.openReciterProfile(it.id) },
                                            onPlayFavoriteSurah = { rec, idx -> vm.playReciterSurah(rec, idx) },
                                            onDownloadInApp = vm::downloadSurahInApp,
                                            onRemoveFavoriteReciter = vm::toggleFavoriteReciter,
                                            bottomContentPadding = bottomPaddingForLists,
                                            storySeries = storySeries,
                                            seriesEpisodes = seriesEpisodes,
                                            stories = stories,
                                            onPlayFavoriteSeriesEpisode = { series, ep ->
                                                vm.playSeriesEpisode(series, ep)
                                                vm.expandNowPlaying()
                                            },
                                            onPlayFavoriteAudioStory = { ep ->
                                                vm.playAudioStory(ep)
                                                vm.expandNowPlaying()
                                            },
                                            onRemoveFavorite = vm::removeFavorite,
                                            onBack = { vm.selectTab(SakinahTab.HOME) }
                                        )

                                        SakinahTab.SETTINGS -> SettingsScreen(
                                            isAdmin = isAdmin,
                                            activeTheme = activeTheme,
                                            activeLanguage = activeLanguage,
                                            offlineDownloads = offlineDownloads,
                                            appCustomization = appCustomization,
                                            onSelectTheme = vm::setThemeMode,
                                            onSelectLanguage = vm::setLanguage,
                                            onOpenOfflineLibrary = { vm.selectTab(SakinahTab.DOWNLOADS) },
                                            onClearAllDownloads = vm::clearAllOfflineSurahs,
                                            onSaveAppCustomization = vm::saveAppCustomization,
                                            onOpenAdminPortal = { if (isAdmin) vm.selectTab(SakinahTab.ADMIN) },
                                            onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                                            onBack = vm::returnToMainTab,
                                            bottomContentPadding = bottomPaddingForLists
                                        )

                                        SakinahTab.ADMIN -> if (isAdmin) {
                                            AdminPortalScreen(
                                                reciters = reciters,
                                                manualSurahs = manualSurahs,
                                                stories = stories,
                                                storySeries = storySeries,
                                                seriesEpisodes = seriesEpisodes,
                                                backgroundVideos = backgroundVideos,
                                                customAmbientSounds = customAmbientSounds,
                                                broadcasts = broadcasts,
                                                uploadLogs = uploadLogs,
                                                registeredUsers = registeredUsers,
                                                adminRecords = adminRecords,
                                                currentUserUid = vm.currentUserUid,
                                                onSetUserAdminStatus = vm::setUserAdminStatus,
                                                onSaveReciter = vm::saveReciter,
                                                onDeleteReciter = vm::deleteReciter,
                                                onMoveReciterOrder = vm::moveReciterOrder,
                                                onAutoDetectSurahs = vm::autoDetectSurahsForServerUrl,
                                                onPublishManualSurah = vm::publishManualSurah,
                                                onDeleteManualSurah = vm::deleteManualSurah,
                                                onSaveStoryEpisode = vm::saveStoryEpisode,
                                                onDeleteStoryEpisode = vm::deleteStoryEpisode,
                                                onSaveStorySeries = vm::saveStorySeries,
                                                onDeleteStorySeries = vm::deleteStorySeries,
                                                onSaveSeriesEpisode = vm::saveSeriesEpisode,
                                                onDeleteSeriesEpisode = vm::deleteSeriesEpisode,
                                                onMoveSeriesEpisodeOrder = vm::moveSeriesEpisodeOrder,
                                                onSaveBackgroundVideo = vm::saveBackgroundVideo,
                                                onDeleteBackgroundVideo = vm::deleteBackgroundVideo,
                                                onSaveCustomAmbientSound = vm::saveCustomAmbientSound,
                                                onDeleteCustomAmbientSound = vm::deleteCustomAmbientSound,
                                                onPublishBroadcast = vm::publishBroadcast,
                                                onDeleteBroadcast = vm::deleteBroadcast,
                                                onBuildBackupJson = vm::buildBackupJson,
                                                onShowMessage = { msg ->
                                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                                },
                                                onBack = vm::returnToMainTab,
                                                bottomContentPadding = bottomPaddingForLists
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

            // Full-Screen Cinematic Now Playing Controls with smooth 320ms GPU slide-up / slide-down animation
            AnimatedVisibility(
                visible = showNowPlaying,
                enter = slideInVertically(
                    animationSpec = tween(durationMillis = 320, easing = SakinahFluidEasing),
                    initialOffsetY = { it }
                ) + fadeIn(animationSpec = tween(durationMillis = 220)),
                exit = slideOutVertically(
                    animationSpec = tween(durationMillis = 280, easing = SakinahFluidEasing),
                    targetOffsetY = { it }
                ) + fadeOut(animationSpec = tween(durationMillis = 200)),
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(2f)
            ) {
                NowPlayingScreen(
                    playerState = playerState,
                    playbackPositionMsFlow = vm.playbackPositionMs,
                    isAdmin = isAdmin,
                    activeLanguage = activeLanguage,
                    quranReaderLanguage = quranReaderLanguage,
                    quranReaderMode = quranReaderMode,
                    isLandscapeTafsirOpen = isLandscapeTafsirOpen,
                    onToggleLandscapeTafsir = { isLandscapeTafsirOpen = !isLandscapeTafsirOpen },
                    isPortraitLyricsOpen = isPortraitLyricsOpen,
                    onTogglePortraitLyrics = { isPortraitLyricsOpen = !isPortraitLyricsOpen },
                    onClosePortraitLyrics = { isPortraitLyricsOpen = false },
                    onSetQuranReaderLanguage = vm::setQuranReaderLanguage,
                    onSetQuranReaderMode = vm::setQuranReaderMode,
                    quranTafsirRepository = vm.quranTafsirRepository,
                    reciters = reciters,
                    ambientChannels = ambientChannels,
                    customAmbientSounds = customAmbientSounds,
                    activeCustomAmbient = activeCustomAmbientSound,
                    customAmbientVolume = customAmbientVolume,
                    mainAudioVolume = mainAudioVolume,
                    mainAudioMuted = mainAudioMuted,
                    ambientMasterVolume = ambientMasterVolume,
                    ambientMasterMuted = ambientMasterMuted,
                    storyBackgroundMode = storyBackgroundMode,
                    storyCustomBackgroundUrl = storyCustomBackgroundUrl,
                    backgroundVideos = backgroundVideos,
                    selectedBackgroundId = selectedBackgroundId,
                    isBackgroundBuffering = isBackgroundBuffering,
                    favorites = favorites,
                    sleepTimerState = sleepTimerState,
                    offlineDownloads = offlineDownloads,
                    downloadProgress = downloadProgress,
                    onCollapse = vm::collapseNowPlaying,
                    onTogglePlayPause = vm::togglePlayPauseSynced,
                    onSeekTo = vm.playerController::seekTo,
                    onSkipNext = vm.playerController::skipNext,
                    onSkipPrevious = vm.playerController::skipPrevious,
                    onCycleSpeed = vm.playerController::cyclePlaybackSpeed,
                    onSetSpeed = vm.playerController::setPlaybackSpeed,
                    onDownloadCurrentInApp = {
                        (playerState.currentSource as? PlaybackSource.QuranTrack)?.track?.let(vm::downloadSurahInApp)
                    },
                    onExportCurrentToDevice = {
                        (playerState.currentSource as? PlaybackSource.QuranTrack)?.track?.let(vm::exportSurahMp3ToDevice)
                    },
                    onToggleFavoriteCurrent = {
                        when (val src = playerState.currentSource) {
                            is PlaybackSource.QuranTrack -> vm.toggleFavoriteSurah(src.track)
                            is PlaybackSource.SeriesEpisodeTrack -> vm.toggleFavoriteSeriesEpisode(src.series, src.episode)
                            is PlaybackSource.AudioStory -> vm.toggleFavoriteAudioStory(src.episode)
                            null -> Unit
                        }
                    },
                    onSetMainAudioVolume = vm::setMainAudioVolume,
                    onToggleMainAudioMute = vm::toggleMainAudioMute,
                    onSetAmbientMasterVolume = vm::setAmbientMasterVolume,
                    onToggleAmbientMasterMute = vm::toggleAmbientMasterMute,
                    onToggleAmbient = vm::toggleAmbientChannel,
                    onSetAmbientVolume = vm::setAmbientVolume,
                    onToggleCustomAmbient = vm::toggleCustomAmbientSound,
                    onSetCustomAmbientVolume = vm::setCustomAmbientVolume,
                    onTurnOffAllAmbient = vm::turnOffAllAmbient,
                    onSelectBackground = vm::selectBackgroundVideo,
                    onSetStoryBackgroundMode = vm::setStoryBackgroundMode,
                    onSetStoryCustomBackgroundUrl = vm::setStoryCustomBackgroundUrl,
                    onSelectSleepTimer = vm::setSleepTimer,
                    onPlayQueueIndex = vm::playTrackInCurrentQueue,
                    onPlayEpisodeQueueIndex = vm::playEpisodeInCurrentQueue,
                    onOpenReciterSwitcher = vm::openReciterSwitcher,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Sleek Glassmorphism Quick Reciter Switcher Modal ("Select Reciter")
            val activeQuranTrack = (playerState.currentSource as? PlaybackSource.QuranTrack)?.track
            if (isReciterSwitcherOpen && activeQuranTrack != null) {
                QuickReciterSwitcherDialog(
                    reciters = reciters,
                    manualSurahs = manualSurahs,
                    isAdmin = isAdmin,
                    activeReciterId = activeQuranTrack.reciterId,
                    currentSurah = activeQuranTrack.surahInfo,
                    onSelectReciter = vm::switchReciterForCurrentSurah,
                    onDismiss = vm::closeReciterSwitcher,
                    favorites = favorites,
                    onToggleFavoriteReciter = vm::toggleFavoriteReciter
                )
            }

            // Responsive Video Episode Player
            activeVideoStory?.let { episode ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(3f)
                ) {
                    VideoStoryPlayerScreen(
                        episode = episode,
                        onClose = vm::closeVideoStory
                    )
                }
            }
        }
    }
}

@Composable
private fun SakinahTopHeader(
    user: FirebaseUser,
    isAdmin: Boolean,
    appTitle: String,
    appSubtitle: String,
    onOpenSettings: () -> Unit,
    onOpenAdmin: () -> Unit,
    onSignOut: () -> Unit
) {
    val palette = LocalSakinahPalette.current
    val strings = LocalSakinahStrings.current
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            SakinahLogo(size = 34.dp)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = appTitle.ifBlank { "Sakinah" },
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isAdmin) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (palette.isSmokedGlass) Color(0x24FFFFFF) else palette.accentSecondary.copy(alpha = 0.22f),
                            border = BorderStroke(
                                1.dp,
                                if (palette.isSmokedGlass) palette.glassBorder else palette.accentSecondary.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onOpenAdmin)
                                .testTag("header_admin_badge")
                        ) {
                            Text(
                                text = "ADMIN",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (palette.isSmokedGlass) palette.textPrimary else palette.accentSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                Text(
                    text = appSubtitle.ifBlank { "Quran, Ambient Focus & Reflections" },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("header_settings_button")
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.glassSurface,
                    border = BorderStroke(1.dp, palette.glassBorder),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = strings.settingsTitle,
                            tint = palette.textPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("account_menu_button")
                ) {
                    ReciterAvatar(
                        photoUrl = user.photoUrl?.toString(),
                        name = user.displayName ?: user.email ?: "User",
                        size = 36.dp
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = palette.glassSurfaceElevated
                ) {
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(user.displayName ?: "Listener", color = palette.textPrimary)
                                Text(user.email.orEmpty(), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                            }
                        },
                        onClick = { menuExpanded = false }
                    )
                    if (isAdmin) {
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = palette.accentSecondary)
                            },
                            text = { Text("Admin Portal", color = palette.accentSecondary) },
                            onClick = {
                                menuExpanded = false
                                onOpenAdmin()
                            },
                            modifier = Modifier.testTag("account_menu_admin_item")
                        )
                    }
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(Icons.Rounded.Settings, contentDescription = null, tint = palette.accent)
                        },
                        text = { Text(strings.settingsTitle, color = palette.textPrimary) },
                        onClick = {
                            menuExpanded = false
                            onOpenSettings()
                        }
                    )
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = palette.accentSecondary)
                        },
                        text = { Text(strings.signOut, color = palette.textPrimary) },
                        onClick = {
                            menuExpanded = false
                            onSignOut()
                        },
                        modifier = Modifier.testTag("sign_out_menu_item")
                    )
                }
            }
        }
    }
}

@Composable
private fun SakinahBottomNavBar(
    tabs: List<SakinahTab>,
    selectedTab: SakinahTab,
    onSelectTab: (SakinahTab) -> Unit
) {
    val palette = LocalSakinahPalette.current
    val strings = LocalSakinahStrings.current

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = palette.navBarSurface,
            border = BorderStroke(1.dp, palette.glassBorder),
            tonalElevation = if (palette.isSmokedGlass) 0.dp else 8.dp,
            shadowElevation = 12.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val selected = tab == selectedTab
                    val (filledIcon, outlinedIcon) = tabIcons(tab)
                    val tabLabel = tabLocalizedLabel(tab, strings)
                    val activePillColor = if (palette.isSmokedGlass) {
                        Color(0x24FFFFFF)
                    } else {
                        palette.accent.copy(alpha = 0.18f)
                    }
                    val activePillBorder = if (selected && palette.isSmokedGlass) {
                        BorderStroke(1.dp, Color(0x1FFFFFFF))
                    } else null

                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = if (selected) activePillColor else Color.Transparent,
                        border = activePillBorder,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .pressableScale(pressedScale = 0.94f) { onSelectTab(tab) }
                            .testTag("nav_tab_${tab.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (selected) filledIcon else outlinedIcon,
                                contentDescription = tabLabel,
                                tint = if (selected) palette.accent else palette.textSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = tabLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.5.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (selected) palette.accent else palette.textSecondary,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SakinahNavRail(
    tabs: List<SakinahTab>,
    selectedTab: SakinahTab,
    onSelectTab: (SakinahTab) -> Unit
) {
    val palette = LocalSakinahPalette.current
    val strings = LocalSakinahStrings.current

    Surface(
        color = palette.navBarSurface,
        border = BorderStroke(1.dp, palette.glassBorder),
        modifier = Modifier.fillMaxHeight()
    ) {
        NavigationRail(
            containerColor = Color.Transparent,
            modifier = Modifier.statusBarsPadding()
        ) {
            Spacer(Modifier.size(16.dp))
            tabs.forEach { tab ->
                val selected = tab == selectedTab
                val (filledIcon, outlinedIcon) = tabIcons(tab)
                val tabLabel = tabLocalizedLabel(tab, strings)
                NavigationRailItem(
                    selected = selected,
                    onClick = { onSelectTab(tab) },
                    icon = {
                        Icon(
                            imageVector = if (selected) filledIcon else outlinedIcon,
                            contentDescription = tabLabel
                        )
                    },
                    label = { Text(tabLabel, maxLines = 1) },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = palette.accent,
                        selectedTextColor = palette.accent,
                        unselectedIconColor = palette.textSecondary,
                        unselectedTextColor = palette.textSecondary,
                        indicatorColor = if (palette.isSmokedGlass) Color(0x24FFFFFF) else palette.accent.copy(alpha = 0.16f)
                    ),
                    modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
                )
            }
        }
    }
}

private fun tabLocalizedLabel(tab: SakinahTab, strings: com.example.ui.theme.SakinahStrings): String = when (tab) {
    SakinahTab.HOME -> strings.navHome
    SakinahTab.RECITERS -> strings.navReciters
    SakinahTab.DOWNLOADS -> strings.navDownloads
    SakinahTab.STORIES -> strings.navStories
    SakinahTab.FAVORITES -> strings.navFavorites
    SakinahTab.SETTINGS -> strings.navSettings
    SakinahTab.ADMIN -> strings.navAdmin
}

private fun tabIcons(tab: SakinahTab) = when (tab) {
    SakinahTab.HOME -> Icons.Rounded.Home to Icons.Outlined.Home
    SakinahTab.RECITERS -> Icons.Rounded.LibraryMusic to Icons.Outlined.LibraryMusic
    SakinahTab.DOWNLOADS -> Icons.Rounded.DownloadForOffline to Icons.Outlined.DownloadForOffline
    SakinahTab.STORIES -> Icons.Rounded.Podcasts to Icons.Outlined.Podcasts
    SakinahTab.FAVORITES -> Icons.Rounded.Favorite to Icons.Outlined.FavoriteBorder
    SakinahTab.SETTINGS -> Icons.Rounded.Settings to Icons.Outlined.Settings
    SakinahTab.ADMIN -> Icons.Rounded.AdminPanelSettings to Icons.Outlined.AdminPanelSettings
}
