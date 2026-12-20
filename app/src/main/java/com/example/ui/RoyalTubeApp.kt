package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.VideoSettings
import androidx.compose.material.icons.outlined.ElectricBolt
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material.icons.outlined.VideoSettings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.PreferencesManager
import com.example.data.RoyalTubeRepository
import com.example.data.UiState
import com.example.data.signOutUser
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChannelScreen
import com.example.ui.screens.CreatorStudioScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProfileLibraryScreen
import com.example.ui.screens.ShortsScreen
import com.example.ui.screens.SubscriptionsScreen
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.theme.RoyalTubeTheme
import com.example.ui.viewmodel.RoyalTubeViewModel
import com.example.ui.viewmodel.VideoDetailViewModel
import com.example.util.LocalAppLanguage
import com.example.util.LocalAppResources
import com.example.util.rememberLocalizedResources
import com.example.util.tr
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private const val ROUTE_HOME = "home"
private const val ROUTE_SHORTS = "shorts"
private const val ROUTE_SUBSCRIPTIONS = "subscriptions"
private const val ROUTE_STUDIO = "studio"
private const val ROUTE_PROFILE = "profile"
private const val ROUTE_VIDEO = "video/{videoId}"
private const val ROUTE_CHANNEL = "channel/{channelId}"
private const val ROUTE_ADMIN = "admin"

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val mainTabs = listOf(
    NavTab(ROUTE_HOME, R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    NavTab(ROUTE_SHORTS, R.string.nav_shorts, Icons.Filled.ElectricBolt, Icons.Outlined.ElectricBolt, "nav_shorts"),
    NavTab(ROUTE_SUBSCRIPTIONS, R.string.nav_subscriptions, Icons.Filled.Subscriptions, Icons.Outlined.Subscriptions, "nav_subs"),
    NavTab(ROUTE_STUDIO, R.string.nav_studio, Icons.Filled.VideoSettings, Icons.Outlined.VideoSettings, "nav_studio"),
    NavTab(ROUTE_PROFILE, R.string.nav_profile, Icons.Filled.Person, Icons.Outlined.Person, "nav_profile")
)

@Composable
fun RoyalTubeApp() {
    val context = LocalContext.current
    val appScope = rememberCoroutineScope()
    val preferencesManager = remember(context.applicationContext) {
        PreferencesManager(context.applicationContext)
    }

    val languageCode by preferencesManager.languageFlow.collectAsStateWithLifecycle(initialValue = "en")
    val darkTheme by preferencesManager.darkThemeFlow.collectAsStateWithLifecycle(initialValue = true)
    val localizedResources = rememberLocalizedResources(languageCode)

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    CompositionLocalProvider(
        LocalAppLanguage provides languageCode,
        LocalAppResources provides localizedResources
    ) {
        RoyalTubeTheme(darkTheme = darkTheme) {
            val user = currentUser
            if (user == null) {
                AuthScreen(
                    currentLanguage = languageCode,
                    onSelectLanguage = { code ->
                        appScope.launch { preferencesManager.setLanguage(code) }
                    },
                    onAuthSuccess = {
                        currentUser = Firebase.auth.currentUser
                    }
                )
            } else {
                val uid = user.uid
                key(uid) {
                    AuthenticatedRoyalTubeShell(
                        currentUserId = uid,
                        fallbackName = user.displayName ?: user.email?.substringBefore("@") ?: "Royal Viewer",
                        fallbackEmail = user.email ?: "",
                        fallbackPhoto = user.photoUrl?.toString() ?: "",
                        preferencesManager = preferencesManager,
                        languageCode = languageCode,
                        darkTheme = darkTheme
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedRoyalTubeShell(
    currentUserId: String,
    fallbackName: String,
    fallbackEmail: String,
    fallbackPhoto: String,
    preferencesManager: PreferencesManager,
    languageCode: String,
    darkTheme: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: RoyalTubeViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                RoyalTubeViewModel(
                    repository = RoyalTubeRepository(db),
                    preferencesManager = preferencesManager,
                    currentUserId = currentUserId,
                    initialLanguage = languageCode
                )
            }
        }
    )

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showChrome = currentRoute in mainTabs.map { it.route }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val platformSettings by viewModel.platformSettings.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val publishedVideosState by viewModel.publishedVideosState.collectAsStateWithLifecycle()
    val filteredLongVideos by viewModel.filteredLongVideos.collectAsStateWithLifecycle()
    val shortsState by viewModel.shortsVideos.collectAsStateWithLifecycle()
    val myChannel by viewModel.myChannel.collectAsStateWithLifecycle()
    val myVideosState by viewModel.myVideosState.collectAsStateWithLifecycle()
    val publicChannelsState by viewModel.publicChannelsState.collectAsStateWithLifecycle()
    val subscriptions by viewModel.subscriptions.collectAsStateWithLifecycle()
    val likedVideos by viewModel.likedVideos.collectAsStateWithLifecycle()
    val watchHistory by viewModel.watchHistory.collectAsStateWithLifecycle()
    val adminVideosState by viewModel.adminVideosState.collectAsStateWithLifecycle()
    val adminChannelsState by viewModel.adminChannelsState.collectAsStateWithLifecycle()
    val adminReportsState by viewModel.adminReportsState.collectAsStateWithLifecycle()

    var uploadTrigger by remember { mutableStateOf(false) }
    var uploadKind by remember { mutableStateOf("video") }
    var initialShortId by remember { mutableStateOf<String?>(null) }

    val channelSavedMsg = tr(R.string.channel_saved)
    val videoPublishedMsg = tr(R.string.video_published)
    val videoUpdatedMsg = tr(R.string.video_updated)
    val deletedMsg = tr(R.string.deleted_successfully)
    val reportSubmittedMsg = tr(R.string.report_submitted)
    val settingsSavedMsg = tr(R.string.admin_settings_saved)

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val openVideo: (String) -> Unit = { videoId ->
        navController.navigate("video/$videoId")
    }

    val openChannel: (String) -> Unit = { channelId ->
        navController.navigate("channel/$channelId")
    }

    val channelMap = remember(publicChannelsState, myChannel) {
        val list = (publicChannelsState as? UiState.Success)?.data.orEmpty().toMutableList()
        val mine = myChannel
        if (mine != null && list.none { it.id == mine.id }) list.add(mine)
        list.associateBy { it.id }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showChrome && !useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        mainTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tr(tab.labelRes)
                                    )
                                },
                                label = { Text(tr(tab.labelRes), maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(tab.testTag)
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
                if (showChrome && useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        mainTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tr(tab.labelRes)
                                    )
                                },
                                label = { Text(tr(tab.labelRes), maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_HOME,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable(ROUTE_HOME) {
                            HomeScreen(
                                videosState = filteredLongVideos,
                                shortsState = shortsState,
                                platformSettings = platformSettings,
                                searchQuery = searchQuery,
                                selectedCategory = selectedCategory,
                                onSearchQueryChange = viewModel::setSearchQuery,
                                onSelectCategory = viewModel::selectCategory,
                                onSelectLanguage = viewModel::setLanguage,
                                onVideoClick = openVideo,
                                onShortClick = { shortId ->
                                    initialShortId = shortId
                                    navigateToTab(ROUTE_SHORTS)
                                },
                                onSeeAllShorts = {
                                    initialShortId = null
                                    navigateToTab(ROUTE_SHORTS)
                                },
                                onChannelClick = openChannel,
                                onUploadClick = {
                                    uploadKind = "video"
                                    uploadTrigger = true
                                    navigateToTab(ROUTE_STUDIO)
                                }
                            )
                        }

                        composable(ROUTE_SHORTS) {
                            ShortsScreen(
                                shortsState = shortsState,
                                likedVideos = likedVideos,
                                subscriptions = subscriptions,
                                initialShortId = initialShortId,
                                onToggleLike = viewModel::toggleLike,
                                onToggleSubscribe = viewModel::toggleSubscribe,
                                onOpenComments = openVideo,
                                onChannelClick = openChannel,
                                onRecordView = viewModel::recordView,
                                onReport = { video, reason, details ->
                                    viewModel.submitReport("video", video.id, video.title, reason, details, reportSubmittedMsg)
                                },
                                onCreateShortClick = {
                                    uploadKind = "short"
                                    uploadTrigger = true
                                    navigateToTab(ROUTE_STUDIO)
                                }
                            )
                        }

                        composable(ROUTE_SUBSCRIPTIONS) {
                            SubscriptionsScreen(
                                subscriptions = subscriptions,
                                publicChannelsState = publicChannelsState,
                                publishedVideosState = publishedVideosState,
                                onChannelClick = openChannel,
                                onVideoClick = openVideo,
                                onToggleSubscribe = viewModel::toggleSubscribe
                            )
                        }

                        composable(ROUTE_STUDIO) {
                            CreatorStudioScreen(
                                myChannel = myChannel,
                                myVideosState = myVideosState,
                                platformSettings = platformSettings,
                                isBusy = isBusy,
                                openUploadImmediately = uploadTrigger,
                                initialUploadKind = uploadKind,
                                onConsumeUploadTrigger = { uploadTrigger = false },
                                onSaveChannel = { name, handle, desc, cat, avatar, banner, onDone ->
                                    viewModel.saveChannel(name, handle, desc, cat, avatar, banner, channelSavedMsg, onDone)
                                },
                                onPublishVideo = { title, desc, url, thumb, cat, lang, kind, dur, tags, onDone ->
                                    viewModel.publishVideo(title, desc, url, thumb, cat, lang, kind, dur, tags, videoPublishedMsg, onDone)
                                },
                                onUpdateVideo = { id, title, desc, thumb, cat, lang, kind, tags, onDone ->
                                    viewModel.updateVideoMetadata(id, title, desc, thumb, cat, lang, kind, tags, videoUpdatedMsg, onDone)
                                },
                                onDeleteVideo = { video ->
                                    viewModel.deleteVideo(video, decrementChannelCount = true, successMessage = deletedMsg)
                                },
                                onVideoClick = openVideo,
                                onOpenChannel = openChannel
                            )
                        }

                        composable(ROUTE_PROFILE) {
                            ProfileLibraryScreen(
                                userProfile = userProfile,
                                fallbackName = fallbackName,
                                fallbackEmail = fallbackEmail,
                                fallbackPhoto = fallbackPhoto,
                                myChannel = myChannel,
                                isAdmin = isAdmin,
                                darkTheme = darkTheme,
                                likedVideos = likedVideos,
                                watchHistory = watchHistory,
                                onSelectLanguage = viewModel::setLanguage,
                                onToggleDarkTheme = viewModel::setDarkTheme,
                                onOpenChannel = openChannel,
                                onOpenStudio = { navigateToTab(ROUTE_STUDIO) },
                                onOpenAdminPanel = { navController.navigate(ROUTE_ADMIN) },
                                onOpenVideo = openVideo,
                                onSignOut = {
                                    signOutUser(credentialManager = credentialManager, scope = scope)
                                }
                            )
                        }

                        composable(
                            route = ROUTE_VIDEO,
                            arguments = listOf(navArgument("videoId") { type = NavType.StringType })
                        ) { entry ->
                            val videoId = entry.arguments?.getString("videoId").orEmpty()
                            val detailVm: VideoDetailViewModel = viewModel(
                                key = "video_${currentUserId}_$videoId",
                                factory = viewModelFactory {
                                    initializer {
                                        val app = checkNotNull(this[APPLICATION_KEY])
                                        val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                                        VideoDetailViewModel(RoyalTubeRepository(db), videoId)
                                    }
                                }
                            )
                            val allPublished = (publishedVideosState as? UiState.Success)?.data.orEmpty()
                            VideoPlayerScreen(
                                detailViewModel = detailVm,
                                currentUserId = currentUserId,
                                currentUserName = userProfile?.displayName?.ifBlank { fallbackName } ?: fallbackName,
                                currentUserPhoto = userProfile?.photoUrl?.ifBlank { fallbackPhoto } ?: fallbackPhoto,
                                isAdmin = isAdmin,
                                likedVideos = likedVideos,
                                subscriptions = subscriptions,
                                allPublishedVideos = allPublished,
                                channelLookup = { channelMap[it] },
                                onBack = { navController.popBackStack() },
                                onToggleLike = viewModel::toggleLike,
                                onToggleSubscribe = viewModel::toggleSubscribe,
                                onChannelClick = openChannel,
                                onOpenVideo = openVideo,
                                onReport = { video, reason, details ->
                                    viewModel.submitReport("video", video.id, video.title, reason, details, reportSubmittedMsg)
                                },
                                onShowMessage = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )
                        }

                        composable(
                            route = ROUTE_CHANNEL,
                            arguments = listOf(navArgument("channelId") { type = NavType.StringType })
                        ) { entry ->
                            val channelId = entry.arguments?.getString("channelId").orEmpty()
                            val liveChannel by remember(channelId) {
                                viewModel.observeChannel(channelId)
                            }.collectAsStateWithLifecycle(initialValue = channelMap[channelId])
                            val allVideos = if (channelId == currentUserId) {
                                (myVideosState as? UiState.Success)?.data.orEmpty()
                            } else {
                                (publishedVideosState as? UiState.Success)?.data.orEmpty()
                                    .filter { it.channelId == channelId }
                            }
                            ChannelScreen(
                                channel = liveChannel,
                                channelVideos = allVideos,
                                currentUserId = currentUserId,
                                subscriptions = subscriptions,
                                onBack = { navController.popBackStack() },
                                onToggleSubscribe = viewModel::toggleSubscribe,
                                onVideoClick = openVideo,
                                onShortClick = { shortId ->
                                    initialShortId = shortId
                                    navigateToTab(ROUTE_SHORTS)
                                },
                                onEditChannelClick = { navigateToTab(ROUTE_STUDIO) }
                            )
                        }

                        composable(ROUTE_ADMIN) {
                            AdminPanelScreen(
                                isAdmin = isAdmin,
                                videosState = adminVideosState,
                                channelsState = adminChannelsState,
                                reportsState = adminReportsState,
                                platformSettings = platformSettings,
                                isBusy = isBusy,
                                onBack = { navController.popBackStack() },
                                onSetVideoStatus = viewModel::adminSetVideoStatus,
                                onDeleteVideo = { video ->
                                    viewModel.deleteVideo(
                                        video = video,
                                        decrementChannelCount = video.ownerId == currentUserId,
                                        successMessage = deletedMsg
                                    )
                                },
                                onUpdateChannel = viewModel::adminUpdateChannel,
                                onUpdateReportStatus = viewModel::adminUpdateReportStatus,
                                onSaveSettings = { en, hi, uploads, autoApprove ->
                                    viewModel.adminSavePlatformSettings(en, hi, uploads, autoApprove, settingsSavedMsg)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
