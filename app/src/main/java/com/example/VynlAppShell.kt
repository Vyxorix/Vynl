/*
 * Vynl — Open-Source Adless Music Player
 * Copyright (C) 2026 Vyxorix (https://github.com/Vyxorix)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.example

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.vynl.core.data.preferences.VynlAppPreferences
import com.vynl.core.data.showcase.VynlShowcaseCatalog
import com.vynl.core.designsystem.components.VynlBottomBar
import com.vynl.core.designsystem.components.VynlNavigationRail
import com.vynl.core.designsystem.components.VynlTabDestination
import com.vynl.core.designsystem.theme.VynlMotion
import com.vynl.core.designsystem.theme.VynlThemeTokens
import com.vynl.core.model.AlbumItem
import com.vynl.core.model.ArtistItem
import com.vynl.core.model.ArtworkKey
import com.vynl.core.model.AudioFocusMode
import com.vynl.core.model.AutoPlaylistKind
import com.vynl.core.model.ContentState
import com.vynl.core.model.PlayerPanel
import com.vynl.core.model.PlayerShellState
import com.vynl.core.model.PlaylistItem
import com.vynl.core.model.SourceKind
import com.vynl.core.model.SurfaceMode
import com.vynl.core.model.TrackItem
import com.vynl.core.model.UiDensity
import com.vynl.core.model.VynlPaletteId
import com.vynl.core.navigation.VynlRoute
import com.vynl.feature.discover.DiscoverScreen
import com.vynl.feature.gallery.DesignGalleryScreen
import com.vynl.feature.home.HomeScreen
import com.vynl.feature.library.AlbumDetailRoute
import com.vynl.feature.library.ArtistDetailRoute
import com.vynl.feature.library.AutoPlaylistDetailRoute
import com.vynl.feature.library.BatchTagEditorRoute
import com.vynl.feature.library.CreateEditPlaylistRoute
import com.vynl.feature.library.LibraryRoute
import com.vynl.feature.library.LibraryRouteNavigation
import com.vynl.feature.library.LibraryScreen
import com.vynl.feature.library.ListeningHistoryRoute
import com.vynl.feature.library.LocalScannerRoute
import com.vynl.feature.library.PlaylistDetailRoute
import com.vynl.feature.library.SmartPlaylistBuilderRoute
import com.vynl.feature.player.FullPlayerCallbacks
import com.vynl.feature.player.FullPlayerScreen
import com.vynl.feature.player.GlobalMiniPlayer
import com.vynl.feature.search.SearchScreen
import com.vynl.feature.search.SearchScreenCallbacks
import com.vynl.feature.search.SearchUiState
import com.vynl.feature.sources.SourcesSettingsCallbacks
import com.vynl.feature.sources.SourcesSettingsScreen
import com.vynl.feature.sources.SourcesUiState
import kotlinx.coroutines.launch

@Immutable
data class VynlShellUiState(
    val preferences: VynlAppPreferences,
    val playerState: PlayerShellState,
    val likedTrackIds: Set<String>,
    val isPlayerExpanded: Boolean,
    val isDebugBuild: Boolean,
    val pinnedPlaylists: List<PlaylistItem> = VynlShowcaseCatalog.playlists,
    val recentTracks: List<TrackItem> = VynlShowcaseCatalog.tracks.take(3)
)

@Immutable
data class VynlShellCallbacks(
    val onTrackClick: (TrackItem) -> Unit = {},
    val onPlayTrackInContext: (TrackItem, List<TrackItem>) -> Unit = { track, _ -> onTrackClick(track) },
    val onPlayNext: (TrackItem) -> Unit = {},
    val onAddToQueue: (TrackItem) -> Unit = {},
    val onMoveQueueItem: (Int, Int) -> Unit = { _, _ -> },
    val onRemoveQueueItem: (Int) -> Unit = {},
    val onClearQueue: () -> Unit = {},
    val onTogglePlayPause: () -> Unit = {},
    val onNextClick: () -> Unit = {},
    val onPreviousClick: () -> Unit = {},
    val onSeekFraction: (Float) -> Unit = {},
    val onSeekBySeconds: (Int) -> Unit = {},
    val onToggleLike: (String) -> Unit = {},
    val onToggleShuffle: () -> Unit = {},
    val onCycleRepeat: () -> Unit = {},
    val onSelectPlaybackSpeed: (Float) -> Unit = {},
    val onSelectPlayerPanel: (PlayerPanel) -> Unit = {},
    val onSelectSleepTimer: (Int?) -> Unit = {},
    val onDismissPlaybackError: () -> Unit = {},
    val onExpandPlayer: () -> Unit = {},
    val onMinimizePlayer: () -> Unit = {},
    val onSelectSurfaceMode: (SurfaceMode) -> Unit = {},
    val onSelectPalette: (VynlPaletteId) -> Unit = {},
    val onToggleDynamicArt: (Boolean) -> Unit = {},
    val onSelectDensity: (UiDensity) -> Unit = {},
    val onToggleAnimations: (Boolean) -> Unit = {},
    val onToggleDiscovery: (Boolean) -> Unit = {},
    val onToggleNotifications: (Boolean) -> Unit = {},
    val onSelectAudioFocusMode: (AudioFocusMode) -> Unit = {},
    val onTogglePauseOnHeadphoneUnplug: (Boolean) -> Unit = {},
    val onToggleBluetoothAutoResume: (Boolean) -> Unit = {}
)

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun VynlAppShell(
    uiState: VynlShellUiState,
    callbacks: VynlShellCallbacks,
    searchSlot: (@Composable (bottomContentPadding: Dp, listState: LazyListState) -> Unit)? = null,
    sourcesSlot: (@Composable (onBack: () -> Unit) -> Unit)? = null,
    useHiltLibraryRoutes: Boolean = false
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val isSubScreen = isSubScreenRoute(currentRoute)
    val routeTab = if (isSubScreen) null else resolvePrimaryTabFromRoute(currentRoute)
    var lastPrimaryTab by rememberSaveable { mutableStateOf(VynlTabDestination.HOME) }
    LaunchedEffect(routeTab) {
        if (routeTab != null) {
            lastPrimaryTab = routeTab
        }
    }
    val activeTab = routeTab ?: lastPrimaryTab

    val showMessageSnack: (String) -> Unit = { msg ->
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }
    val showNotificationsSnack: () -> Unit = { showMessageSnack("Local notifications are up to date") }
    val navigateToTab: (VynlTabDestination) -> Unit = { tab ->
        lastPrimaryTab = tab
        navController.navigateToPrimaryTab(tab)
    }

    val hasTrack = uiState.playerState.currentTrack != null
    val miniPlayerPadding = if (hasTrack) VynlThemeTokens.spacing.miniPlayerHeight + 16.dp else 0.dp
    val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize()
    ) {
        SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useSidebar = maxWidth >= 600.dp
                val bottomContentPadding = miniPlayerPadding + navBarInset + if (useSidebar) 0.dp else 82.dp

                Row(modifier = Modifier.fillMaxSize()) {
                    if (useSidebar && !isSubScreen) {
                        VynlNavigationRail(
                            selectedTab = activeTab,
                            onSelectTab = navigateToTab,
                            modifier = Modifier.fillMaxHeight()
                        )
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        VynlTabNavHost(
                            navController = navController,
                            uiState = uiState,
                            callbacks = callbacks,
                            bottomContentPadding = bottomContentPadding,
                            onNotificationsClick = showNotificationsSnack,
                            onShowMessage = showMessageSnack,
                            searchSlot = searchSlot,
                            sourcesSlot = sourcesSlot,
                            useHiltLibraryRoutes = useHiltLibraryRoutes
                        )

                        if (!isSubScreen) {
                            VynlBottomDock(
                                uiState = uiState,
                                activeTab = activeTab,
                                useSidebar = useSidebar,
                                callbacks = callbacks,
                                onSelectTab = navigateToTab,
                                sharedTransitionScope = this@SharedTransitionLayout,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                            )
                        }

                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = miniPlayerPadding + navBarInset + 78.dp)
                        )
                    }
                }

                VynlFullPlayerOverlay(
                    uiState = uiState,
                    callbacks = callbacks,
                    sharedTransitionScope = this@SharedTransitionLayout
                )
            }
        }
    }
}

@Composable
private fun VynlTabNavHost(
    navController: NavHostController,
    uiState: VynlShellUiState,
    callbacks: VynlShellCallbacks,
    bottomContentPadding: Dp,
    onNotificationsClick: () -> Unit,
    onShowMessage: (String) -> Unit,
    searchSlot: (@Composable (Dp, LazyListState) -> Unit)?,
    sourcesSlot: (@Composable (onBack: () -> Unit) -> Unit)?,
    useHiltLibraryRoutes: Boolean
) {
    val homeListState = rememberLazyListState()
    val searchListState = rememberLazyListState()
    val discoverListState = rememberLazyListState()
    val libraryListState = rememberLazyListState()
    val animDuration = if (uiState.preferences.themeConfig.animationsEnabled) 220 else 0

    NavHost(
        navController = navController,
        startDestination = VynlRoute.Home,
        enterTransition = { fadeIn(tween(animDuration)) },
        exitTransition = { fadeOut(tween(animDuration)) },
        popEnterTransition = { fadeIn(tween(animDuration)) },
        popExitTransition = { fadeOut(tween(animDuration)) },
        modifier = Modifier.fillMaxSize()
    ) {
        composable<VynlRoute.Home> {
            VynlHomeTab(
                uiState = uiState,
                callbacks = callbacks,
                bottomContentPadding = bottomContentPadding,
                listState = homeListState,
                navController = navController,
                onNotificationsClick = onNotificationsClick,
                useHiltLibraryRoutes = useHiltLibraryRoutes
            )
        }
        composable<VynlRoute.Search> {
            if (searchSlot != null) {
                searchSlot(bottomContentPadding, searchListState)
            } else {
                FallbackSearchScreen(
                    activeTrackId = uiState.playerState.currentTrack?.id,
                    likedTrackIds = uiState.likedTrackIds,
                    bottomContentPadding = bottomContentPadding,
                    listState = searchListState,
                    callbacks = callbacks
                )
            }
        }
        composable<VynlRoute.Discover> {
            DiscoverScreen(
                activeTrackId = uiState.playerState.currentTrack?.id,
                likedTrackIds = uiState.likedTrackIds,
                discoveryEnabled = uiState.preferences.discoveryEnabled,
                notificationsEnabled = uiState.preferences.localNotificationsEnabled,
                bottomContentPadding = bottomContentPadding,
                listState = discoverListState,
                onAvatarClick = { navController.navigate(VynlRoute.ProfileHub) },
                onNotificationsClick = onNotificationsClick,
                onTrackClick = callbacks.onTrackClick,
                onToggleLike = callbacks.onToggleLike
            )
        }
        composable<VynlRoute.Library> {
            if (useHiltLibraryRoutes) {
                LibraryRoute(
                    activeTrackId = uiState.playerState.currentTrack?.id,
                    likedTrackIds = uiState.likedTrackIds,
                    notificationsEnabled = uiState.preferences.localNotificationsEnabled,
                    bottomContentPadding = bottomContentPadding,
                    listState = libraryListState,
                    navigation = rememberLibraryNavigation(navController, onNotificationsClick),
                    onPlayTrack = callbacks.onPlayTrackInContext,
                    onPlayNext = callbacks.onPlayNext,
                    onAddToQueue = callbacks.onAddToQueue,
                    onToggleLike = callbacks.onToggleLike,
                    onShowMessage = onShowMessage
                )
            } else {
                LibraryScreen(
                    activeTrackId = uiState.playerState.currentTrack?.id,
                    likedTrackIds = uiState.likedTrackIds,
                    notificationsEnabled = uiState.preferences.localNotificationsEnabled,
                    bottomContentPadding = bottomContentPadding,
                    listState = libraryListState,
                    onAvatarClick = { navController.navigate(VynlRoute.ProfileHub) },
                    onNotificationsClick = onNotificationsClick,
                    onTrackClick = callbacks.onTrackClick,
                    onToggleLike = callbacks.onToggleLike
                )
            }
        }
        libraryDetailRoutes(navController, uiState, callbacks, onShowMessage)
        profileAndSystemRoutes(navController, uiState, callbacks, sourcesSlot, useHiltLibraryRoutes)
    }
}

@Composable
private fun rememberLibraryNavigation(
    navController: NavHostController,
    onNotificationsClick: () -> Unit
): LibraryRouteNavigation = remember(navController, onNotificationsClick) {
    LibraryRouteNavigation(
        onAvatarClick = { navController.navigate(VynlRoute.ProfileHub) },
        onNotificationsClick = onNotificationsClick,
        onOpenCreatePlaylist = { navController.navigate(VynlRoute.CreateEditPlaylist()) },
        onOpenSmartPlaylistBuilder = { navController.navigate(VynlRoute.SmartPlaylistBuilder()) },
        onOpenLocalScanner = { navController.navigate(VynlRoute.LibraryScanner) },
        onOpenListeningHistory = { navController.navigate(VynlRoute.ListeningHistory) },
        onOpenPlaylistDetail = { playlist -> navController.navigate(VynlRoute.PlaylistDetail(playlist.id)) },
        onOpenAutoPlaylist = { kind -> navController.navigate(VynlRoute.AutoPlaylistDetail(kind.name)) },
        onOpenAlbumDetail = { album ->
            navController.navigate(
                VynlRoute.AlbumDetail(
                    albumId = album.id,
                    title = album.title,
                    artist = album.artist,
                    sourceName = album.source.name,
                    year = album.year,
                    artworkUrl = album.artworkUrl
                )
            )
        },
        onOpenArtistDetail = { artist ->
            navController.navigate(
                VynlRoute.ArtistDetail(
                    artistId = artist.id,
                    name = artist.name,
                    genre = artist.genre,
                    sourceName = artist.source.name,
                    artworkUrl = artist.artworkUrl
                )
            )
        },
        onOpenBatchTagEditor = { ids ->
            navController.navigate(VynlRoute.BatchTagEditor(ids.joinToString(",")))
        }
    )
}

private fun NavGraphBuilder.libraryDetailRoutes(
    navController: NavHostController,
    uiState: VynlShellUiState,
    callbacks: VynlShellCallbacks,
    onShowMessage: (String) -> Unit
) {
    composable<VynlRoute.PlaylistDetail> { entry ->
        val args = entry.toRoute<VynlRoute.PlaylistDetail>()
        PlaylistDetailRoute(
            playlistId = args.playlistId,
            activeTrackId = uiState.playerState.currentTrack?.id,
            likedTrackIds = uiState.likedTrackIds,
            onBack = { navController.popBackStack() },
            onEditManualPlaylist = { id -> navController.navigate(VynlRoute.CreateEditPlaylist(id)) },
            onEditSmartPlaylist = { id -> navController.navigate(VynlRoute.SmartPlaylistBuilder(id)) },
            onOpenBatchTagEditor = { ids ->
                navController.navigate(VynlRoute.BatchTagEditor(ids.joinToString(",")))
            },
            onPlayTrack = callbacks.onPlayTrackInContext,
            onPlayNext = callbacks.onPlayNext,
            onAddToQueue = callbacks.onAddToQueue,
            onToggleLike = callbacks.onToggleLike,
            onShowMessage = onShowMessage
        )
    }
    composable<VynlRoute.AutoPlaylistDetail> { entry ->
        val args = entry.toRoute<VynlRoute.AutoPlaylistDetail>()
        val kind = AutoPlaylistKind.entries.firstOrNull { it.name == args.kindName }
            ?: AutoPlaylistKind.RECENTLY_PLAYED
        AutoPlaylistDetailRoute(
            kind = kind,
            activeTrackId = uiState.playerState.currentTrack?.id,
            likedTrackIds = uiState.likedTrackIds,
            onBack = { navController.popBackStack() },
            onPlayTrack = callbacks.onPlayTrackInContext,
            onPlayNext = callbacks.onPlayNext,
            onAddToQueue = callbacks.onAddToQueue,
            onToggleLike = callbacks.onToggleLike
        )
    }
    composable<VynlRoute.AlbumDetail> { entry ->
        val args = entry.toRoute<VynlRoute.AlbumDetail>()
        val source = SourceKind.entries.firstOrNull { it.name == args.sourceName } ?: SourceKind.LOCAL
        AlbumDetailRoute(
            album = AlbumItem(
                id = args.albumId,
                title = args.title,
                artist = args.artist,
                year = args.year,
                trackCount = 0,
                source = source,
                artwork = ArtworkKey.AMBER_SLEEVE,
                artworkUrl = args.artworkUrl
            ),
            activeTrackId = uiState.playerState.currentTrack?.id,
            likedTrackIds = uiState.likedTrackIds,
            onBack = { navController.popBackStack() },
            onPlayTrack = callbacks.onPlayTrackInContext,
            onPlayNext = callbacks.onPlayNext,
            onAddToQueue = callbacks.onAddToQueue,
            onToggleLike = callbacks.onToggleLike
        )
    }
    composable<VynlRoute.ArtistDetail> { entry ->
        val args = entry.toRoute<VynlRoute.ArtistDetail>()
        val source = SourceKind.entries.firstOrNull { it.name == args.sourceName } ?: SourceKind.LOCAL
        ArtistDetailRoute(
            artist = ArtistItem(
                id = args.artistId,
                name = args.name,
                genre = args.genre,
                source = source,
                artwork = ArtworkKey.CRIMSON_SLEEVE,
                artworkUrl = args.artworkUrl
            ),
            activeTrackId = uiState.playerState.currentTrack?.id,
            likedTrackIds = uiState.likedTrackIds,
            onBack = { navController.popBackStack() },
            onPlayTrack = callbacks.onPlayTrackInContext,
            onPlayNext = callbacks.onPlayNext,
            onAddToQueue = callbacks.onAddToQueue,
            onToggleLike = callbacks.onToggleLike
        )
    }
    composable<VynlRoute.CreateEditPlaylist> { entry ->
        val args = entry.toRoute<VynlRoute.CreateEditPlaylist>()
        CreateEditPlaylistRoute(
            playlistId = args.playlistId,
            onBack = { navController.popBackStack() },
            onSaved = { savedId ->
                navController.popBackStack()
                if (args.playlistId == null) navController.navigate(VynlRoute.PlaylistDetail(savedId))
            }
        )
    }
    composable<VynlRoute.SmartPlaylistBuilder> { entry ->
        val args = entry.toRoute<VynlRoute.SmartPlaylistBuilder>()
        SmartPlaylistBuilderRoute(
            playlistId = args.playlistId,
            onBack = { navController.popBackStack() },
            onSaved = { savedId ->
                navController.popBackStack()
                if (args.playlistId == null) navController.navigate(VynlRoute.PlaylistDetail(savedId))
            }
        )
    }
    composable<VynlRoute.LibraryScanner> {
        LocalScannerRoute(onBack = { navController.popBackStack() }, onShowMessage = onShowMessage)
    }
    composable<VynlRoute.BatchTagEditor> { entry ->
        val args = entry.toRoute<VynlRoute.BatchTagEditor>()
        val ids = args.trackIdsCsv.split(",").filter { it.isNotBlank() }
        BatchTagEditorRoute(
            trackIds = ids,
            onBack = { navController.popBackStack() },
            onShowMessage = onShowMessage
        )
    }
    composable<VynlRoute.ListeningHistory> {
        ListeningHistoryRoute(
            activeTrackId = uiState.playerState.currentTrack?.id,
            likedTrackIds = uiState.likedTrackIds,
            onBack = { navController.popBackStack() },
            onPlayTrack = callbacks.onPlayTrackInContext,
            onToggleLike = callbacks.onToggleLike
        )
    }
}

private fun NavGraphBuilder.profileAndSystemRoutes(
    navController: NavHostController,
    uiState: VynlShellUiState,
    callbacks: VynlShellCallbacks,
    sourcesSlot: (@Composable (onBack: () -> Unit) -> Unit)?,
    useHiltLibraryRoutes: Boolean
) {
    composable<VynlRoute.ProfileHub> {
        ProfileHubScreen(
            discoveryEnabled = uiState.preferences.discoveryEnabled,
            notificationsEnabled = uiState.preferences.localNotificationsEnabled,
            showDebugGallery = uiState.isDebugBuild,
            onToggleDiscovery = callbacks.onToggleDiscovery,
            onToggleNotifications = callbacks.onToggleNotifications,
            onOpenSources = { navController.navigate(VynlRoute.Sources) },
            onOpenHistory = if (useHiltLibraryRoutes) {
                { navController.navigate(VynlRoute.ListeningHistory) }
            } else {
                null
            },
            onOpenDesignGallery = {
                if (uiState.isDebugBuild) navController.navigate(VynlRoute.DesignGallery)
            },
            onBack = { navController.popBackStack() }
        )
    }
    composable<VynlRoute.Sources> {
        if (sourcesSlot != null) {
            sourcesSlot { navController.popBackStack() }
        } else {
            SourcesSettingsScreen(
                uiState = SourcesUiState(),
                callbacks = SourcesSettingsCallbacks(onBack = { navController.popBackStack() })
            )
        }
    }
    composable<VynlRoute.DesignGallery> {
        DesignGalleryScreen(
            themeConfig = uiState.preferences.themeConfig,
            onSelectSurfaceMode = callbacks.onSelectSurfaceMode,
            onSelectPalette = callbacks.onSelectPalette,
            onToggleDynamicArt = callbacks.onToggleDynamicArt,
            onSelectDensity = callbacks.onSelectDensity,
            onToggleAnimations = callbacks.onToggleAnimations,
            onBack = { navController.popBackStack() }
        )
    }
}

@Composable
private fun FallbackSearchScreen(
    activeTrackId: String?,
    likedTrackIds: Set<String>,
    bottomContentPadding: Dp,
    listState: LazyListState,
    callbacks: VynlShellCallbacks
) {
    var query by rememberSaveable { mutableStateOf("") }
    SearchScreen(
        uiState = SearchUiState(
            query = query,
            activeSources = listOf(SourceKind.AUDIUS),
            history = VynlShowcaseCatalog.recentSearches,
            trendingState = ContentState.Success(VynlShowcaseCatalog.tracks.take(3))
        ),
        activeTrackId = activeTrackId,
        likedTrackIds = likedTrackIds,
        bottomContentPadding = bottomContentPadding,
        listState = listState,
        callbacks = SearchScreenCallbacks(
            onQueryChange = { query = it },
            onSubmitSearch = { query = it },
            onResetSearch = { query = "" },
            onPlayTrack = { track, queue -> callbacks.onPlayTrackInContext(track, queue) },
            onPlayNext = callbacks.onPlayNext,
            onAddToQueue = callbacks.onAddToQueue,
            onToggleLike = callbacks.onToggleLike
        )
    )
}

@Composable
private fun VynlHomeTab(
    uiState: VynlShellUiState,
    callbacks: VynlShellCallbacks,
    bottomContentPadding: Dp,
    listState: LazyListState,
    navController: NavHostController,
    onNotificationsClick: () -> Unit,
    useHiltLibraryRoutes: Boolean
) {
    HomeScreen(
        activeTrackId = uiState.playerState.currentTrack?.id,
        likedTrackIds = uiState.likedTrackIds,
        discoveryEnabled = uiState.preferences.discoveryEnabled,
        notificationsEnabled = uiState.preferences.localNotificationsEnabled,
        showDebugGalleryShortcut = uiState.isDebugBuild,
        bottomContentPadding = bottomContentPadding,
        listState = listState,
        onAvatarClick = { navController.navigate(VynlRoute.ProfileHub) },
        onNotificationsClick = onNotificationsClick,
        onOpenDesignGallery = {
            if (uiState.isDebugBuild) {
                navController.navigate(VynlRoute.DesignGallery)
            }
        },
        onTrackClick = callbacks.onTrackClick,
        onToggleLike = callbacks.onToggleLike,
        pinnedPlaylists = uiState.pinnedPlaylists,
        recentTracks = uiState.recentTracks,
        onPlaylistClick = { playlist ->
            if (useHiltLibraryRoutes) {
                navController.navigate(VynlRoute.PlaylistDetail(playlist.id))
            } else {
                callbacks.onTrackClick(VynlShowcaseCatalog.tracks.first())
            }
        }
    )
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun VynlBottomDock(
    uiState: VynlShellUiState,
    activeTab: VynlTabDestination,
    useSidebar: Boolean,
    callbacks: VynlShellCallbacks,
    onSelectTab: (VynlTabDestination) -> Unit,
    sharedTransitionScope: SharedTransitionScope,
    modifier: Modifier = Modifier
) {
    val playerState = uiState.playerState
    Column(modifier = modifier) {
        AnimatedVisibility(
            visible = playerState.currentTrack != null && !uiState.isPlayerExpanded,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val baseModifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            GlobalMiniPlayer(
                playerState = playerState,
                onTogglePlayPause = callbacks.onTogglePlayPause,
                onNextClick = callbacks.onNextClick,
                onPreviousClick = callbacks.onPreviousClick,
                onExpandPlayer = callbacks.onExpandPlayer,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = this,
                modifier = if (useSidebar) {
                    baseModifier.windowInsetsPadding(WindowInsets.navigationBars)
                } else {
                    baseModifier
                }
            )
        }
        if (!useSidebar) {
            VynlBottomBar(
                selectedTab = activeTab,
                onSelectTab = onSelectTab
            )
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun VynlFullPlayerOverlay(
    uiState: VynlShellUiState,
    callbacks: VynlShellCallbacks,
    sharedTransitionScope: SharedTransitionScope
) {
    val motionSpec = VynlMotion.fluidSpring<IntOffset>(
        uiState.preferences.themeConfig.animationsEnabled
    )
    AnimatedVisibility(
        visible = uiState.isPlayerExpanded && uiState.playerState.currentTrack != null,
        enter = slideInVertically(animationSpec = motionSpec) { it } + fadeIn(),
        exit = slideOutVertically(animationSpec = motionSpec) { it } + fadeOut()
    ) {
        FullPlayerScreen(
            playerState = uiState.playerState,
            likedTrackIds = uiState.likedTrackIds,
            callbacks = FullPlayerCallbacks(
                onMinimize = callbacks.onMinimizePlayer,
                onTogglePlayPause = callbacks.onTogglePlayPause,
                onPreviousClick = callbacks.onPreviousClick,
                onNextClick = callbacks.onNextClick,
                onSeekFraction = callbacks.onSeekFraction,
                onSeekBySeconds = callbacks.onSeekBySeconds,
                onToggleLike = callbacks.onToggleLike,
                onToggleShuffle = callbacks.onToggleShuffle,
                onCycleRepeat = callbacks.onCycleRepeat,
                onSelectPanel = callbacks.onSelectPlayerPanel,
                onSelectSleepTimer = callbacks.onSelectSleepTimer,
                onSelectQueueTrack = callbacks.onTrackClick,
                onMoveQueueItem = callbacks.onMoveQueueItem,
                onRemoveQueueItem = callbacks.onRemoveQueueItem,
                onClearQueue = callbacks.onClearQueue,
                onSelectPlaybackSpeed = callbacks.onSelectPlaybackSpeed,
                onSelectAudioFocusMode = callbacks.onSelectAudioFocusMode,
                onTogglePauseOnHeadphoneUnplug = callbacks.onTogglePauseOnHeadphoneUnplug,
                onToggleBluetoothAutoResume = callbacks.onToggleBluetoothAutoResume,
                onDismissError = callbacks.onDismissPlaybackError
            ),
            sharedTransitionScope = sharedTransitionScope,
            animatedVisibilityScope = this
        )
    }
}

private fun isSubScreenRoute(route: String?): Boolean {
    if (route == null) return false
    val markers = listOf(
        "ProfileHub",
        "Sources",
        "DesignGallery",
        "PlaylistDetail",
        "AutoPlaylistDetail",
        "AlbumDetail",
        "ArtistDetail",
        "CreateEditPlaylist",
        "SmartPlaylistBuilder",
        "LibraryScanner",
        "BatchTagEditor",
        "ListeningHistory"
    )
    return markers.any { route.contains(it) }
}

private fun resolvePrimaryTabFromRoute(route: String?): VynlTabDestination? = when {
    route?.endsWith(".Search") == true -> VynlTabDestination.SEARCH
    route?.endsWith(".Discover") == true -> VynlTabDestination.DISCOVER
    route?.endsWith(".Library") == true -> VynlTabDestination.LIBRARY
    route?.endsWith(".Home") == true -> VynlTabDestination.HOME
    else -> null
}

private fun NavHostController.navigateToPrimaryTab(tab: VynlTabDestination) {
    val route: VynlRoute = when (tab) {
        VynlTabDestination.HOME -> VynlRoute.Home
        VynlTabDestination.SEARCH -> VynlRoute.Search
        VynlTabDestination.DISCOVER -> VynlRoute.Discover
        VynlTabDestination.LIBRARY -> VynlRoute.Library
    }
    navigate(route) {
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}
