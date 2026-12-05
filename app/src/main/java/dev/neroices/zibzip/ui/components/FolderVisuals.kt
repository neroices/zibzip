package dev.neroices.zibzip.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material.icons.rounded.VideogameAsset
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val EMULATED_ROOT_REGEX = Regex("^/storage/emulated/\\d+$")
private val EXTERNAL_VOLUME_ROOT_REGEX = Regex("^/storage/([^/]+)$")

internal fun isStorageRootPath(path: String): Boolean {
    val clean = path.trimEnd('/')
    if (clean == "/sdcard" || clean == "/mnt/sdcard") return true
    if (EMULATED_ROOT_REGEX.matches(clean)) return true
    val volumeMatch = EXTERNAL_VOLUME_ROOT_REGEX.matchEntire(clean) ?: return false
    val name = volumeMatch.groupValues[1]
    return name != "emulated" && name != "self"
}

internal fun specialFolderBadgeIcon(name: String, path: String?): ImageVector? {
    if (path.isNullOrBlank()) return null
    val clean = path.trimEnd('/')
    val parent = clean.substringBeforeLast('/', "")
    val folderName = clean.substringAfterLast('/', name).ifEmpty { name }
    val key = folderName.lowercase()

    if (isStorageRootPath(parent)) {
        return when (key) {
            "alarms" -> Icons.Rounded.Alarm
            "android" -> Icons.Rounded.Android
            "audiobooks" -> Icons.Rounded.AutoStories
            "dcim" -> Icons.Rounded.PhotoCamera
            "documents" -> Icons.Rounded.Description
            "download", "downloads" -> Icons.Rounded.Download
            "movies" -> Icons.Rounded.Movie
            "music" -> Icons.Rounded.MusicNote
            "notifications" -> Icons.Rounded.Notifications
            "pictures" -> Icons.Rounded.PhotoLibrary
            "podcasts" -> Icons.Rounded.Podcasts
            "recordings" -> Icons.Rounded.Mic
            "ringtones" -> Icons.Rounded.LibraryMusic
            "twrp", "backup", "backups" -> Icons.Rounded.SettingsBackupRestore
            ".zibzip_trash", "trash" -> Icons.Rounded.DeleteOutline
            else -> null
        }
    }

    val grandParent = parent.substringBeforeLast('/', "")
    val parentName = parent.substringAfterLast('/').lowercase()
    if (!isStorageRootPath(grandParent)) return null

    return when {
        parentName == "pictures" && key == "screenshots" -> Icons.Rounded.Screenshot
        parentName == "android" && key == "data" -> Icons.Rounded.Apps
        parentName == "android" && key == "media" -> Icons.Rounded.PermMedia
        parentName == "android" && key == "obb" -> Icons.Rounded.VideogameAsset
        else -> null
    }
}

@Composable
internal fun FolderTileIcon(
    visual: KindVisual,
    badgeIcon: ImageVector?,
    iconSize: Dp = 20.dp,
    folderWithBadgeSize: Dp = 24.dp,
    badgeSize: Dp = 11.dp,
) {
    if (badgeIcon == null) {
        Icon(
            imageVector = visual.icon,
            contentDescription = null,
            tint = visual.content,
            modifier = Modifier.size(iconSize),
        )
    } else {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.Folder,
                contentDescription = null,
                tint = visual.content,
                modifier = Modifier.size(folderWithBadgeSize),
            )
            Icon(
                imageVector = badgeIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .padding(top = 3.dp)
                    .size(badgeSize),
            )
        }
    }
}
