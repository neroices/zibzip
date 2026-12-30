package dev.neroices.zibzip.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.pm.PackageManager
import android.os.Build
import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import dev.neroices.zibzip.R
import dev.neroices.zibzip.ZibZipApp
import dev.neroices.zibzip.ui.components.FloatingFabSize
import dev.neroices.zibzip.data.AppLogger
import dev.neroices.zibzip.data.CrashReportManager
import dev.neroices.zibzip.data.OpResult
import dev.neroices.zibzip.data.withToggledPinnedShortcut
import dev.neroices.zibzip.domain.FileItem
import dev.neroices.zibzip.domain.FilePickRequest
import dev.neroices.zibzip.zibZipApp
import dev.neroices.zibzip.ui.archive.ArchiveViewerScreen
import dev.neroices.zibzip.ui.archive.ArchivesViewModel
import dev.neroices.zibzip.ui.audio.AudioMiniPlayer
import dev.neroices.zibzip.ui.audio.MiniPlayerDock
import dev.neroices.zibzip.ui.library.LibraryScreen
import dev.neroices.zibzip.ui.library.LibrarySelectionBar
import dev.neroices.zibzip.ui.library.LibraryViewModel
import dev.neroices.zibzip.ui.archive.ViewerDialog
import dev.neroices.zibzip.ui.components.AppScreen
import dev.neroices.zibzip.ui.components.ArchiveSelectionBar
import dev.neroices.zibzip.ui.components.BlurConfig
import dev.neroices.zibzip.ui.components.CrashReportDialog
import dev.neroices.zibzip.ui.components.FloatingBlurSurface
import dev.neroices.zibzip.ui.components.FloatingBottomBarMode
import dev.neroices.zibzip.ui.components.FloatingPillTransition
import dev.neroices.zibzip.ui.components.resolveBottomBarMode
import dev.neroices.zibzip.ui.components.LocalBlur
import dev.neroices.zibzip.ui.components.LoadingState
import dev.neroices.zibzip.ui.components.PasteBar
import dev.neroices.zibzip.ui.components.PickFilesBar
import dev.neroices.zibzip.ui.components.UpdateBottomSheet
import dev.neroices.zibzip.ui.fileops.FileOperationProgressHost
import dev.neroices.zibzip.ui.files.FileDialog
import dev.neroices.zibzip.ui.files.FileDetailsScreen
import dev.neroices.zibzip.ui.files.FilesScreen
import dev.neroices.zibzip.ui.files.FilesSelectionBar
import dev.neroices.zibzip.ui.files.FilesViewModel
import dev.neroices.zibzip.ui.files.FilesWorkspaceActionBar
import dev.neroices.zibzip.ui.files.TrashScreen
import dev.neroices.zibzip.ui.files.openFileItem
import dev.neroices.zibzip.ui.files.resolveActiveVolumePath
import dev.neroices.zibzip.ui.editor.TextEditorArgs
import dev.neroices.zibzip.ui.editor.TextEditorScreen
import dev.neroices.zibzip.ui.image.ImageViewerArgs
import dev.neroices.zibzip.ui.image.ImageViewerScreen
import dev.neroices.zibzip.ui.pdf.PdfViewerArgs
import dev.neroices.zibzip.ui.pdf.PdfViewerScreen
import dev.neroices.zibzip.ui.video.VideoPlayerArgs
import dev.neroices.zibzip.ui.video.VideoPlayerScreen
import dev.neroices.zibzip.ui.settings.SettingsScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Root composable: permission gate, the files workspace, secondary destinations (library,
 * settings), the archive viewer overlay and the floating chrome.
 */
@Composable
fun ZibZipRoot(
    pickRequest: FilePickRequest? = null,
    onPicked: (List<String>) -> Unit = {},
    onCancelPick: () -> Unit = {},
) {
    val context = LocalContext.current
    val app = context.zibZipApp
    val filesVm: FilesViewModel = viewModel()
    val archivesVm: ArchivesViewModel = viewModel()
    val libraryVm: LibraryViewModel = viewModel()

    val filesUi by filesVm.ui.collectAsStateWithLifecycle()
    val viewerState by archivesVm.viewer.collectAsStateWithLifecycle()
    val libraryUi by libraryVm.ui.collectAsStateWithLifecycle()
    val runningTasks by app.runner.tasks.collectAsStateWithLifecycle()
    val clipboardState by filesVm.clipboard.collectAsStateWithLifecycle()
    val settings by app.settings.settings.collectAsStateWithLifecycle()
    val importing by app.importing.collectAsStateWithLifecycle()
    val incomingFile by app.incoming.collectAsStateWithLifecycle()
    val isAudioActive by remember(app.audioPlayer) {
        app.audioPlayer.state.map { it != null }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = false)

    var miniPlayerDock by rememberSaveable { mutableStateOf(MiniPlayerDock.Expanded) }
    LaunchedEffect(isAudioActive) {
        if (!isAudioActive) miniPlayerDock = MiniPlayerDock.Expanded
    }

    val density = LocalDensity.current
    var floatingChromeHeightPx by remember { mutableIntStateOf(0) }
    var navBaseHeightPx by remember { mutableIntStateOf(0) }
    var expandedAudioHeightPx by remember { mutableIntStateOf(0) }

    var screen by rememberSaveable { mutableStateOf(AppScreen.Files) }
    var trashReturnScreen by rememberSaveable { mutableStateOf(AppScreen.Files) }
    val viewer = viewerState
    val clipboard = clipboardState
    val barMode = if (pickRequest != null) {
        if (filesUi.selection.isNotEmpty()) FloatingBottomBarMode.FilesSelection else FloatingBottomBarMode.Hidden
    } else {
        resolveBottomBarMode(
            screen = screen,
            filesAtFolder = filesUi.path != null,
            filesSearchOpen = filesUi.searchOpen,
            filesHasSelection = filesUi.selection.isNotEmpty(),
            libraryHasSelection = libraryUi.selection.isNotEmpty(),
        )
    }
    var lastVisibleBarMode by remember { mutableStateOf(FloatingBottomBarMode.FilesActions) }
    if (barMode != FloatingBottomBarMode.Hidden) {
        lastVisibleBarMode = barMode
    }
    val hasBottomBar = filesUi.hasAccess && viewer == null && (
        (screen == AppScreen.Files && clipboard != null && pickRequest == null) ||
            barMode != FloatingBottomBarMode.Hidden
        )

    val isExpandedAudioVisible = isAudioActive && miniPlayerDock == MiniPlayerDock.Expanded
    val navBaseHeight = when {
        !hasBottomBar -> 0.dp
        navBaseHeightPx > 0 -> with(density) { navBaseHeightPx.toDp() }
        else -> 60.dp
    }
    val expandedAudioExtra = if (expandedAudioHeightPx > 0) {
        with(density) { expandedAudioHeightPx.toDp() } + 12.dp
    } else {
        130.dp
    }
    val audioSlotHeightTarget = when {
        isExpandedAudioVisible -> (expandedAudioExtra - 12.dp).coerceAtLeast(0.dp)
        isAudioActive -> FloatingFabSize
        else -> 0.dp
    }
    val audioColumnSpacerHeight by animateDpAsState(
        targetValue = audioSlotHeightTarget,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "audioColumnSpacerHeight",
    )
    val navFabAnchor = navBaseHeight + 18.dp
    val navBarBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val fallbackChromeHeight = (if (hasBottomBar) 80.dp else 0.dp) +
        (if (isExpandedAudioVisible) expandedAudioExtra else 0.dp)
    val effectiveChromeHeight = if (floatingChromeHeightPx > 0) with(density) { floatingChromeHeightPx.toDp() } else fallbackChromeHeight
    val targetClearance = effectiveChromeHeight + navBarBottomInset + 24.dp
    val bottomClearance by animateDpAsState(
        targetValue = targetClearance,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "floatingBarClearance",
    )
    val navFabAnchorBottom by animateDpAsState(
        targetValue = navFabAnchor,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "navFabAnchorBottom",
    )

    val shouldKeepScreenOn = runningTasks.any { it.keepScreenOn }
    val view = LocalView.current
    DisposableEffect(shouldKeepScreenOn) {
        view.keepScreenOn = shouldKeepScreenOn
        val window = (context as? Activity)?.window
        if (shouldKeepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            view.keepScreenOn = false
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    var imageViewerArgs by remember { mutableStateOf<ImageViewerArgs?>(null) }
    var videoPlayerArgs by remember { mutableStateOf<VideoPlayerArgs?>(null) }
    var textEditorArgs by remember { mutableStateOf<TextEditorArgs?>(null) }
    var pdfViewerArgs by remember { mutableStateOf<PdfViewerArgs?>(null) }
    var fileDetailsPath by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(pickRequest) {
        if (pickRequest != null) {
            screen = AppScreen.Files
            filesVm.closeSearch()
            filesVm.clearSelection()
            imageViewerArgs = null
            videoPlayerArgs = null
            textEditorArgs = null
            pdfViewerArgs = null
            fileDetailsPath = null
            archivesVm.closeViewer()
        }
    }
    var pendingCrashReport by remember { mutableStateOf<String?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()

    val saveCrashLog = rememberCrashLogSaver(pendingCrashReport) { pendingCrashReport = null }

    val openFileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(app::openIncoming)
    }
    val photoPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(app::openIncoming)
    }
    val launchOpenFile = { openFileLauncher.launch(arrayOf("*/*")) }
    val launchPhotoPicker = {
        photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    IncomingFileDispatcher(
        archivesVm = archivesVm,
        onOpenImage = { images, index -> imageViewerArgs = ImageViewerArgs(images, index) },
        onOpenVideo = { path -> videoPlayerArgs = VideoPlayerArgs(path) },
        onOpenText = { path -> textEditorArgs = TextEditorArgs(path, isReadOnly = true) },
        onOpenPdf = { path -> pdfViewerArgs = PdfViewerArgs(path) },
        onShowDetails = { path -> fileDetailsPath = path },
    )

    LaunchedEffect(Unit) {
        pendingCrashReport = CrashReportManager.getPendingCrashReport(context)
        if (settings.autoCheckUpdates) {
            delay(1500L)
            app.updater.checkForUpdates(silent = true)
        }
    }

    // Back from the system "All files access" page (or any other app) lands here.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { filesVm.onResume() }
    LaunchedEffect(screen) {
        AppLogger.log("Screen -> ${screen.name}")
    }

    LaunchedEffect(screen, filesUi.hasAccess) {
        libraryVm.setActive(screen == AppScreen.Library && filesUi.hasAccess)
    }

    // User-facing messages: one-shot toasts and the outcome of every long operation.
    RootMessages(app, snackbar, scope)

    // Ask for notification permission (Android 13+) the first time an operation runs, so its
    // progress can show while the app is in the background. Declining is fine: the work still runs.
    var askedNotifications by rememberSaveable { mutableStateOf(false) }
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(runningTasks.isNotEmpty()) {
        if (runningTasks.isNotEmpty() && !askedNotifications && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            askedNotifications = true
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            if (!granted) notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    var lastBackPressTime by remember { mutableLongStateOf(0L) }

    val openScreen: (AppScreen) -> Unit = { next ->
        if (next != screen) libraryVm.onTabExit()
        screen = next
    }
    val openTrash: () -> Unit = {
        if (screen != AppScreen.Trash) {
            trashReturnScreen = if (screen == AppScreen.Library) AppScreen.Library else AppScreen.Files
        }
        openScreen(AppScreen.Trash)
    }

    BackHandler(
        enabled = true,
    ) {
        when {
            fileDetailsPath != null -> fileDetailsPath = null
            videoPlayerArgs != null -> videoPlayerArgs = null
            pdfViewerArgs != null -> pdfViewerArgs = null
            textEditorArgs != null -> textEditorArgs = null
            imageViewerArgs != null -> imageViewerArgs = null
            viewer != null -> archivesVm.back()
            pickRequest != null -> when {
                filesUi.selection.isNotEmpty() -> filesVm.clearSelection()
                filesUi.searchOpen -> filesVm.closeSearch()
                !filesUi.atRoot -> filesVm.back()
                else -> onCancelPick()
            }
            screen == AppScreen.Library && libraryVm.handleBack() -> Unit
            screen == AppScreen.Trash -> openScreen(trashReturnScreen)
            screen != AppScreen.Files -> openScreen(AppScreen.Files)
            filesUi.selection.isNotEmpty() -> filesVm.clearSelection()
            filesUi.searchOpen -> filesVm.closeSearch()
            !filesUi.atRoot -> filesVm.back()
            else -> {
                val now = System.currentTimeMillis()
                if (now - lastBackPressTime < 2000L) {
                    (context as? androidx.activity.ComponentActivity)?.finish()
                } else {
                    lastBackPressTime = now
                    scope.launch { snackbar.showSnackbar(resources.getString(R.string.press_back_to_exit)) }
                }
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        val hazeState = rememberHazeState()

        CompositionLocalProvider(
            dev.neroices.zibzip.ui.files.LocalFloatingBarClearance provides bottomClearance,
            LocalBlur provides BlurConfig(
                enabled = settings.blur,
                hazeState = hazeState,
            ),
        ) {
            Box(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .hazeSource(hazeState)
                        .background(MaterialTheme.colorScheme.surface)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
                ) {
                    AnimatedContent(
                        targetState = screen,
                        transitionSpec = { rootScreenTransition() },
                        label = "root_screen_navigation",
                        modifier = Modifier.fillMaxSize(),
                    ) { targetScreen ->
                        when (targetScreen) {
                            AppScreen.Files -> when {
                                !filesUi.hasAccess && (importing || incomingFile != null) ->
                                    LoadingState(Modifier.fillMaxSize())
                                !filesUi.hasAccess -> PermissionScreen(
                                    onOpenFile = launchOpenFile,
                                    onPickPhoto = launchPhotoPicker,
                                    showImportActions = pickRequest == null,
                                    onCancel = if (pickRequest != null) onCancelPick else null,
                                )
                                else -> FilesScreen(
                                    vm = filesVm,
                                    onOpenArchive = archivesVm::openArchive,
                                    onShowDetails = { fileDetailsPath = it },
                                    onOpenImage = { imgs, idx -> imageViewerArgs = ImageViewerArgs(imgs, idx) },
                                    onOpenVideo = { path -> videoPlayerArgs = VideoPlayerArgs(path) },
                                    onOpenText = { path, isReadOnly -> textEditorArgs = TextEditorArgs(path, isReadOnly) },
                                    onOpenPdf = { path -> pdfViewerArgs = PdfViewerArgs(path) },
                                    onOpenLibrary = { openScreen(AppScreen.Library) },
                                    onOpenTrash = openTrash,
                                    onOpenSettings = { openScreen(AppScreen.Settings) },
                                    pickRequest = pickRequest,
                                    onPick = onPicked,
                                    onCancelPick = onCancelPick,
                                )
                            }

                            AppScreen.Library -> LibraryScreen(
                                vm = libraryVm,
                                settings = settings,
                                onOpenArchive = archivesVm::openArchive,
                                onShowDetails = { fileDetailsPath = it },
                                onOpenImage = { imgs, idx -> imageViewerArgs = ImageViewerArgs(imgs, idx) },
                                onOpenVideo = { path -> videoPlayerArgs = VideoPlayerArgs(path) },
                                onOpenText = { path, isReadOnly -> textEditorArgs = TextEditorArgs(path, isReadOnly) },
                                onOpenPdf = { path -> pdfViewerArgs = PdfViewerArgs(path) },
                                volumes = filesUi.volumes,
                                activeVolumePath = remember(filesUi.path, filesUi.volumes) {
                                    resolveActiveVolumePath(filesUi.path, filesUi.volumes)
                                },
                                onOpenFolder = { path ->
                                    filesVm.open(path)
                                    openScreen(AppScreen.Files)
                                },
                                onOpenTrash = openTrash,
                                onTogglePin = { path -> app.settings.update { it.withToggledPinnedShortcut(path) } },
                                onRefreshStorage = filesVm::refreshVolumes,
                                onBack = { openScreen(AppScreen.Files) },
                            )

                            AppScreen.Trash -> TrashScreen(
                                vm = filesVm,
                                onBack = { openScreen(trashReturnScreen) },
                            )

                            AppScreen.Settings -> SettingsScreen(
                                settings = settings,
                                onUpdate = { transform -> app.settings.update(transform) },
                                onBack = { openScreen(AppScreen.Files) },
                            )
                        }
                    }
                    AnimatedOverlay(
                        value = viewer,
                        enter = slideInHorizontally(
                            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                        ) { width -> width / 6 } + fadeIn(tween(180, easing = FastOutSlowInEasing)),
                        exit = slideOutHorizontally(
                            animationSpec = tween(durationMillis = 170, easing = FastOutSlowInEasing),
                        ) { width -> width / 6 } + fadeOut(tween(140, easing = FastOutSlowInEasing)),
                    ) { activeViewer ->
                        ArchiveViewerScreen(
                            vm = archivesVm,
                            state = activeViewer,
                            onOpenImage = { path -> imageViewerArgs = ImageViewerArgs(listOf(path), 0) },
                            onOpenVideo = { path -> videoPlayerArgs = VideoPlayerArgs(path) },
                            onOpenText = { path -> textEditorArgs = TextEditorArgs(path, isReadOnly = true) },
                            onOpenPdf = { path -> pdfViewerArgs = PdfViewerArgs(path) },
                        )
                    }
                }

                if (imageViewerArgs == null && videoPlayerArgs == null && textEditorArgs == null && pdfViewerArgs == null && fileDetailsPath == null) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                            .widthIn(max = 420.dp)
                            .onSizeChanged { floatingChromeHeightPx = it.height },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
                    ) {
                        BlurredSnackbarHost(snackbar)
                        if (audioColumnSpacerHeight > 0.dp) {
                            Spacer(modifier = Modifier.height(audioColumnSpacerHeight))
                        }
                        Column(
                            modifier = Modifier.onSizeChanged { navBaseHeightPx = it.height },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
                        ) {
                            val activeClipboard = if (filesUi.hasAccess && viewer == null && screen == AppScreen.Files && pickRequest == null) {
                                clipboard
                            } else {
                                null
                            }
                            AnimatedOverlay(
                                value = activeClipboard,
                                enter = slideInVertically(
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow,
                                    ),
                                ) { height -> height / 2 } + fadeIn(
                                    animationSpec = tween(durationMillis = 180),
                                ) + scaleIn(
                                    initialScale = 0.94f,
                                    animationSpec = tween(durationMillis = 180),
                                ),
                                exit = slideOutVertically(
                                    animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
                                ) { height -> height / 2 } + fadeOut(
                                    animationSpec = tween(durationMillis = 120),
                                ) + scaleOut(
                                    targetScale = 0.94f,
                                    animationSpec = tween(durationMillis = 120),
                                ),
                            ) { clip ->
                                PasteBar(
                                    count = clip.paths.size,
                                    cut = clip.cut,
                                    onPaste = filesVm::paste,
                                    onCancel = filesVm::cancelClipboard,
                                )
                            }
                            if (viewer != null) {
                                AnimatedVisibility(
                                    visible = viewer.selection.isNotEmpty() && !viewer.isExternal,
                                    enter = slideInVertically(
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow,
                                        ),
                                    ) { height -> height / 2 } + fadeIn(
                                        animationSpec = tween(durationMillis = 180),
                                    ) + scaleIn(
                                        initialScale = 0.94f,
                                        animationSpec = tween(durationMillis = 180),
                                    ),
                                    exit = slideOutVertically(
                                        animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
                                    ) { height -> height / 2 } + fadeOut(
                                        animationSpec = tween(durationMillis = 120),
                                    ) + scaleOut(
                                        targetScale = 0.94f,
                                        animationSpec = tween(durationMillis = 120),
                                    ),
                                ) {
                                    ArchiveSelectionBar(
                                        onExtract = { archivesVm.showDialog(ViewerDialog.Extract(selectionOnly = true)) },
                                        onClear = archivesVm::clearSelection,
                                    )
                                }
                            } else {
                                RootFloatingBar(
                                    visible = filesUi.hasAccess && barMode != FloatingBottomBarMode.Hidden,
                                    targetState = lastVisibleBarMode,
                                    filesVm = filesVm,
                                    libraryVm = libraryVm,
                                    selection = filesUi.selection,
                                    pickRequest = pickRequest,
                                    onPicked = onPicked,
                                    onOpenFile = launchOpenFile,
                                    onPickPhoto = launchPhotoPicker,
                                    onOpenLocation = { parentPath ->
                                        filesVm.open(parentPath)
                                        openScreen(AppScreen.Files)
                                    },
                                )
                            }
                        }
                    }

                    RootAudioMiniPlayer(
                        controller = app.audioPlayer,
                        dock = miniPlayerDock,
                        navBaseHeight = navBaseHeight,
                        navFabAnchorBottom = navFabAnchorBottom,
                        onDockChange = { miniPlayerDock = it },
                        onMeasuredHeightPx = { expandedAudioHeightPx = it },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
        }

        FileOperationProgressHost(
            app = app,
            priority = -1,
        )

        RootViewerOverlays(
            imageViewerArgs = imageViewerArgs,
            textEditorArgs = textEditorArgs,
            videoPlayerArgs = videoPlayerArgs,
            pdfViewerArgs = pdfViewerArgs,
            fileDetailsPath = fileDetailsPath,
            onCloseImage = { imageViewerArgs = null },
            onOpenImage = { path -> imageViewerArgs = ImageViewerArgs(listOf(path), 0) },
            onCloseText = { textEditorArgs = null },
            onCloseVideo = { videoPlayerArgs = null },
            onClosePdf = { pdfViewerArgs = null },
            onCloseDetails = { fileDetailsPath = null },
        )

        pendingCrashReport?.let { report ->
            PendingCrashReportDialog(
                report = report,
                onSaveToFile = saveCrashLog,
                onClear = {
                    CrashReportManager.clearPendingCrashReport(context)
                    pendingCrashReport = null
                },
            )
        }

        UpdatePromptHost(
            app = app,
            suppressed = pendingCrashReport != null,
        )
    }
}

@Composable
private fun RootViewerOverlays(
    imageViewerArgs: ImageViewerArgs?,
    textEditorArgs: TextEditorArgs?,
    videoPlayerArgs: VideoPlayerArgs?,
    pdfViewerArgs: PdfViewerArgs?,
    fileDetailsPath: String?,
    onCloseImage: () -> Unit,
    onOpenImage: (String) -> Unit,
    onCloseText: () -> Unit,
    onCloseVideo: () -> Unit,
    onClosePdf: () -> Unit,
    onCloseDetails: () -> Unit,
) {
    val mediaEnter = fadeIn(tween(180, easing = FastOutSlowInEasing)) + scaleIn(
        initialScale = 0.96f,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
    )
    val mediaExit = fadeOut(tween(150, easing = FastOutSlowInEasing)) + scaleOut(
        targetScale = 0.96f,
        animationSpec = tween(150, easing = FastOutSlowInEasing),
    )
    val pageEnter = slideInHorizontally(
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
    ) { width -> width / 6 } + fadeIn(tween(180, easing = FastOutSlowInEasing))
    val pageExit = slideOutHorizontally(
        animationSpec = tween(durationMillis = 170, easing = FastOutSlowInEasing),
    ) { width -> width / 6 } + fadeOut(tween(140, easing = FastOutSlowInEasing))

    AnimatedOverlay(value = imageViewerArgs, enter = mediaEnter, exit = mediaExit) { args ->
        key(args) {
            ImageViewerScreen(
                images = args.images,
                initialIndex = args.initialIndex,
                onClose = onCloseImage,
                onOpenImage = onOpenImage,
            )
        }
    }

    AnimatedOverlay(value = textEditorArgs, enter = pageEnter, exit = pageExit) { args ->
        Box(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
        ) {
            TextEditorScreen(
                path = args.path,
                isReadOnly = args.isReadOnly,
                onClose = onCloseText,
            )
        }
    }

    AnimatedOverlay(value = videoPlayerArgs, enter = mediaEnter, exit = mediaExit) { args ->
        VideoPlayerScreen(
            path = args.path,
            onClose = onCloseVideo,
        )
    }

    AnimatedOverlay(value = pdfViewerArgs, enter = pageEnter, exit = pageExit) { args ->
        Box(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
        ) {
            PdfViewerScreen(
                path = args.path,
                onClose = onClosePdf,
            )
        }
    }

    AnimatedOverlay(value = fileDetailsPath, enter = pageEnter, exit = pageExit) { path ->
        Box(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
        ) {
            FileDetailsScreen(
                path = path,
                onClose = onCloseDetails,
            )
        }
    }
}

@Composable
private fun <T : Any> AnimatedOverlay(
    value: T?,
    enter: EnterTransition,
    exit: ExitTransition,
    content: @Composable (T) -> Unit,
) {
    var cached by remember { mutableStateOf(value) }
    if (value != null) {
        cached = value
    }
    AnimatedVisibility(
        visible = value != null,
        enter = enter,
        exit = exit,
    ) {
        cached?.let { content(it) }
    }
}

@Composable
private fun BlurredSnackbarHost(snackbar: SnackbarHostState) {
    SnackbarHost(
        hostState = snackbar,
        modifier = Modifier.widthIn(max = 352.dp).fillMaxWidth(),
    ) { data ->
        FloatingBlurSurface(
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth(),
            tonalElevation = 3.dp,
            shadowElevation = 6.dp,
            translucent = true,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 20.dp,
                        end = if (data.visuals.actionLabel != null) 8.dp else 20.dp,
                        top = 10.dp,
                        bottom = 10.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = data.visuals.message,
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 6.dp),
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.bodyMedium,
                )
                data.visuals.actionLabel?.let { label ->
                    TextButton(onClick = { data.performAction() }) {
                        Text(
                            text = label,
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RootMessages(
    app: ZibZipApp,
    snackbar: SnackbarHostState,
    scope: CoroutineScope,
) {
    val resources = LocalResources.current
    LaunchedEffect(Unit) {
        app.messages.collect { message -> scope.launch { snackbar.showSnackbar(message) } }
    }
    LaunchedEffect(Unit) {
        app.runner.results.collect { result ->
            val message = when (result) {
                is OpResult.Success -> result.message
                is OpResult.Failure -> result.error?.userMessage(resources) ?: result.message
                OpResult.Cancelled -> resources.getString(R.string.op_cancelled)
            }
            if (message.isNotBlank()) scope.launch { snackbar.showSnackbar(message) }
        }
    }
}

@Composable
private fun RootFloatingBar(
    visible: Boolean,
    targetState: FloatingBottomBarMode,
    filesVm: FilesViewModel,
    libraryVm: LibraryViewModel,
    selection: Set<String>,
    pickRequest: FilePickRequest?,
    onPicked: (List<String>) -> Unit,
    onOpenFile: () -> Unit,
    onPickPhoto: () -> Unit,
    onOpenLocation: (String) -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        ) { height -> height / 2 } + fadeIn(
            animationSpec = tween(durationMillis = 180),
        ) + scaleIn(
            initialScale = 0.94f,
            animationSpec = tween(durationMillis = 180),
        ),
        exit = slideOutVertically(
            animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
        ) { height -> height / 2 } + fadeOut(
            animationSpec = tween(durationMillis = 120),
        ) + scaleOut(
            targetScale = 0.94f,
            animationSpec = tween(durationMillis = 120),
        ),
    ) {
        FloatingPillTransition(
            targetState = targetState,
            isEnteringSelection = { _, target ->
                target == FloatingBottomBarMode.FilesSelection ||
                    target == FloatingBottomBarMode.LibrarySelection
            },
            modifier = Modifier
                .widthIn(max = 352.dp)
                .fillMaxWidth(),
        ) { mode ->
            when (mode) {
                FloatingBottomBarMode.FilesActions -> FilesWorkspaceActionBar(
                    vm = filesVm,
                    onOpenFile = onOpenFile,
                    onPickPhoto = onPickPhoto,
                )
                FloatingBottomBarMode.FilesSelection -> if (pickRequest != null) {
                    PickFilesBar(
                        count = selection.size,
                        onUse = { onPicked(selection.toList()) },
                        onClear = filesVm::clearSelection,
                    )
                } else {
                    FilesSelectionBar(filesVm)
                }
                FloatingBottomBarMode.LibrarySelection -> LibrarySelectionBar(
                    vm = libraryVm,
                    onOpenLocation = onOpenLocation,
                )
                FloatingBottomBarMode.Hidden -> Unit
            }
        }
    }
}

@Composable
private fun RootAudioMiniPlayer(
    controller: dev.neroices.zibzip.audio.AudioPlayerController,
    dock: MiniPlayerDock,
    navBaseHeight: Dp,
    navFabAnchorBottom: Dp,
    onDockChange: (MiniPlayerDock) -> Unit,
    onMeasuredHeightPx: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    AudioMiniPlayer(
        controller = controller,
        dock = dock,
        navBaseHeight = navBaseHeight,
        navFabAnchorBottom = navFabAnchorBottom,
        onDockChange = onDockChange,
        onMeasuredHeightPx = onMeasuredHeightPx,
        modifier = modifier
            .navigationBarsPadding()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .padding(horizontal = 16.dp)
            .fillMaxWidth(),
    )
}

@Composable
private fun IncomingFileDispatcher(
    archivesVm: ArchivesViewModel,
    onOpenImage: (List<String>, Int) -> Unit,
    onOpenVideo: (String) -> Unit,
    onOpenText: (String) -> Unit,
    onOpenPdf: (String) -> Unit,
    onShowDetails: (String) -> Unit,
) {
    val context = LocalContext.current
    val app = context.zibZipApp
    val incomingFile by app.incoming.collectAsStateWithLifecycle()
    val file = incomingFile ?: return
    LaunchedEffect(file) {
        val item = FileItem(
            path = file.absolutePath,
            name = file.name,
            isDirectory = false,
            size = file.length(),
            lastModified = file.lastModified(),
            isHidden = false,
        )
        openFileItem(
            context = context,
            item = item,
            items = listOf(item),
            onOpenArchive = { path -> archivesVm.openArchive(path, external = true) },
            onOpenImage = onOpenImage,
            onOpenVideo = onOpenVideo,
            onOpenText = { path, _ -> onOpenText(path) },
            onOpenPdf = onOpenPdf,
            onShowDetails = onShowDetails,
        )
        app.consumeIncoming()
    }
}

@Composable
private fun UpdatePromptHost(
    app: dev.neroices.zibzip.ZibZipApp,
    suppressed: Boolean,
) {
    val promptUpdate by app.updater.promptRelease.collectAsStateWithLifecycle()
    val updateState by app.updater.state.collectAsStateWithLifecycle()
    var promptedDownload by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(updateState, promptedDownload) {
        if (!promptedDownload) return@LaunchedEffect
        when (val s = updateState) {
            is dev.neroices.zibzip.data.UpdateState.Error -> {
                app.toast(s.message)
                promptedDownload = false
            }
            is dev.neroices.zibzip.data.UpdateState.ReadyToInstall,
            is dev.neroices.zibzip.data.UpdateState.UpToDate,
            is dev.neroices.zibzip.data.UpdateState.Idle -> promptedDownload = false
            else -> Unit
        }
    }

    if (!suppressed) {
        promptUpdate?.let { release ->
            UpdateBottomSheet(
                release = release,
                state = updateState,
                onDismiss = app.updater::dismissPrompt,
                onDownload = { target ->
                    promptedDownload = true
                    app.updater.downloadUpdate(target)
                },
                onCancel = app.updater::cancelDownload,
                onInstall = app.updater::installDownloadedApk,
            )
        }
    }
}

@Composable
private fun rememberCrashLogSaver(report: String?, onSaved: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val app = context.zibZipApp
    val resources = LocalResources.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null && report != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { os ->
                    os.write(report.toByteArray(Charsets.UTF_8))
                }
                app.toast(resources.getString(R.string.crash_log_saved))
                CrashReportManager.clearPendingCrashReport(context)
                onSaved()
            }.onFailure {
                app.toast(resources.getString(R.string.crash_log_save_failed))
            }
        }
    }
    return { launcher.launch(CrashReportManager.getLogFileName()) }
}

@Composable
private fun PendingCrashReportDialog(
    report: String,
    onSaveToFile: () -> Unit,
    onClear: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val app = context.zibZipApp
    val uriHandler = LocalUriHandler.current
    val clipLabel = resources.getString(R.string.crash_report_clip_label)
    val copiedMessage = resources.getString(R.string.crash_report_copied)
    CrashReportDialog(
        report = report,
        onDismiss = onClear,
        onCopy = {
            val clipboard = context.getSystemService(ClipboardManager::class.java)
            clipboard?.setPrimaryClip(ClipData.newPlainText(clipLabel, report))
            app.toast(copiedMessage)
            onClear()
        },
        onSaveToFile = onSaveToFile,
        onShare = { context.shareTextFile(report, CrashReportManager.getLogFileName()) },
        onReportOnGithub = {
            val clipboard = context.getSystemService(ClipboardManager::class.java)
            clipboard?.setPrimaryClip(ClipData.newPlainText(clipLabel, report))
            app.toast(copiedMessage)
            try {
                uriHandler.openUri(CrashReportManager.buildGitHubIssueUrl())
            } catch (_: Exception) {
                // No browser available to handle the URL
            }
            onClear()
        },
    )
}

private fun AnimatedContentTransitionScope<AppScreen>.rootScreenTransition(): ContentTransform {
    val forward = targetState.ordinal > initialState.ordinal
    val slideSpec = tween<IntOffset>(durationMillis = 200, easing = FastOutSlowInEasing)
    val fadeSpec = tween<Float>(durationMillis = 180, easing = FastOutSlowInEasing)
    val enter = slideInHorizontally(animationSpec = slideSpec) { width ->
        if (forward) width / 6 else -width / 6
    } + fadeIn(animationSpec = fadeSpec)
    val exit = slideOutHorizontally(animationSpec = slideSpec) { width ->
        if (forward) -width / 6 else width / 6
    } + fadeOut(animationSpec = fadeSpec)
    return enter togetherWith exit
}
