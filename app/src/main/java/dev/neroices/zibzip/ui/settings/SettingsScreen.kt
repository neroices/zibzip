package dev.neroices.zibzip.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.core.net.toUri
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
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.PrivacyTip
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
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
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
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
import dev.neroices.zibzip.ui.UiText
import dev.neroices.zibzip.ui.asString
import dev.neroices.zibzip.ui.components.ConfirmDialog
import dev.neroices.zibzip.ui.components.TopBarBlurSurface
import dev.neroices.zibzip.ui.components.TopBarOperationsButton
import dev.neroices.zibzip.ui.components.FloatingDropdownMenu
import dev.neroices.zibzip.ui.components.FloatingMenuItem
import dev.neroices.zibzip.ui.components.MascotExpression
import dev.neroices.zibzip.ui.components.UpdateBottomSheet
import dev.neroices.zibzip.ui.components.UpdateLinearProgress
import dev.neroices.zibzip.ui.components.ZibbyMascot
import dev.neroices.zibzip.ui.components.formatDownloadProgress
import dev.neroices.zibzip.ui.components.formatVersionTransition
import dev.neroices.zibzip.ui.components.formatVersionLabel
import dev.neroices.zibzip.ui.files.LocalFloatingBarClearance
import dev.neroices.zibzip.ui.labelRes
import dev.neroices.zibzip.ui.shareTextFile
import dev.neroices.zibzip.zibZipApp
import java.io.OutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Open-source engine & library credits. */
data class Library(
    val name: String,
    @param:StringRes val purposeRes: Int,
    val license: String,
    val url: String,
)

val OpenSourceLibraries = listOf(
    Library(
        "zip (deflate-zlib-ng)",
        R.string.lib_zip_purpose,
        "MIT",
        "https://github.com/zip-rs/zip2",
    ),
    Library(
        "sevenz-rust2",
        R.string.lib_sevenz_purpose,
        "Apache-2.0",
        "https://github.com/hasenbanck/sevenz-rust2",
    ),
    Library(
        "rars",
        R.string.lib_rars_purpose,
        "Apache-2.0",
        "https://github.com/bitplane/rars",
    ),
    Library(
        "flate2",
        R.string.lib_flate2_purpose,
        "MIT / Apache-2.0",
        "https://github.com/rust-lang/flate2-rs",
    ),
    Library(
        "zstd",
        R.string.lib_zstd_purpose,
        "MIT / Apache-2.0",
        "https://github.com/gyscos/zstd-rs",
    ),
    Library(
        "tar",
        R.string.lib_tar_purpose,
        "MIT / Apache-2.0",
        "https://github.com/composefs/tar-rs",
    ),
    Library(
        "bzip2 (libbz2-rs-sys)",
        R.string.lib_bzip2_purpose,
        "MIT / Apache-2.0",
        "https://github.com/trifectatechfoundation/bzip2-rs",
    ),
    Library(
        "lzma-rust2",
        R.string.lib_lzma_purpose,
        "Apache-2.0",
        "https://github.com/hasenbanck/lzma-rust2",
    ),
    Library(
        "walkdir",
        R.string.lib_walkdir_purpose,
        "Unlicense / MIT",
        "https://github.com/BurntSushi/walkdir",
    ),
    Library(
        "jni",
        R.string.lib_jni_purpose,
        "MIT / Apache-2.0",
        "https://github.com/jni-rs/jni-rs",
    ),
    Library(
        "Jetpack Compose",
        R.string.lib_compose_purpose,
        "Apache-2.0",
        "https://developer.android.com/compose",
    ),
    Library(
        "Material 3",
        R.string.lib_material3_purpose,
        "Apache-2.0",
        "https://m3.material.io",
    ),
    Library(
        "Kotlinx Coroutines",
        R.string.lib_coroutines_purpose,
        "Apache-2.0",
        "https://github.com/Kotlin/kotlinx.coroutines",
    ),
    Library(
        "AndroidX",
        R.string.lib_androidx_purpose,
        "Apache-2.0",
        "https://developer.android.com/jetpack/androidx",
    ),
    Library(
        "AndroidX Media3 (ExoPlayer)",
        R.string.lib_media3_purpose,
        "Apache-2.0",
        "https://developer.android.com/media/media3",
    ),
    Library(
        "Kotlinx Serialization",
        R.string.lib_serialization_purpose,
        "Apache-2.0",
        "https://github.com/Kotlin/kotlinx.serialization",
    ),
    Library(
        "Haze",
        R.string.lib_haze_purpose,
        "Apache-2.0",
        "https://github.com/chrisbanes/haze",
    ),
    Library(
        "sora-editor",
        R.string.lib_sora_purpose,
        "LGPL-2.1",
        "https://github.com/Rosemoe/sora-editor",
    ),
    Library(
        "Shizuku API",
        R.string.lib_shizuku_purpose,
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

@get:StringRes
private val ThemeMode.labelRes: Int
    get() = when (this) {
        ThemeMode.System -> R.string.settings_theme_system
        ThemeMode.Light -> R.string.settings_theme_light
        ThemeMode.Dark -> R.string.settings_theme_dark
    }

@get:StringRes
private val FolderLayout.labelRes: Int
    get() = when (this) {
        FolderLayout.List -> R.string.settings_layout_list
        FolderLayout.Grid -> R.string.settings_layout_grid
    }

@get:StringRes
private val ItemSize.labelRes: Int
    get() = when (this) {
        ItemSize.Small -> R.string.settings_item_size_small
        ItemSize.Medium -> R.string.settings_item_size_medium
        ItemSize.Large -> R.string.settings_item_size_large
    }

internal fun updateRowSubtitle(state: UpdateState): UiText = when (state) {
    UpdateState.Idle -> UiText.res(R.string.settings_updates_idle_subtitle)
    UpdateState.Checking -> UiText.res(R.string.settings_updates_checking)
    UpdateState.UpToDate -> UiText.res(R.string.settings_updates_up_to_date)
    is UpdateState.Available -> UiText.res(R.string.settings_updates_available_version, state.release.versionName)
    is UpdateState.Downloading -> UiText.res(R.string.settings_updates_downloading_version, state.release.versionName)
    is UpdateState.ReadyToInstall -> UiText.res(R.string.settings_updates_ready_version, state.release.versionName)
    is UpdateState.Error -> UiText.res(R.string.settings_updates_check_failed)
}

internal fun updateStatusCopy(
    currentVersion: String,
    state: UpdateState,
): Pair<UiText, UiText> {
    val currentLabel = formatVersionLabel(currentVersion)
    return when (state) {
        UpdateState.Idle -> UiText.Dynamic(currentLabel) to UiText.res(R.string.settings_updates_idle_detail)
        UpdateState.Checking -> UiText.res(R.string.settings_updates_checking) to UiText.Dynamic(currentLabel)
        UpdateState.UpToDate -> UiText.res(R.string.settings_updates_up_to_date) to UiText.Dynamic(currentLabel)
        is UpdateState.Available -> UiText.res(R.string.update_available_title) to
            UiText.Dynamic(formatVersionTransition(currentVersion, state.release))
        is UpdateState.Downloading -> UiText.res(
            R.string.settings_updates_downloading_version,
            formatVersionLabel(state.release.versionName),
        ) to UiText.Dynamic(formatDownloadProgress(state.bytesDownloaded, state.totalBytes))
        is UpdateState.ReadyToInstall -> UiText.res(R.string.update_ready_title) to
            UiText.Dynamic(formatVersionTransition(currentVersion, state.release))
        is UpdateState.Error -> UiText.res(R.string.settings_updates_check_failed) to UiText.Dynamic(state.message)
    }
}

internal fun filesSettingsSummary(settings: AppSettings): UiText = UiText.res(
    R.string.settings_files_summary,
    UiText.res(settings.folderLayout.labelRes),
    UiText.res(settings.itemSize.labelRes),
    UiText.res(settings.sort.field.labelRes),
)

internal sealed interface TrashUiState {
    data object Loading : TrashUiState
    data class Loaded(val stats: TrashStats) : TrashUiState
    data object Error : TrashUiState
}

internal fun emptyTrashTitle(): UiText = UiText.res(R.string.settings_empty_trash)

internal fun emptyTrashSubtitle(state: TrashUiState): UiText = when (state) {
    TrashUiState.Loading -> UiText.res(R.string.settings_trash_checking)
    TrashUiState.Error -> UiText.res(R.string.settings_trash_read_error)
    is TrashUiState.Loaded -> {
        if (state.stats.count == 0) {
            UiText.res(R.string.trash_is_empty)
        } else {
            UiText.plural(
                R.plurals.settings_trash_items_summary,
                state.stats.count,
                state.stats.count,
                formatSize(state.stats.totalBytes),
            )
        }
    }
}

internal fun emptyTrashConfirmMessage(state: TrashUiState): UiText =
    if (state is TrashUiState.Loaded && state.stats.totalBytes > 0L) {
        UiText.res(R.string.settings_empty_trash_confirm_all_sized, formatSize(state.stats.totalBytes))
    } else {
        UiText.res(R.string.settings_empty_trash_confirm_all)
    }

internal fun writeUtf8Text(openStream: () -> OutputStream?, content: String) {
    val stream = openStream() ?: error("Unable to open output stream")
    stream.use { it.write(content.toByteArray(Charsets.UTF_8)) }
}

private fun openExternalUri(context: Context, uriHandler: UriHandler, url: String) {
    try {
        uriHandler.openUri(url)
    } catch (_: Exception) {
        context.zibZipApp.toast(context.getString(R.string.intent_no_app_open_link))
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
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val updateState by context.zibZipApp.updater.state.collectAsStateWithLifecycle()

    SettingsPageContainer(title = stringResource(R.string.settings_title), onBack = onBack) {
        SectionHeader(title = stringResource(R.string.settings_section_appearance))
        SettingsCard {
            SettingsDropdownRow(
                icon = Icons.Outlined.SettingsBrightness,
                title = stringResource(R.string.settings_theme_title),
                subtitle = stringResource(R.string.settings_theme_subtitle),
                options = ThemeMode.entries,
                selected = settings.theme,
                optionLabel = { mode -> resources.getString(mode.labelRes) },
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
                    title = stringResource(R.string.settings_dynamic_color_title),
                    subtitle = stringResource(R.string.settings_dynamic_color_subtitle),
                    checked = settings.dynamicColor,
                    onCheckedChange = { onUpdate { s -> s.copy(dynamicColor = it) } },
                )
            }

            CardDivider()
            SettingsSwitchRow(
                icon = Icons.Outlined.BlurOn,
                title = stringResource(R.string.settings_blur_title),
                subtitle = stringResource(R.string.settings_blur_subtitle),
                checked = settings.blur,
                onCheckedChange = { onUpdate { s -> s.copy(blur = it) } },
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val activeLocale = LocalLocale.current.platformLocale
                val languageLabel = remember(activeLocale) {
                    activeLocale.getDisplayName(activeLocale).replaceFirstChar { ch ->
                        if (ch.isLowerCase()) ch.titlecase(activeLocale) else ch.toString()
                    }
                }
                CardDivider()
                SettingsActionRow(
                    title = stringResource(R.string.settings_language_title),
                    subtitle = languageLabel,
                    icon = Icons.Outlined.Language,
                    trailing = { ChevronTrailingIcon() },
                    onClick = {
                        val intent = Intent(Settings.ACTION_APP_LOCALE_SETTINGS).apply {
                            data = "package:${context.packageName}".toUri()
                        }
                        try {
                            context.startActivity(intent)
                        } catch (_: Exception) {
                            context.zibZipApp.toast(resources.getString(R.string.settings_language_unavailable))
                        }
                    },
                )
            }
        }

        SectionHeader(title = stringResource(R.string.settings_section_files))
        SettingsCard {
            SettingsActionRow(
                title = stringResource(R.string.settings_files_title),
                subtitle = filesSettingsSummary(settings).asString(),
                icon = Icons.Outlined.Tune,
                trailing = { ChevronTrailingIcon() },
                onClick = onNavigateToFiles,
            )
        }

        SectionHeader(title = stringResource(R.string.settings_section_storage))
        SettingsCard {
            SettingsSwitchRow(
                icon = Icons.Outlined.Delete,
                title = stringResource(R.string.settings_trash_title),
                subtitle = stringResource(R.string.settings_trash_subtitle),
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
                        title = emptyTrashTitle().asString(),
                        subtitle = emptyTrashSubtitle(trashState).asString(),
                        icon = Icons.Outlined.DeleteSweep,
                        iconTint = cs.error,
                        enabled = canEmptyTrash,
                        onClick = { showEmptyConfirm = true },
                    )

                    if (showEmptyConfirm) {
                        ConfirmDialog(
                            title = stringResource(R.string.settings_empty_trash_confirm_title),
                            message = emptyTrashConfirmMessage(trashState).asString(),
                            confirmLabel = stringResource(R.string.action_empty),
                            onDismiss = { showEmptyConfirm = false },
                            onConfirm = {
                                showEmptyConfirm = false
                                val app = context.zibZipApp
                                val started = app.runner.start(resources.getString(R.string.op_emptying_trash), trackSpeed = false) { p ->
                                    val count = app.trash.emptyTrash(p)
                                    trashState = try {
                                        TrashUiState.Loaded(app.trash.getTrashStats())
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (_: Exception) {
                                        TrashUiState.Error
                                    }
                                    if (count > 0) {
                                        resources.getQuantityString(R.plurals.op_emptied_trash, count, count)
                                    } else {
                                        resources.getString(R.string.settings_trash_already_empty)
                                    }
                                }
                                if (!started) app.toast(resources.getString(R.string.op_too_many_running))
                            },
                            destructive = true,
                            isTrash = true,
                        )
                    }
                }
            }
        }

        SectionHeader(title = stringResource(R.string.settings_section_about))
        SettingsCard {
            SettingsActionRow(
                title = stringResource(R.string.settings_updates_title),
                subtitle = updateRowSubtitle(updateState).asString(),
                icon = Icons.Outlined.SystemUpdate,
                trailing = { ChevronTrailingIcon() },
                onClick = onNavigateToUpdates,
            )

            CardDivider()
            SettingsActionRow(
                title = stringResource(R.string.app_name),
                subtitle = stringResource(R.string.settings_version_label, BuildConfig.VERSION_NAME),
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

    SettingsPageContainer(title = stringResource(R.string.settings_updates_title), onBack = onBack) {
        SectionHeader(title = stringResource(R.string.settings_updates_status_section))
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

        SectionHeader(title = stringResource(R.string.settings_updates_preferences_section))
        SettingsCard {
            SettingsSwitchRow(
                title = stringResource(R.string.settings_updates_auto_title),
                subtitle = stringResource(R.string.settings_updates_auto_subtitle),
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
    val (statusTitleUi, statusSubtitleUi) = updateStatusCopy(
        BuildConfig.VERSION_NAME,
        state,
    )
    val statusTitle = statusTitleUi.asString()
    val statusSubtitle = statusSubtitleUi.asString()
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
                Text(stringResource(R.string.settings_updates_check_action))
            }

            UpdateState.Checking -> Unit

            UpdateState.UpToDate -> FilledTonalButton(
                onClick = onCheck,
                shape = actionShape,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.settings_updates_check_again))
            }

            is UpdateState.Error -> Button(
                onClick = onCheck,
                shape = actionShape,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.action_try_again))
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
                    Text(stringResource(R.string.update_whats_new))
                }
                when (state) {
                    is UpdateState.Available -> Button(
                        onClick = { onDownload(state.release) },
                        shape = actionShape,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.action_download))
                    }

                    is UpdateState.Downloading -> OutlinedButton(
                        onClick = onCancel,
                        shape = actionShape,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }

                    is UpdateState.ReadyToInstall -> Button(
                        onClick = { onInstall(state.apkPath) },
                        shape = actionShape,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.update_install))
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
    val resources = LocalResources.current
    SettingsPageContainer(title = stringResource(R.string.settings_files_title), onBack = onBack) {
        SectionHeader(title = stringResource(R.string.settings_files_view_section))
        SettingsCard {
            SettingsSegmentedSelector(
                label = stringResource(R.string.settings_layout_label),
                options = FolderLayout.entries,
                selected = settings.folderLayout,
                optionLabel = { layout -> resources.getString(layout.labelRes) },
                onSelect = { layout -> onUpdate { it.copy(folderLayout = layout) } },
            )

            CardDivider()
            SettingsSegmentedSelector(
                label = stringResource(R.string.settings_item_size_label),
                options = ItemSize.entries,
                selected = settings.itemSize,
                optionLabel = { size -> resources.getString(size.labelRes) },
                onSelect = { size -> onUpdate { it.copy(itemSize = size) } },
            )
            Spacer(Modifier.height(8.dp))
        }

        SectionHeader(title = stringResource(R.string.settings_default_sort_section))
        SettingsCard {
            SettingsDropdownRow(
                title = stringResource(R.string.settings_sort_by),
                options = SortField.entries,
                selected = settings.sort.field,
                optionLabel = { field -> resources.getString(field.labelRes) },
                onSelect = { field -> onUpdate { it.copy(sort = it.sort.copy(field = field)) } },
            )

            CardDivider()
            SettingsDropdownRow(
                title = stringResource(R.string.settings_sort_order),
                options = listOf(true, false),
                selected = settings.sort.ascending,
                optionLabel = { ascending ->
                    resources.getString(
                        if (ascending) R.string.sort_ascending else R.string.sort_descending,
                    )
                },
                onSelect = { asc -> onUpdate { s -> s.copy(sort = s.sort.copy(ascending = asc)) } },
            )

            CardDivider()
            SettingsSwitchRow(
                title = stringResource(R.string.settings_folders_first),
                subtitle = null,
                checked = settings.sort.foldersFirst,
                onCheckedChange = { onUpdate { s -> s.copy(sort = s.sort.copy(foldersFirst = it)) } },
            )
        }

        SectionHeader(title = stringResource(R.string.settings_browsing_section))
        SettingsCard {
            SettingsSwitchRow(
                title = stringResource(R.string.files_menu_show_hidden),
                subtitle = stringResource(R.string.settings_show_hidden_subtitle),
                checked = settings.showHidden,
                onCheckedChange = { onUpdate { s -> s.copy(showHidden = it) } },
            )

            CardDivider()
            SettingsSwitchRow(
                title = stringResource(R.string.files_menu_show_parent),
                subtitle = stringResource(R.string.settings_show_parent_subtitle),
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

    SettingsPageContainer(title = stringResource(R.string.settings_section_about), onBack = onBack) {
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
                text = stringResource(R.string.app_name),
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
                    text = stringResource(R.string.settings_version_label, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.primary,
                )
            }
            Text(
                text = stringResource(R.string.settings_about_tagline),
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
                    text = stringResource(R.string.settings_about_license_badge),
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                )
            }
        }

        SectionHeader(title = stringResource(R.string.settings_developer_section))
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
                        text = stringResource(R.string.settings_developer_name),
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = cs.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.settings_developer_role),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }

            CardDivider()
            SettingsActionRow(
                title = stringResource(R.string.settings_github_label),
                subtitle = stringResource(R.string.settings_github_handle),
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
                title = stringResource(R.string.settings_x_label),
                subtitle = stringResource(R.string.settings_x_handle),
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
                title = stringResource(R.string.settings_website_title),
                subtitle = stringResource(R.string.settings_website_subtitle),
                icon = Icons.Outlined.Language,
                trailing = { ExternalLinkTrailingIcon() },
                onClick = { openExternalUri(context, uriHandler, "https://neroices.github.io") },
            )
        }

        SectionHeader(title = stringResource(R.string.settings_resources_section))
        SettingsCard {
            SettingsActionRow(
                title = stringResource(R.string.settings_libraries_title),
                subtitle = stringResource(R.string.settings_libraries_subtitle),
                icon = Icons.Outlined.Description,
                trailing = { ChevronTrailingIcon() },
                onClick = onNavigateToLibraries,
            )

            CardDivider()
            SettingsActionRow(
                title = stringResource(R.string.settings_diagnostics_title),
                subtitle = stringResource(R.string.settings_diagnostics_subtitle),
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
    val resources = LocalResources.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val logFileName = remember { CrashReportManager.getLogFileName() }
    var isExporting by remember { mutableStateOf(false) }
    var redactPaths by rememberSaveable { mutableStateOf(true) }

    val saveLogLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isExporting = true
                try {
                    withContext(Dispatchers.IO) {
                        val report = CrashReportManager.buildFullDiagnosticReport(context, redactPaths = redactPaths)
                        writeUtf8Text({ context.contentResolver.openOutputStream(uri) }, report)
                    }
                    context.zibZipApp.toast(resources.getString(R.string.settings_log_saved_toast))
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    context.zibZipApp.toast(resources.getString(R.string.settings_log_save_failed_toast))
                } finally {
                    isExporting = false
                }
            }
        }
    }

    SettingsPageContainer(title = stringResource(R.string.settings_diagnostics_page_title), onBack = onBack) {
        SectionHeader(title = stringResource(R.string.settings_logs_section))
        SettingsCard {
            SettingsSwitchRow(
                title = stringResource(R.string.settings_redact_paths_title),
                subtitle = stringResource(R.string.settings_redact_paths_subtitle),
                icon = Icons.Outlined.PrivacyTip,
                checked = redactPaths,
                onCheckedChange = { redactPaths = it },
            )

            CardDivider()
            SettingsActionRow(
                title = stringResource(R.string.settings_copy_log_title),
                subtitle = stringResource(R.string.settings_copy_log_subtitle),
                icon = Icons.Outlined.ContentCopy,
                enabled = !isExporting,
                onClick = {
                    scope.launch {
                        isExporting = true
                        try {
                            val report = withContext(Dispatchers.IO) {
                                CrashReportManager.buildFullDiagnosticReport(context, redactPaths = redactPaths)
                            }
                            val clipboard = context.getSystemService(ClipboardManager::class.java)
                            clipboard?.setPrimaryClip(ClipData.newPlainText(logFileName, report))
                            context.zibZipApp.toast(resources.getString(R.string.settings_log_copied_toast))
                        } finally {
                            isExporting = false
                        }
                    }
                },
            )

            CardDivider()
            SettingsActionRow(
                title = stringResource(R.string.settings_save_log_title),
                subtitle = stringResource(R.string.settings_save_log_subtitle, logFileName),
                icon = Icons.Outlined.FileDownload,
                enabled = !isExporting,
                tabularNumbers = true,
                onClick = { saveLogLauncher.launch(logFileName) },
            )

            CardDivider()
            SettingsActionRow(
                title = stringResource(R.string.settings_share_log_title),
                subtitle = stringResource(R.string.settings_share_log_subtitle),
                icon = Icons.Outlined.Share,
                enabled = !isExporting,
                trailing = { ExternalLinkTrailingIcon() },
                onClick = {
                    scope.launch {
                        isExporting = true
                        try {
                            val report = withContext(Dispatchers.IO) {
                                CrashReportManager.buildFullDiagnosticReport(context, redactPaths = redactPaths)
                            }
                            context.shareTextFile(report, logFileName)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            context.zibZipApp.toast(resources.getString(R.string.settings_log_share_failed_toast))
                        } finally {
                            isExporting = false
                        }
                    }
                },
            )
        }

        SectionHeader(title = stringResource(R.string.settings_support_section))
        SettingsCard {
            SettingsActionRow(
                title = stringResource(R.string.settings_report_issue_title),
                subtitle = stringResource(R.string.settings_report_issue_subtitle),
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
                    openExternalUri(context, uriHandler, CrashReportManager.buildGitHubIssueUrl())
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

    SettingsPageContainer(title = stringResource(R.string.settings_libraries_title), onBack = onBack, verticalSpacing = 12.dp) {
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
                        text = stringResource(lib.purposeRes),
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

    SettingsPageFrame(title = stringResource(R.string.settings_license_title), onBack = onBack) {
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
                            text = stringResource(R.string.settings_license_loading),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                    blocks.isEmpty() -> item {
                        Text(
                            text = stringResource(R.string.settings_license_load_failed),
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
    val settingsHaze = rememberHazeState()
    var topBarHeightPx by remember { mutableIntStateOf(0) }
    val topBarHeightDp = with(LocalDensity.current) { topBarHeightPx.toDp() }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(settingsHaze),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(top = topBarHeightDp + 12.dp),
                verticalArrangement = Arrangement.spacedBy(verticalSpacing),
            ) {
                content()
                Spacer(Modifier.height(LocalFloatingBarClearance.current))
            }
        }
        TopBarBlurSurface(
            hazeState = settingsHaze,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .onSizeChanged { topBarHeightPx = it.height },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding(),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                ) {
                    SubpageTopBar(title = title, onBack = onBack)
                }
            }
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
                contentDescription = stringResource(R.string.action_back),
                tint = cs.onSurface,
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = cs.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(start = 4.dp)
                .semantics { heading() },
        )
        TopBarOperationsButton()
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
