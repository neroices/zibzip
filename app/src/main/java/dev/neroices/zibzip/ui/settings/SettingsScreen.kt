package dev.neroices.zibzip.ui.settings

import android.content.Context
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.SettingsBrightness
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.neroices.zibzip.BuildConfig
import dev.neroices.zibzip.R
import dev.neroices.zibzip.data.AppSettings
import dev.neroices.zibzip.data.CrashReportManager
import dev.neroices.zibzip.data.FolderLayout
import dev.neroices.zibzip.data.ItemSize
import dev.neroices.zibzip.data.ThemeMode
import dev.neroices.zibzip.data.TrashStats
import dev.neroices.zibzip.data.UpdateState
import dev.neroices.zibzip.domain.SortField
import dev.neroices.zibzip.domain.formatSize
import dev.neroices.zibzip.ui.components.ConfirmDialog
import dev.neroices.zibzip.ui.components.FloatingDropdownMenu
import dev.neroices.zibzip.ui.components.FloatingMenuItem
import dev.neroices.zibzip.ui.components.MascotExpression
import dev.neroices.zibzip.ui.components.UpdateBottomSheet
import dev.neroices.zibzip.ui.components.UpdateLinearProgress
import dev.neroices.zibzip.ui.components.ZibbyMascot
import dev.neroices.zibzip.ui.components.formatDownloadProgress
import dev.neroices.zibzip.ui.components.formatReleaseMeta
import dev.neroices.zibzip.ui.components.formatVersionLabel
import dev.neroices.zibzip.ui.files.LocalFloatingBarClearance
import dev.neroices.zibzip.ui.shareTextFile
import dev.neroices.zibzip.zibZipApp
import java.io.OutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Open-source engine & library credits. */
data class Library(val name: String, val purpose: String, val license: String, val url: String)

val OpenSourceLibraries = listOf(
    Library(
        "zip (deflate-zlib-ng)",
        "ZIP compression, extraction, and AES encryption",
        "MIT",
        "https://github.com/zip-rs/zip2",
    ),
    Library(
        "sevenz-rust2",
        "7-Zip LZMA, LZMA2, and AES archive compression and decompression",
        "Apache-2.0",
        "https://github.com/hasenbanck/sevenz-rust2",
    ),
    Library(
        "rars",
        "RAR archive creation, extraction, and inspection",
        "Apache-2.0",
        "https://github.com/bitplane/rars",
    ),
    Library(
        "rayon",
        "Parallel multi-threaded file scanning and sorting",
        "MIT / Apache-2.0",
        "https://github.com/rayon-rs/rayon",
    ),
    Library(
        "flate2",
        "DEFLATE and GZIP compression and decompression",
        "MIT / Apache-2.0",
        "https://github.com/rust-lang/flate2-rs",
    ),
    Library(
        "zstd",
        "Zstandard compression and decompression codecs",
        "MIT / Apache-2.0",
        "https://github.com/gyscos/zstd-rs",
    ),
    Library(
        "tar",
        "TAR archive reading, creation, and extraction",
        "MIT / Apache-2.0",
        "https://github.com/composefs/tar-rs",
    ),
    Library(
        "bzip2 (libbz2-rs-sys)",
        "Pure-Rust BZIP2 compression and decompression",
        "MIT / Apache-2.0",
        "https://github.com/trifectatechfoundation/bzip2-rs",
    ),
    Library(
        "lzma-rust2",
        "Pure-Rust LZMA, LZMA2, and XZ streaming compression and decompression",
        "Apache-2.0",
        "https://github.com/hasenbanck/lzma-rust2",
    ),
    Library(
        "walkdir",
        "Fast recursive directory traversal for file scanning and search",
        "Unlicense / MIT",
        "https://github.com/BurntSushi/walkdir",
    ),
    Library(
        "chrono",
        "Date and time handling for entry modification timestamps",
        "MIT / Apache-2.0",
        "https://github.com/chronotope/chrono",
    ),
    Library(
        "jni",
        "Rust JNI bindings for Kotlin and Android runtime interoperability",
        "MIT / Apache-2.0",
        "https://github.com/jni-rs/jni-rs",
    ),
    Library(
        "Jetpack Compose",
        "Declarative UI toolkit for Android",
        "Apache-2.0",
        "https://developer.android.com/compose",
    ),
    Library(
        "Material 3",
        "Material Design 3 components and dynamic theming",
        "Apache-2.0",
        "https://m3.material.io",
    ),
    Library(
        "Kotlinx Coroutines",
        "Asynchronous programming and structured concurrency",
        "Apache-2.0",
        "https://github.com/Kotlin/kotlinx.coroutines",
    ),
    Library(
        "AndroidX",
        "Activity Compose, Core KTX, and Lifecycle architecture components",
        "Apache-2.0",
        "https://developer.android.com/jetpack/androidx",
    ),
    Library(
        "AndroidX Media3 (ExoPlayer)",
        "Video and media playback engine, UI components, and media session integration",
        "Apache-2.0",
        "https://developer.android.com/media/media3",
    ),
    Library(
        "Kotlinx Serialization",
        "Structured JSON serialization for trash metadata and app settings",
        "Apache-2.0",
        "https://github.com/Kotlin/kotlinx.serialization",
    ),
    Library(
        "Haze",
        "Realtime frosted glass blur effects for floating navigation and toolbars",
        "Apache-2.0",
        "https://github.com/chrisbanes/haze",
    ),
    Library(
        "sora-editor",
        "Code editor component with syntax highlighting",
        "LGPL-2.1",
        "https://github.com/Rosemoe/sora-editor",
    ),
    Library(
        "Shizuku API",
        "Privileged IPC service for browsing and managing Android/data and Android/obb",
        "Apache-2.0",
        "https://github.com/RikkaApps/Shizuku-API",
    ),
)

enum class SettingsSubpage {
    Main,
    Files,
    Updates,
    About,
    Libraries,
    License,
    Diagnostics,
}

internal fun updateRowSubtitle(state: UpdateState): String = when (state) {
    UpdateState.Idle -> "Check GitHub for new releases"
    UpdateState.Checking -> "Checking for updates"
    UpdateState.UpToDate -> "Up to date"
    is UpdateState.Available -> "Update available: ${state.release.versionName}"
    is UpdateState.Downloading -> "Downloading ${state.release.versionName}"
    is UpdateState.ReadyToInstall -> "Ready to install ${state.release.versionName}"
    is UpdateState.Error -> "Update check failed"
}

internal fun updateStatusCopy(
    currentVersion: String,
    state: UpdateState,
): Pair<String, String> {
    val currentLabel = formatVersionLabel(currentVersion)
    return when (state) {
        UpdateState.Idle -> currentLabel to "Check GitHub Releases for newer builds"
        UpdateState.Checking -> "Checking for updates" to currentLabel
        UpdateState.UpToDate -> "Up to date" to currentLabel
        is UpdateState.Available -> "Update available" to formatReleaseMeta(currentVersion, state.release)
        is UpdateState.Downloading -> "Downloading ${formatVersionLabel(state.release.versionName)}" to
            formatDownloadProgress(state.bytesDownloaded, state.totalBytes)
        is UpdateState.ReadyToInstall -> "Ready to install" to formatReleaseMeta(currentVersion, state.release)
        is UpdateState.Error -> "Update check failed" to state.message
    }
}

internal fun filesSettingsSummary(settings: AppSettings): String =
    "${settings.folderLayout.name} · ${settings.itemSize.name} · Sort by ${settings.sort.field.name.lowercase()}"

internal sealed interface TrashUiState {
    data object Loading : TrashUiState
    data class Loaded(val stats: TrashStats) : TrashUiState
    data object Error : TrashUiState
}

internal fun emptyTrashTitle(state: TrashUiState): String =
    if (state is TrashUiState.Loaded && state.stats.totalBytes > 0L) {
        "Empty trash (${formatSize(state.stats.totalBytes)})"
    } else {
        "Empty trash"
    }

internal fun emptyTrashSubtitle(state: TrashUiState): String = when (state) {
    TrashUiState.Loading -> "Checking trash..."
    TrashUiState.Error -> "Unable to read trash status"
    is TrashUiState.Loaded -> {
        if (state.stats.count == 0) {
            "Trash is empty"
        } else {
            val unit = if (state.stats.count == 1) "item" else "items"
            "${state.stats.count} $unit · ${formatSize(state.stats.totalBytes)} in trash"
        }
    }
}

internal fun emptyTrashConfirmMessage(state: TrashUiState): String {
    val sizeLabel = if (state is TrashUiState.Loaded && state.stats.totalBytes > 0L) {
        " (${formatSize(state.stats.totalBytes)})"
    } else {
        ""
    }
    return "All items$sizeLabel in trash will be permanently deleted.\n\nThis cannot be undone."
}

internal fun writeUtf8Text(openStream: () -> OutputStream?, content: String) {
    val stream = openStream() ?: error("Unable to open output stream")
    stream.use { it.write(content.toByteArray(Charsets.UTF_8)) }
}

private fun openExternalUri(context: Context, uriHandler: UriHandler, url: String) {
    try {
        uriHandler.openUri(url)
    } catch (_: Exception) {
        context.zibZipApp.toast("No app found to open link")
    }
}

private fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
) {
    var subpage by rememberSaveable { mutableStateOf(SettingsSubpage.Main) }
    var updatesReturnPage by rememberSaveable { mutableStateOf(SettingsSubpage.Main) }
    var isNavigatingForward by rememberSaveable { mutableStateOf(true) }

    fun navigateTo(target: SettingsSubpage, forward: Boolean) {
        isNavigatingForward = forward
        subpage = target
    }

    BackHandler(enabled = subpage != SettingsSubpage.Main) {
        val backTarget = when (subpage) {
            SettingsSubpage.Libraries,
            SettingsSubpage.License,
            SettingsSubpage.Diagnostics,
            -> SettingsSubpage.About
            SettingsSubpage.Files,
            SettingsSubpage.About,
            SettingsSubpage.Main,
            -> SettingsSubpage.Main
            SettingsSubpage.Updates -> updatesReturnPage
        }
        navigateTo(backTarget, forward = false)
    }

    AnimatedContent(
        targetState = subpage,
        transitionSpec = {
            if (isNavigatingForward) {
                (slideInHorizontally { width -> width / 4 } + fadeIn()).togetherWith(
                    slideOutHorizontally { width -> -width / 4 } + fadeOut(),
                )
            } else {
                (slideInHorizontally { width -> -width / 4 } + fadeIn()).togetherWith(
                    slideOutHorizontally { width -> width / 4 } + fadeOut(),
                )
            }
        },
        label = "settings_navigation",
        modifier = modifier.fillMaxSize(),
    ) { page ->
        when (page) {
            SettingsSubpage.Main -> MainSettingsPage(
                settings = settings,
                onUpdate = onUpdate,
                onBack = onBack,
                onNavigateToFiles = { navigateTo(SettingsSubpage.Files, forward = true) },
                onNavigateToUpdates = {
                    updatesReturnPage = SettingsSubpage.Main
                    navigateTo(SettingsSubpage.Updates, forward = true)
                },
                onNavigateToAbout = { navigateTo(SettingsSubpage.About, forward = true) },
            )

            SettingsSubpage.Files -> FilesSettingsPage(
                settings = settings,
                onUpdate = onUpdate,
                onBack = { navigateTo(SettingsSubpage.Main, forward = false) },
            )

            SettingsSubpage.Updates -> UpdatesPage(
                settings = settings,
                onUpdate = onUpdate,
                onBack = { navigateTo(updatesReturnPage, forward = false) },
            )

            SettingsSubpage.About -> AboutDeveloperPage(
                onBack = { navigateTo(SettingsSubpage.Main, forward = false) },
                onNavigateToUpdates = {
                    updatesReturnPage = SettingsSubpage.About
                    navigateTo(SettingsSubpage.Updates, forward = true)
                },
                onNavigateToLibraries = { navigateTo(SettingsSubpage.Libraries, forward = true) },
                onNavigateToLicense = { navigateTo(SettingsSubpage.License, forward = true) },
                onNavigateToDiagnostics = { navigateTo(SettingsSubpage.Diagnostics, forward = true) },
            )

            SettingsSubpage.Libraries -> OpenSourceLibrariesPage(
                onBack = { navigateTo(SettingsSubpage.About, forward = false) },
            )

            SettingsSubpage.License -> LicensePage(
                onBack = { navigateTo(SettingsSubpage.About, forward = false) },
            )

            SettingsSubpage.Diagnostics -> DiagnosticsPage(
                onBack = { navigateTo(SettingsSubpage.About, forward = false) },
            )
        }
    }
}

@Composable
private fun MainSettingsPage(
    settings: AppSettings,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
    onBack: () -> Unit,
    onNavigateToFiles: () -> Unit,
    onNavigateToUpdates: () -> Unit,
    onNavigateToAbout: () -> Unit,
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val updateState by context.zibZipApp.updater.state.collectAsStateWithLifecycle()

    SettingsPageContainer(title = "Settings", onBack = onBack) {
        SectionHeader(title = "Appearance")
        SettingsCard {
            SettingsDropdownRow(
                icon = Icons.Outlined.SettingsBrightness,
                title = "Theme",
                subtitle = "App color mode",
                options = ThemeMode.entries,
                selected = settings.theme,
                optionLabel = { if (it == ThemeMode.System) "System" else it.name },
                optionIcon = { mode ->
                    when (mode) {
                        ThemeMode.System -> Icons.Outlined.SettingsBrightness
                        ThemeMode.Light -> Icons.Outlined.LightMode
                        ThemeMode.Dark -> Icons.Outlined.DarkMode
                    }
                },
                onSelect = { mode -> onUpdate { it.copy(theme = mode) } },
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                CardDivider()
                SettingsSwitchRow(
                    icon = Icons.Outlined.ColorLens,
                    title = "Dynamic color",
                    subtitle = "Use colors from your wallpaper",
                    checked = settings.dynamicColor,
                    onCheckedChange = { onUpdate { s -> s.copy(dynamicColor = it) } },
                )
            }

            CardDivider()
            SettingsSwitchRow(
                icon = Icons.Outlined.BlurOn,
                title = "Blur",
                subtitle = "Translucent background on floating bars and media controls",
                checked = settings.blur,
                onCheckedChange = { onUpdate { s -> s.copy(blur = it) } },
            )
        }

        SectionHeader(title = "Files")
        SettingsCard {
            SettingsActionRow(
                title = "Files & display",
                subtitle = filesSettingsSummary(settings),
                icon = Icons.Outlined.Tune,
                trailing = { ChevronTrailingIcon() },
                onClick = onNavigateToFiles,
            )
        }

        SectionHeader(title = "Storage")
        SettingsCard {
            SettingsSwitchRow(
                icon = Icons.Outlined.Delete,
                title = "Trash",
                subtitle = "Move deleted files to trash before permanent deletion",
                checked = settings.useTrash,
                onCheckedChange = { onUpdate { s -> s.copy(useTrash = it) } },
            )

            AnimatedVisibility(
                visible = settings.useTrash,
                enter = expandVertically(animationSpec = tween(200)) + fadeIn(animationSpec = tween(160)),
                exit = shrinkVertically(animationSpec = tween(180)) + fadeOut(animationSpec = tween(120)),
            ) {
                Column {
                    CardDivider()
                    var showEmptyConfirm by remember { mutableStateOf(false) }
                    var trashState by remember { mutableStateOf<TrashUiState>(TrashUiState.Loading) }
                    LaunchedEffect(settings.useTrash) {
                        trashState = TrashUiState.Loading
                        trashState = try {
                            TrashUiState.Loaded(context.zibZipApp.trash.getTrashStats())
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            TrashUiState.Error
                        }
                    }

                    val canEmptyTrash = trashState !is TrashUiState.Loading &&
                        (trashState as? TrashUiState.Loaded)?.stats?.count != 0

                    SettingsActionRow(
                        title = emptyTrashTitle(trashState),
                        subtitle = emptyTrashSubtitle(trashState),
                        icon = Icons.Outlined.DeleteSweep,
                        iconTint = cs.error,
                        enabled = canEmptyTrash,
                        tabularNumbers = true,
                        onClick = { showEmptyConfirm = true },
                    )

                    if (showEmptyConfirm) {
                        ConfirmDialog(
                            title = "Empty trash?",
                            message = emptyTrashConfirmMessage(trashState),
                            confirmLabel = "Empty",
                            onDismiss = { showEmptyConfirm = false },
                            onConfirm = {
                                showEmptyConfirm = false
                                val app = context.zibZipApp
                                val started = app.runner.start("Emptying trash", trackSpeed = false) { p ->
                                    val count = app.trash.emptyTrash(p)
                                    trashState = try {
                                        TrashUiState.Loaded(app.trash.getTrashStats())
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (_: Exception) {
                                        TrashUiState.Error
                                    }
                                    if (count > 0) "Emptied $count items from trash" else "Trash is already empty"
                                }
                                if (!started) app.toast("Too many operations running")
                            },
                            isTrash = true,
                        )
                    }
                }
            }
        }

        SectionHeader(title = "About")
        SettingsCard {
            SettingsActionRow(
                title = "Updates",
                subtitle = updateRowSubtitle(updateState),
                icon = Icons.Outlined.SystemUpdate,
                trailing = { ChevronTrailingIcon() },
                onClick = onNavigateToUpdates,
            )

            CardDivider()
            SettingsActionRow(
                title = "ZibZip",
                subtitle = "Version ${BuildConfig.VERSION_NAME}",
                leading = {
                    Image(
                        painter = painterResource(R.drawable.ic_app_logo),
                        contentDescription = null,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape),
                    )
                },
                trailing = { ChevronTrailingIcon() },
                onClick = onNavigateToAbout,
            )
        }
    }
}

@Composable
private fun UpdatesPage(
    settings: AppSettings,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val updater = context.zibZipApp.updater
    val state by updater.state.collectAsStateWithLifecycle()
    var showWhatsNew by rememberSaveable { mutableStateOf(false) }

    val activeRelease = when (val s = state) {
        is UpdateState.Available -> s.release
        is UpdateState.Downloading -> s.release
        is UpdateState.ReadyToInstall -> s.release
        else -> null
    }
    LaunchedEffect(activeRelease) {
        if (activeRelease == null) showWhatsNew = false
    }

    SettingsPageContainer(title = "Updates", onBack = onBack) {
        SectionHeader(title = "Status")
        SettingsCard {
            UpdateStatusCard(
                state = state,
                onCheck = { updater.checkForUpdates() },
                onDownload = { updater.downloadUpdate(it) },
                onCancel = { updater.cancelDownload() },
                onInstall = { updater.installDownloadedApk(it) },
                onShowWhatsNew = { showWhatsNew = true },
                cs = cs,
            )
        }

        SectionHeader(title = "Preferences")
        SettingsCard {
            SettingsSwitchRow(
                title = "Check automatically",
                subtitle = "Check GitHub Releases when opening ZibZip",
                checked = settings.autoCheckUpdates,
                onCheckedChange = { onUpdate { s -> s.copy(autoCheckUpdates = it) } },
            )
        }
    }

    if (showWhatsNew && activeRelease != null) {
        UpdateBottomSheet(
            release = activeRelease,
            state = state,
            onDismiss = { showWhatsNew = false },
            onDownload = { updater.downloadUpdate(it) },
            onCancel = { updater.cancelDownload() },
            onInstall = { updater.installDownloadedApk(it) },
        )
    }
}

@Composable
private fun UpdateStatusCard(
    state: UpdateState,
    onCheck: () -> Unit,
    onDownload: (dev.neroices.zibzip.data.UpdateRelease) -> Unit,
    onCancel: () -> Unit,
    onInstall: (String) -> Unit,
    onShowWhatsNew: () -> Unit,
    cs: androidx.compose.material3.ColorScheme,
) {
    val (statusTitle, statusSubtitle) = updateStatusCopy(BuildConfig.VERSION_NAME, state)
    val actionShape = RoundedCornerShape(8.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state is UpdateState.Error) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(cs.errorContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = cs.error,
                        modifier = Modifier.size(22.dp),
                    )
                }
            } else {
                ZibbyMascot(
                    expression = MascotExpression.Neutral,
                    modifier = Modifier.size(44.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = statusTitle,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = if (state is UpdateState.Error) cs.error else cs.onSurface,
                )
                Text(
                    text = statusSubtitle,
                    style = if (state is UpdateState.Downloading) {
                        MaterialTheme.typography.bodySmall.tabular()
                    } else {
                        MaterialTheme.typography.bodySmall
                    },
                    color = cs.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (state == UpdateState.Checking) {
            UpdateLinearProgress(bytesDownloaded = 0L, totalBytes = 0L)
        } else if (state is UpdateState.Downloading) {
            UpdateLinearProgress(bytesDownloaded = state.bytesDownloaded, totalBytes = state.totalBytes)
        }

        when (state) {
            UpdateState.Idle -> Button(
                onClick = onCheck,
                shape = actionShape,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Check for updates")
            }

            UpdateState.Checking -> Unit

            UpdateState.UpToDate -> FilledTonalButton(
                onClick = onCheck,
                shape = actionShape,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Check again")
            }

            is UpdateState.Error -> Button(
                onClick = onCheck,
                shape = actionShape,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Try again")
            }

            is UpdateState.Available,
            is UpdateState.Downloading,
            is UpdateState.ReadyToInstall -> Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = onShowWhatsNew,
                    shape = actionShape,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("What's new")
                }
                when (state) {
                    is UpdateState.Available -> Button(
                        onClick = { onDownload(state.release) },
                        shape = actionShape,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Download")
                    }

                    is UpdateState.Downloading -> OutlinedButton(
                        onClick = onCancel,
                        shape = actionShape,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Cancel")
                    }

                    is UpdateState.ReadyToInstall -> Button(
                        onClick = { onInstall(state.apkPath) },
                        shape = actionShape,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Install update")
                    }
                }
            }
        }
    }
}

@Composable
private fun FilesSettingsPage(
    settings: AppSettings,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
    onBack: () -> Unit,
) {
    SettingsPageContainer(title = "Files & display", onBack = onBack) {
        SectionHeader(title = "View")
        SettingsCard {
            SettingsSegmentedSelector(
                label = "Layout",
                options = FolderLayout.entries,
                selected = settings.folderLayout,
                optionLabel = { it.name },
                onSelect = { layout -> onUpdate { it.copy(folderLayout = layout) } },
            )

            CardDivider()
            SettingsSegmentedSelector(
                label = "Item size",
                options = ItemSize.entries,
                selected = settings.itemSize,
                optionLabel = { it.name },
                onSelect = { size -> onUpdate { it.copy(itemSize = size) } },
            )
            Spacer(Modifier.height(8.dp))
        }

        SectionHeader(title = "Default sort")
        SettingsCard {
            SettingsDropdownRow(
                title = "Sort by",
                options = SortField.entries,
                selected = settings.sort.field,
                optionLabel = { it.name },
                onSelect = { field -> onUpdate { it.copy(sort = it.sort.copy(field = field)) } },
            )

            CardDivider()
            SettingsDropdownRow(
                title = "Sort order",
                options = listOf(true, false),
                selected = settings.sort.ascending,
                optionLabel = { if (it) "Ascending" else "Descending" },
                onSelect = { asc -> onUpdate { s -> s.copy(sort = s.sort.copy(ascending = asc)) } },
            )

            CardDivider()
            SettingsSwitchRow(
                title = "Folders first",
                subtitle = null,
                checked = settings.sort.foldersFirst,
                onCheckedChange = { onUpdate { s -> s.copy(sort = s.sort.copy(foldersFirst = it)) } },
            )
        }

        SectionHeader(title = "Browsing")
        SettingsCard {
            SettingsSwitchRow(
                title = "Show hidden files",
                subtitle = "Files and folders starting with a dot",
                checked = settings.showHidden,
                onCheckedChange = { onUpdate { s -> s.copy(showHidden = it) } },
            )

            CardDivider()
            SettingsSwitchRow(
                title = "Show \"..\" folder",
                subtitle = "Navigate up to parent directory",
                checked = settings.showParentFolder,
                onCheckedChange = { onUpdate { s -> s.copy(showParentFolder = it) } },
            )
        }
    }
}

@Composable
private fun AboutDeveloperPage(
    onBack: () -> Unit,
    onNavigateToUpdates: () -> Unit,
    onNavigateToLibraries: () -> Unit,
    onNavigateToLicense: () -> Unit,
    onNavigateToDiagnostics: () -> Unit,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val cs = MaterialTheme.colorScheme

    SettingsPageContainer(title = "About", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_app_logo),
                contentDescription = null,
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape),
            )
            Text(
                text = "ZibZip",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
                color = cs.onSurface,
                modifier = Modifier.padding(top = 12.dp),
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button, onClick = onNavigateToUpdates)
                    .padding(horizontal = 12.dp),
            ) {
                Text(
                    text = "Version ${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.primary,
                )
            }
            Text(
                text = "An archive and file manager for Android, built with Jetpack Compose, Material 3, and a native Rust core",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .padding(top = 4.dp),
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button, onClick = onNavigateToLicense)
                    .padding(horizontal = 12.dp),
            ) {
                Text(
                    text = "Licensed under GPL-3.0",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                )
            }
        }

        SectionHeader(title = "Developer")
        SettingsCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = painterResource(R.drawable.avatar_neroices),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape),
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 16.dp),
                ) {
                    Text(
                        text = "neroices",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = cs.onSurface,
                    )
                    Text(
                        text = "Developer & Maintainer",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }

            CardDivider()
            SettingsActionRow(
                title = "GitHub",
                subtitle = "@neroices",
                leading = {
                    Icon(
                        painter = painterResource(R.drawable.ic_github),
                        contentDescription = null,
                        tint = cs.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                },
                trailing = { ExternalLinkTrailingIcon() },
                onClick = { openExternalUri(context, uriHandler, "https://github.com/neroices") },
            )

            CardDivider()
            SettingsActionRow(
                title = "X",
                subtitle = "@xeroices",
                leading = {
                    Icon(
                        painter = painterResource(R.drawable.ic_x),
                        contentDescription = null,
                        tint = cs.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                },
                trailing = { ExternalLinkTrailingIcon() },
                onClick = { openExternalUri(context, uriHandler, "https://x.com/xeroices") },
            )

            CardDivider()
            SettingsActionRow(
                title = "Website",
                subtitle = "Visit developer site",
                icon = Icons.Outlined.Language,
                trailing = { ExternalLinkTrailingIcon() },
                onClick = { openExternalUri(context, uriHandler, "https://neroices.github.io") },
            )
        }

        SectionHeader(title = "Resources")
        SettingsCard {
            SettingsActionRow(
                title = "Open source libraries",
                subtitle = "Third-party components & licenses",
                icon = Icons.Outlined.Description,
                trailing = { ChevronTrailingIcon() },
                onClick = onNavigateToLibraries,
            )

            CardDivider()
            SettingsActionRow(
                title = "Diagnostics & logs",
                subtitle = "Save logs, share diagnostics, or report issues",
                icon = Icons.Outlined.BugReport,
                trailing = { ChevronTrailingIcon() },
                onClick = onNavigateToDiagnostics,
            )
        }
    }
}

@Composable
private fun DiagnosticsPage(
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val logFileName = remember { CrashReportManager.getLogFileName() }
    var isExporting by remember { mutableStateOf(false) }

    val saveLogLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isExporting = true
                try {
                    withContext(Dispatchers.IO) {
                        val report = CrashReportManager.buildFullDiagnosticReport()
                        writeUtf8Text({ context.contentResolver.openOutputStream(uri) }, report)
                    }
                    context.zibZipApp.toast("Log saved successfully")
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    context.zibZipApp.toast("Failed to save log file")
                } finally {
                    isExporting = false
                }
            }
        }
    }

    SettingsPageContainer(title = "Diagnostics", onBack = onBack) {
        SectionHeader(title = "Logs")
        SettingsCard {
            SettingsActionRow(
                title = "Save log to file",
                subtitle = "Choose folder to save $logFileName",
                icon = Icons.Outlined.FileDownload,
                enabled = !isExporting,
                tabularNumbers = true,
                onClick = { saveLogLauncher.launch(logFileName) },
            )

            CardDivider()
            SettingsActionRow(
                title = "Share log",
                subtitle = "Send log to other apps or nearby devices",
                icon = Icons.Outlined.Share,
                enabled = !isExporting,
                trailing = { ExternalLinkTrailingIcon() },
                onClick = {
                    scope.launch {
                        isExporting = true
                        try {
                            val report = withContext(Dispatchers.IO) {
                                CrashReportManager.buildFullDiagnosticReport()
                            }
                            context.shareTextFile(report, logFileName)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            context.zibZipApp.toast("Failed to share log file")
                        } finally {
                            isExporting = false
                        }
                    }
                },
            )
        }

        SectionHeader(title = "Support")
        SettingsCard {
            SettingsActionRow(
                title = "Report an issue on GitHub",
                subtitle = "Open issue tracker in browser",
                leading = {
                    Icon(
                        painter = painterResource(R.drawable.ic_github),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                },
                trailing = { ExternalLinkTrailingIcon() },
                onClick = {
                    openExternalUri(context, uriHandler, "https://github.com/neroices/zibzip/issues/new")
                },
            )
        }
    }
}

@Composable
private fun OpenSourceLibrariesPage(
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val cs = MaterialTheme.colorScheme

    SettingsPageContainer(title = "Open source libraries", onBack = onBack, verticalSpacing = 12.dp) {
        OpenSourceLibraries.forEach { lib ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = cs.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(role = Role.Button) {
                        openExternalUri(context, uriHandler, lib.url)
                    },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = lib.name,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = cs.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(start = 8.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = cs.surfaceContainerHigh,
                            ) {
                                Text(
                                    text = lib.license,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                            ExternalLinkTrailingIcon()
                        }
                    }
                    Text(
                        text = lib.purpose,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
    }
}

private val LicenseSectionPattern = Regex(
    """^(?:\d+\.\s|Preamble$|GNU GENERAL PUBLIC|TERMS AND CONDITIONS$|END OF TERMS|How to Apply)""",
)

private val MultiSpacePattern = Regex(""" {2,}""")

internal data class LicenseParagraph(
    val text: String,
    val isHeading: Boolean,
    val isCentered: Boolean,
)

internal fun isLicenseHeading(block: String): Boolean = LicenseSectionPattern.containsMatchIn(block)

internal fun formatLicenseParagraphs(raw: String): List<LicenseParagraph> = raw
    .split(Regex("""\r?\n\s*\r?\n"""))
    .mapNotNull { block ->
        val lines = block.lines().filter { it.isNotBlank() }
        if (lines.isEmpty()) return@mapNotNull null
        val firstLine = lines.first()
        val isCentered = firstLine.startsWith("        ")
        val preserveLineBreaks = isCentered || firstLine.startsWith("    <")
        val text = if (preserveLineBreaks) {
            lines.joinToString("\n") { it.trim().replace(MultiSpacePattern, " ") }
        } else {
            lines.joinToString(" ") { it.trim() }.replace(MultiSpacePattern, " ")
        }
        LicenseParagraph(
            text = text,
            isHeading = isCentered || isLicenseHeading(text),
            isCentered = isCentered,
        )
    }

@Composable
private fun LicensePage(onBack: () -> Unit) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var paragraphs by remember { mutableStateOf<List<LicenseParagraph>?>(null) }
    LaunchedEffect(Unit) {
        paragraphs = withContext(Dispatchers.IO) {
            try {
                context.assets.open("LICENSE").bufferedReader().use { formatLicenseParagraphs(it.readText()) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    SettingsPageFrame(title = "GPL-3.0 License", onBack = onBack) {
        SelectionContainer {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(
                    top = 8.dp,
                    bottom = LocalFloatingBarClearance.current,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val blocks = paragraphs
                when {
                    blocks == null -> item {
                        Text(
                            text = "Loading license",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                    blocks.isEmpty() -> item {
                        Text(
                            text = "Unable to load license text",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.error,
                        )
                    }
                    else -> items(blocks) { block ->
                        Text(
                            text = block.text,
                            style = if (block.isHeading) {
                                MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            } else {
                                MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp)
                            },
                            color = if (block.isHeading) cs.onSurface else cs.onSurfaceVariant,
                            textAlign = if (block.isCentered) TextAlign.Center else TextAlign.Start,
                            modifier = if (block.isCentered) Modifier.fillMaxWidth() else Modifier,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsPageFrame(
    title: String,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp),
        ) {
            SubpageTopBar(title = title, onBack = onBack)
            content()
        }
    }
}

@Composable
private fun SettingsPageContainer(
    title: String,
    onBack: () -> Unit,
    verticalSpacing: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    SettingsPageFrame(title = title, onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(verticalSpacing),
        ) {
            content()
            Spacer(Modifier.height(LocalFloatingBarClearance.current))
        }
    }
}

@Composable
private fun SubpageTopBar(title: String, onBack: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = "Back",
                tint = cs.onSurface,
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = cs.onSurface,
            modifier = Modifier
                .padding(start = 4.dp)
                .semantics { heading() },
        )
    }
}

@Composable
private fun <T> SettingsSegmentedSelector(
    label: String,
    options: List<T>,
    selected: T,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = cs.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 8.dp),
    )
    SingleChoiceSegmentedButtonRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        options.forEachIndexed { index, option ->
            SegmentedButton(
                selected = selected == option,
                onClick = { onSelect(option) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = cs.primaryContainer,
                    activeContentColor = cs.onPrimaryContainer,
                    inactiveContainerColor = cs.surfaceContainer,
                    inactiveContentColor = cs.onSurfaceVariant,
                ),
            ) {
                Text(
                    text = optionLabel(option),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ChevronTrailingIcon() {
    Icon(
        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(20.dp),
    )
}

@Composable
private fun ExternalLinkTrailingIcon() {
    Icon(
        imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(18.dp),
    )
}

@Composable
private fun <T> SettingsDropdownRow(
    title: String,
    options: List<T>,
    selected: T,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit,
    icon: ImageVector? = null,
    subtitle: String? = null,
    optionIcon: ((T) -> ImageVector)? = null,
) {
    val cs = MaterialTheme.colorScheme
    var expanded by remember { mutableStateOf(false) }

    SettingsActionRow(
        icon = icon,
        title = title,
        subtitle = subtitle,
        onClick = { expanded = true },
        trailing = {
            Box {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = cs.surfaceContainerHigh,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    ) {
                        Text(
                            text = optionLabel(selected),
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.primary,
                            maxLines = 1,
                        )
                        Icon(
                            imageVector = Icons.Rounded.ArrowDropDown,
                            contentDescription = null,
                            tint = cs.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                FloatingDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    offset = DpOffset(x = 0.dp, y = 4.dp),
                ) {
                    options.forEach { option ->
                        FloatingMenuItem(
                            text = optionLabel(option),
                            icon = optionIcon?.invoke(option),
                            checked = option == selected,
                            onClick = {
                                expanded = false
                                onSelect(option)
                            },
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(start = 4.dp, top = 4.dp)
            .semantics { heading() },
    )
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun CardDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

@Composable
private fun SettingsActionRow(
    title: String,
    subtitle: String?,
    onClick: (() -> Unit)?,
    enabled: Boolean = true,
    tabularNumbers: Boolean = false,
    icon: ImageVector? = null,
    iconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    val titleStyle = if (tabularNumbers) MaterialTheme.typography.bodyLarge.tabular() else MaterialTheme.typography.bodyLarge
    val subtitleStyle = if (tabularNumbers) MaterialTheme.typography.bodySmall.tabular() else MaterialTheme.typography.bodySmall

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .alpha(if (enabled) 1f else 0.38f)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            leading != null -> leading()
            icon != null -> Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(24.dp),
            )
        }
        val hasLeading = leading != null || icon != null
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(
                    start = if (hasLeading) 16.dp else 0.dp,
                    end = if (trailing != null) 16.dp else 0.dp,
                ),
        ) {
            Text(
                text = title,
                style = titleStyle,
                color = cs.onSurface,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = subtitleStyle,
                    color = cs.onSurfaceVariant,
                )
            }
        }
        if (trailing != null) {
            trailing()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector? = null,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = cs.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = if (icon != null) 16.dp else 0.dp, end = 16.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = cs.onSurface,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = cs.onPrimary,
                checkedTrackColor = cs.primary,
                uncheckedThumbColor = cs.outline,
                uncheckedTrackColor = cs.surfaceContainerHighest,
                uncheckedBorderColor = cs.outline,
            ),
        )
    }
}
