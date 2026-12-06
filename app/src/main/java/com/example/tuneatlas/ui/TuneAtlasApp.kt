package com.example.tuneatlas.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.automirrored.outlined.FactCheck
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.tuneatlas.domain.util.LocaleHelper
import com.example.tuneatlas.ui.components.MiniPlayerBar
import com.example.tuneatlas.ui.components.NowPlayingOverlay
import com.example.tuneatlas.ui.screens.HealthAndToolsScreen
import com.example.tuneatlas.ui.screens.HistoryScreen
import com.example.tuneatlas.ui.screens.LibraryScreen
import com.example.tuneatlas.ui.screens.ReviewCenterScreen
import com.example.tuneatlas.ui.screens.SettingsScreen
import com.example.tuneatlas.ui.screens.TrackDetailEditorScreen
import com.example.tuneatlas.ui.viewmodel.TuneAtlasViewModel
import com.example.tuneatlas.ui.viewmodel.UiMessage
import com.example.ui.theme.TuneAtlasTheme
import kotlinx.coroutines.launch

enum class TuneAtlasRoute(
    val route: String,
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    LIBRARY("library", R.string.nav_library, Icons.Filled.LibraryMusic, Icons.Outlined.LibraryMusic),
    TOOLS("tools", R.string.nav_tools, Icons.Filled.HealthAndSafety, Icons.Outlined.HealthAndSafety),
    REVIEW("review", R.string.nav_review, Icons.AutoMirrored.Filled.FactCheck, Icons.AutoMirrored.Outlined.FactCheck),
    HISTORY("history", R.string.nav_history, Icons.Filled.History, Icons.Outlined.History),
    SETTINGS("settings", R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings)
}

@Composable
fun TuneAtlasApp(viewModel: TuneAtlasViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val filteredTracks by viewModel.filteredTracks.collectAsStateWithLifecycle()
    val allTracks by viewModel.allTracks.collectAsStateWithLifecycle()
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val artists by viewModel.artists.collectAsStateWithLifecycle()
    val safFolders by viewModel.safFolders.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val scanState by viewModel.scanState.collectAsStateWithLifecycle()
    val averageHealthScore by viewModel.averageHealthScore.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedFormat by viewModel.selectedFormatFilter.collectAsStateWithLifecycle()
    val sortOrder by viewModel.sortOrder.collectAsStateWithLifecycle()
    val librarySubTab by viewModel.librarySubTab.collectAsStateWithLifecycle()
    val favoritesOnly by viewModel.favoritesOnly.collectAsStateWithLifecycle()
    val tracksWithIssues by viewModel.tracksWithIssues.collectAsStateWithLifecycle()
    val duplicateGroups by viewModel.duplicateGroups.collectAsStateWithLifecycle()
    val reviewSuggestions by viewModel.reviewSuggestions.collectAsStateWithLifecycle()
    val pendingReviewCount by viewModel.pendingReviewCount.collectAsStateWithLifecycle()
    val historySnapshots by viewModel.historySnapshots.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val organizePreviews by viewModel.organizePreviews.collectAsStateWithLifecycle()
    val exportedJsonText by viewModel.exportedJsonText.collectAsStateWithLifecycle()
    val busyTrackLookupId by viewModel.busyTrackLookupId.collectAsStateWithLifecycle()
    val hasAcoustIdKey by viewModel.hasAcoustIdKey.collectAsStateWithLifecycle()
    val acoustIdKeyHint by viewModel.acoustIdKeyHint.collectAsStateWithLifecycle()

    val baseContext = LocalContext.current
    val localizedEnv = remember(baseContext, settings.languageMode) {
        LocaleHelper.resolveEnvironment(baseContext, settings.languageMode)
    }
    val resolvedDirection = if (localizedEnv.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val usePersianTypography = localizedEnv.languageTag == "fa" || localizedEnv.isRtl

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: TuneAtlasRoute.LIBRARY.route

    var isPlayerExpanded by remember { mutableStateOf(false) }
    var editingTrackId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(localizedEnv) {
        viewModel.snackbarEvents.collect { msg ->
            val resolvedText = when (msg) {
                is UiMessage.Resource -> if (msg.args.isEmpty()) {
                    localizedEnv.context.getString(msg.resId)
                } else {
                    localizedEnv.context.getString(msg.resId, *msg.args.toTypedArray())
                }
                is UiMessage.Text -> msg.text
            }
            snackbarHostState.showSnackbar(resolvedText)
        }
    }

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.scanLibrary(includeMediaStore = true)
        } else {
            coroutineScope.launch {
                snackbarHostState.showSnackbar(localizedEnv.context.getString(R.string.msg_permission_denied))
            }
        }
    }

    val safFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri: Uri? ->
        if (treeUri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching {
                baseContext.contentResolver.takePersistableUriPermission(treeUri, flags)
            }.onFailure {
                runCatching {
                    baseContext.contentResolver.takePersistableUriPermission(
                        treeUri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            viewModel.addSafFolder(treeUri)
        }
    }

    val triggerScanWithPermissionCheck = {
        val granted = ContextCompat.checkSelfPermission(baseContext, audioPermission) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.scanLibrary(includeMediaStore = true)
        } else {
            audioPermissionLauncher.launch(audioPermission)
        }
    }

    TuneAtlasTheme(
        themeMode = settings.themeMode,
        usePersianTypography = usePersianTypography
    ) {
        CompositionLocalProvider(
            LocalContext provides localizedEnv.context,
            LocalConfiguration provides localizedEnv.configuration,
            LocalLayoutDirection provides resolvedDirection
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 700.dp

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        if (!useNavigationRail && editingTrackId == null && !isPlayerExpanded) {
                            Column {
                                MiniPlayerBar(
                                    playbackState = playbackState,
                                    onTogglePlayPause = viewModel::togglePlayPause,
                                    onSkipNext = viewModel::skipNext,
                                    onExpandPlayer = { isPlayerExpanded = true }
                                )
                                NavigationBar {
                                    TuneAtlasRoute.entries.forEach { dest ->
                                        val selected = currentRoute == dest.route
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = {
                                                navController.navigate(dest.route) {
                                                    popUpTo(TuneAtlasRoute.LIBRARY.route) { saveState = true }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            },
                                            icon = {
                                                RouteIconWithBadge(
                                                    dest = dest,
                                                    selected = selected,
                                                    pendingReviewCount = pendingReviewCount
                                                )
                                            },
                                            label = { Text(stringResource(dest.labelRes), maxLines = 1) },
                                            modifier = Modifier.testTag("nav_${dest.route}")
                                        )
                                    }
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
                            NavigationRail(modifier = Modifier.fillMaxHeight()) {
                                TuneAtlasRoute.entries.forEach { dest ->
                                    val selected = currentRoute == dest.route
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = {
                                            navController.navigate(dest.route) {
                                                popUpTo(TuneAtlasRoute.LIBRARY.route) { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        icon = {
                                            RouteIconWithBadge(
                                                dest = dest,
                                                selected = selected,
                                                pendingReviewCount = pendingReviewCount
                                            )
                                        },
                                        label = { Text(stringResource(dest.labelRes)) }
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            NavHost(
                                navController = navController,
                                startDestination = TuneAtlasRoute.LIBRARY.route
                            ) {
                                composable(TuneAtlasRoute.LIBRARY.route) {
                                    LibraryScreen(
                                        tracks = filteredTracks,
                                        albums = albums,
                                        artists = artists,
                                        safFolders = safFolders,
                                        playlists = playlists,
                                        scanState = scanState,
                                        averageHealthScore = averageHealthScore,
                                        searchQuery = searchQuery,
                                        selectedFormat = selectedFormat,
                                        sortOrder = sortOrder,
                                        subTab = librarySubTab,
                                        favoritesOnly = favoritesOnly,
                                        currentPlayingTrackId = playbackState.currentTrack?.id,
                                        onSearchChange = viewModel::setSearchQuery,
                                        onSelectFormat = viewModel::setSelectedFormat,
                                        onSelectSortOrder = viewModel::setSortOrder,
                                        onSelectSubTab = viewModel::setLibrarySubTab,
                                        onToggleFavoritesOnly = viewModel::toggleFavoritesFilter,
                                        onScanDevice = triggerScanWithPermissionCheck,
                                        onPickSafFolder = { safFolderLauncher.launch(null) },
                                        onRemoveSafFolder = viewModel::removeSafFolder,
                                        onPlayTrack = viewModel::playTrack,
                                        onToggleFavorite = viewModel::toggleFavorite,
                                        onOpenTrackEditor = { id -> editingTrackId = id },
                                        onCreatePlaylist = viewModel::createPlaylist,
                                        onAddTrackToPlaylist = viewModel::addTrackToPlaylist
                                    )
                                }

                                composable(TuneAtlasRoute.TOOLS.route) {
                                    HealthAndToolsScreen(
                                        allTracks = allTracks,
                                        tracksWithIssues = tracksWithIssues,
                                        duplicateGroups = duplicateGroups,
                                        averageHealthScore = averageHealthScore,
                                        organizeTemplate = settings.organizeTemplate,
                                        organizePreviews = organizePreviews,
                                        busyTrackLookupId = busyTrackLookupId,
                                        exportedJsonText = exportedJsonText,
                                        onLookupTrack = viewModel::lookupTrackMetadata,
                                        onOpenEditor = { id -> editingTrackId = id },
                                        onQuarantineDuplicate = viewModel::quarantineDuplicate,
                                        onUpdateOrganizeTemplate = viewModel::setOrganizeTemplate,
                                        onPreviewOrganize = viewModel::previewOrganizePlan,
                                        onExecuteOrganize = viewModel::executeOrganizePlan,
                                        onExportJson = viewModel::exportJsonForLlm,
                                        onDismissExportedJson = viewModel::dismissExportedJson,
                                        onImportJsonPatches = viewModel::importJsonToReviewCenter
                                    )
                                }

                                composable(TuneAtlasRoute.REVIEW.route) {
                                    ReviewCenterScreen(
                                        suggestions = reviewSuggestions,
                                        onApproveAndApply = viewModel::approveAndApplySuggestion,
                                        onReject = viewModel::rejectSuggestion,
                                        onClearRejected = viewModel::clearRejectedSuggestions
                                    )
                                }

                                composable(TuneAtlasRoute.HISTORY.route) {
                                    HistoryScreen(
                                        snapshots = historySnapshots,
                                        backupSizeLabel = viewModel.getBackupStorageSizeLabel(),
                                        onUndoSnapshot = viewModel::undoSnapshot,
                                        onClearBackups = viewModel::clearBackupFiles
                                    )
                                }

                                composable(TuneAtlasRoute.SETTINGS.route) {
                                    SettingsScreen(
                                        settings = settings,
                                        hasAcoustIdKey = hasAcoustIdKey,
                                        acoustIdKeyHint = acoustIdKeyHint,
                                        onSetThemeMode = viewModel::setThemeMode,
                                        onSetLanguageMode = viewModel::setLanguageMode,
                                        onSetPrioritizeDbs = viewModel::setPrioritizeMusicDbs,
                                        onSetAutoLyrics = viewModel::setAutoFetchLyrics,
                                        onSetAutoArtwork = viewModel::setAutoFetchArtwork,
                                        onSelectActiveAiProvider = viewModel::setActiveAiProvider,
                                        onSaveAiProvider = viewModel::saveAiProvider,
                                        onClearProviderKey = viewModel::clearProviderKey,
                                        onDeleteAiProvider = viewModel::deleteAiProvider,
                                        onSaveAcoustIdKey = viewModel::saveAcoustIdKey,
                                        onClearAcoustIdKey = viewModel::clearAcoustIdKey
                                    )
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = isPlayerExpanded && playbackState.currentTrack != null,
                    enter = slideInVertically { it },
                    exit = slideOutVertically { it }
                ) {
                    BackHandler(enabled = isPlayerExpanded) { isPlayerExpanded = false }
                    NowPlayingOverlay(
                        playbackState = playbackState,
                        onDismiss = { isPlayerExpanded = false },
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onSeek = viewModel::seekTo,
                        onNext = viewModel::skipNext,
                        onPrevious = viewModel::skipPrevious,
                        onToggleShuffle = viewModel::toggleShuffle,
                        onCycleRepeat = viewModel::cycleRepeatMode,
                        onChangeSpeed = viewModel::setPlaybackSpeed,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onOpenEditor = { id ->
                            isPlayerExpanded = false
                            editingTrackId = id
                        },
                        onSelectQueueTrack = { qTrack ->
                            viewModel.playTrack(qTrack, playbackState.queue)
                        }
                    )
                }

                val trackBeingEdited = editingTrackId?.let { id ->
                    allTracks.firstOrNull { it.id == id }
                }
                AnimatedVisibility(
                    visible = trackBeingEdited != null,
                    enter = slideInVertically { it },
                    exit = slideOutVertically { it }
                ) {
                    if (trackBeingEdited != null) {
                        BackHandler(enabled = true) { editingTrackId = null }
                        TrackDetailEditorScreen(
                            track = trackBeingEdited,
                            isLookupBusy = busyTrackLookupId == trackBeingEdited.id,
                            onBack = { editingTrackId = null },
                            onSaveTags = { id, req ->
                                viewModel.saveTrackTags(id, req) { editingTrackId = null }
                            },
                            onRenameFile = viewModel::renameTrackFile,
                            onLookupMetadata = viewModel::lookupTrackMetadata
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RouteIconWithBadge(
    dest: TuneAtlasRoute,
    selected: Boolean,
    pendingReviewCount: Int
) {
    val label = stringResource(dest.labelRes)
    val icon = if (selected) dest.selectedIcon else dest.unselectedIcon
    if (dest == TuneAtlasRoute.REVIEW && pendingReviewCount > 0) {
        BadgedBox(
            badge = {
                Badge(containerColor = MaterialTheme.colorScheme.primary) {
                    Text(pendingReviewCount.coerceAtMost(99).toString())
                }
            }
        ) {
            Icon(icon, contentDescription = label)
        }
    } else {
        Icon(icon, contentDescription = label)
    }
}
