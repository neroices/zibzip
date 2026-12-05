package dev.neroices.zibzip.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val EMULATED_ROOT_REGEX = Regex("^/storage/emulated/\\d+$")
private val EXTERNAL_VOLUME_ROOT_REGEX = Regex("^/storage/([^/]+)$")
private val ANDROID_PACKAGE_BUCKETS = setOf("media", "data", "obb")
private val PACKAGE_NAME_REGEX = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+$")

internal fun androidPackageNameForFolder(path: String?): String? {
    if (path.isNullOrBlank()) return null
    val clean = path.trimEnd('/')
    val packageName = clean.substringAfterLast('/', "")
    if (!PACKAGE_NAME_REGEX.matches(packageName)) return null
    val bucketDir = clean.substringBeforeLast('/', "")
    val bucket = bucketDir.substringAfterLast('/', "").lowercase()
    if (bucket !in ANDROID_PACKAGE_BUCKETS) return null
    val androidDir = bucketDir.substringBeforeLast('/', "")
    if (androidDir.substringAfterLast('/', "").lowercase() != "android") return null
    val volumeRoot = androidDir.substringBeforeLast('/', "")
    return if (isStorageRootPath(volumeRoot)) packageName else null
}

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
    appIcon: Bitmap? = null,
    iconSize: Dp = 20.dp,
    folderWithBadgeSize: Dp = 28.dp,
    badgeSize: Dp = 12.dp,
    folderWithAppSize: Dp = 24.dp,
    appBadgeSize: Dp = 18.dp,
) {
    when {
        appIcon != null -> {
            Box(modifier = Modifier.fillMaxSize()) {
                Icon(
                    imageVector = Icons.Rounded.Folder,
                    contentDescription = null,
                    tint = visual.content,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(folderWithAppSize),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(1.5.dp)
                        .size(appBadgeSize)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(1.5.dp),
                ) {
                    Image(
                        bitmap = appIcon.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(4.dp)),
                    )
                }
            }
        }

        badgeIcon != null -> {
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

        else -> {
            Icon(
                imageVector = visual.icon,
                contentDescription = null,
                tint = visual.content,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}
