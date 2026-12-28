package dev.neroices.zibzip.data

import android.content.Context
import dev.neroices.zibzip.domain.ArchiveFormat
import dev.neroices.zibzip.domain.SortField
import dev.neroices.zibzip.domain.SortOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class ThemeMode { System, Light, Dark }

enum class FolderLayout { List, Grid }

enum class ItemSize { Small, Medium, Large }

data class AppSettings(
    val theme: ThemeMode = ThemeMode.System,
    val dynamicColor: Boolean = true,
    val blur: Boolean = true,
    val folderLayout: FolderLayout = FolderLayout.List,
    val itemSize: ItemSize = ItemSize.Medium,
    val showHidden: Boolean = false,
    val sort: SortOption = SortOption(),
    val useTrash: Boolean = false,
    val showParentFolder: Boolean = true,
    val keepScreenOn: Boolean = false,
    val autoCheckUpdates: Boolean = true,
    val pinnedShortcuts: List<String> = emptyList(),
    val compressFormat: ArchiveFormat = ArchiveFormat.SEVEN_Z,
    val compressLevel: Int = 5,
)

internal fun normalizeShortcutPath(path: String): String {
    val trimmed = path.trim()
    if (trimmed == "/") return "/"
    return trimmed.trimEnd('/')
}

internal fun AppSettings.isShortcutPinned(path: String): Boolean {
    val target = normalizeShortcutPath(path)
    return target.isNotEmpty() && pinnedShortcuts.any { normalizeShortcutPath(it) == target }
}

internal fun AppSettings.withToggledPinnedShortcut(path: String): AppSettings {
    val target = normalizeShortcutPath(path)
    if (target.isEmpty()) return this
    val remaining = pinnedShortcuts.filterNot { normalizeShortcutPath(it) == target }
    val updated = if (remaining.size < pinnedShortcuts.size) remaining else remaining + target
    return copy(pinnedShortcuts = updated)
}

/** Tiny SharedPreferences-backed store; avoids pulling in DataStore for simple settings. */
class SettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences("zibzip_settings", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        if (next == _settings.value) return
        _settings.value = next
        prefs.edit()
            .putString(KEY_THEME, next.theme.name)
            .putBoolean(KEY_DYNAMIC, next.dynamicColor)
            .putBoolean(KEY_BLUR, next.blur)
            .putString(KEY_FOLDER_LAYOUT, next.folderLayout.name)
            .putString(KEY_ITEM_SIZE, next.itemSize.name)
            .putBoolean(KEY_HIDDEN, next.showHidden)
            .putString(KEY_SORT_FIELD, next.sort.field.name)
            .putBoolean(KEY_SORT_ASC, next.sort.ascending)
            .putBoolean(KEY_FOLDERS_FIRST, next.sort.foldersFirst)
            .putBoolean(KEY_USE_TRASH, next.useTrash)
            .putBoolean(KEY_SHOW_PARENT_FOLDER, next.showParentFolder)
            .putBoolean(KEY_KEEP_SCREEN_ON, next.keepScreenOn)
            .putBoolean(KEY_AUTO_CHECK_UPDATES, next.autoCheckUpdates)
            .putString(KEY_PINNED_SHORTCUTS, Json.encodeToString(next.pinnedShortcuts))
            .putString(KEY_COMPRESS_FORMAT, next.compressFormat.name)
            .putInt(KEY_COMPRESS_LEVEL, next.compressLevel)
            .apply()
    }

    private fun read(): AppSettings = AppSettings(
        theme = enumOr(prefs.getString(KEY_THEME, null), ThemeMode.System),
        dynamicColor = prefs.getBoolean(KEY_DYNAMIC, true),
        blur = prefs.getBoolean(KEY_BLUR, true),
        folderLayout = enumOr(prefs.getString(KEY_FOLDER_LAYOUT, null), FolderLayout.List),
        itemSize = enumOr(prefs.getString(KEY_ITEM_SIZE, null), ItemSize.Medium),
        showHidden = prefs.getBoolean(KEY_HIDDEN, false),
        sort = SortOption(
            field = enumOr(prefs.getString(KEY_SORT_FIELD, null), SortField.Name),
            ascending = prefs.getBoolean(KEY_SORT_ASC, true),
            foldersFirst = prefs.getBoolean(KEY_FOLDERS_FIRST, true),
        ),
        useTrash = prefs.getBoolean(KEY_USE_TRASH, false),
        showParentFolder = prefs.getBoolean(KEY_SHOW_PARENT_FOLDER, true),
        keepScreenOn = prefs.getBoolean(KEY_KEEP_SCREEN_ON, false),
        autoCheckUpdates = prefs.getBoolean(KEY_AUTO_CHECK_UPDATES, true),
        pinnedShortcuts = prefs.getString(KEY_PINNED_SHORTCUTS, null)?.let { raw ->
            runCatching { Json.decodeFromString<List<String>>(raw) }.getOrNull()
        }.orEmpty().map(::normalizeShortcutPath).filter { it.isNotEmpty() }.distinct(),
        compressFormat = enumOr(prefs.getString(KEY_COMPRESS_FORMAT, null), ArchiveFormat.SEVEN_Z),
        compressLevel = prefs.getInt(KEY_COMPRESS_LEVEL, 5).coerceIn(0, 9),
    )

    private inline fun <reified T : Enum<T>> enumOr(name: String?, default: T): T =
        name?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: default

    private companion object {
        const val KEY_THEME = "theme"
        const val KEY_DYNAMIC = "dynamic_color"
        const val KEY_BLUR = "blur"
        const val KEY_FOLDER_LAYOUT = "folder_layout"
        const val KEY_ITEM_SIZE = "item_size"
        const val KEY_HIDDEN = "show_hidden"
        const val KEY_SORT_FIELD = "sort_field"
        const val KEY_SORT_ASC = "sort_asc"
        const val KEY_FOLDERS_FIRST = "folders_first"
        const val KEY_USE_TRASH = "use_trash"
        const val KEY_SHOW_PARENT_FOLDER = "show_parent_folder"
        const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        const val KEY_AUTO_CHECK_UPDATES = "auto_check_updates"
        const val KEY_PINNED_SHORTCUTS = "pinned_shortcuts"
        const val KEY_COMPRESS_FORMAT = "compress_format"
        const val KEY_COMPRESS_LEVEL = "compress_level"
    }
}
