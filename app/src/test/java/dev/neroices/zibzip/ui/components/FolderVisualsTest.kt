package dev.neroices.zibzip.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderVisualsTest {

    @Test
    fun isStorageRootPath_recognizesInternalAndRemovableRoots() {
        assertTrue(isStorageRootPath("/storage/emulated/0"))
        assertTrue(isStorageRootPath("/storage/emulated/10/"))
        assertTrue(isStorageRootPath("/storage/1A2B-3C4D"))
        assertTrue(isStorageRootPath("/sdcard"))
        assertFalse(isStorageRootPath("/storage/emulated"))
        assertFalse(isStorageRootPath("/storage/self"))
        assertFalse(isStorageRootPath("/storage/emulated/0/Download"))
    }

    @Test
    fun specialFolderBadgeIcon_matchesRootFoldersAndKnownSystemSubfolders() {
        assertEquals(Icons.Rounded.Alarm, specialFolderBadgeIcon("Alarms", "/storage/emulated/0/Alarms"))
        assertEquals(Icons.Rounded.Android, specialFolderBadgeIcon("Android", "/storage/emulated/0/Android"))
        assertEquals(Icons.Rounded.PhotoCamera, specialFolderBadgeIcon("DCIM", "/storage/1A2B-3C4D/DCIM"))
        assertEquals(Icons.Rounded.Description, specialFolderBadgeIcon("Documents", "/storage/emulated/0/Documents"))
        assertEquals(Icons.Rounded.Download, specialFolderBadgeIcon("Download", "/storage/emulated/0/Download"))
        assertEquals(Icons.Rounded.Download, specialFolderBadgeIcon("Downloads", "/sdcard/Downloads"))
        assertEquals(Icons.Rounded.Movie, specialFolderBadgeIcon("Movies", "/storage/emulated/0/Movies"))
        assertEquals(Icons.Rounded.MusicNote, specialFolderBadgeIcon("Music", "/storage/emulated/0/Music"))
        assertEquals(Icons.Rounded.Notifications, specialFolderBadgeIcon("Notifications", "/storage/emulated/0/Notifications"))
        assertEquals(Icons.Rounded.PhotoLibrary, specialFolderBadgeIcon("Pictures", "/storage/emulated/0/Pictures"))
        assertEquals(Icons.Rounded.Podcasts, specialFolderBadgeIcon("Podcasts", "/storage/emulated/0/Podcasts"))
        assertEquals(Icons.Rounded.Mic, specialFolderBadgeIcon("Recordings", "/storage/emulated/0/Recordings"))
        assertEquals(Icons.Rounded.LibraryMusic, specialFolderBadgeIcon("Ringtones", "/storage/emulated/0/Ringtones"))
        assertEquals(Icons.Rounded.SettingsBackupRestore, specialFolderBadgeIcon("Backup", "/storage/emulated/0/Backup"))
        assertEquals(Icons.Rounded.SettingsBackupRestore, specialFolderBadgeIcon("Backups", "/storage/emulated/0/Backups"))
        assertNull(specialFolderBadgeIcon("TWRP", "/storage/emulated/0/TWRP"))

        assertEquals(Icons.Rounded.Screenshot, specialFolderBadgeIcon("Screenshots", "/storage/emulated/0/Pictures/Screenshots"))
        assertEquals(Icons.Rounded.Apps, specialFolderBadgeIcon("data", "/storage/emulated/0/Android/data"))
        assertEquals(Icons.Rounded.PermMedia, specialFolderBadgeIcon("media", "/storage/emulated/0/Android/media"))
        assertEquals(Icons.Rounded.VideogameAsset, specialFolderBadgeIcon("obb", "/storage/emulated/0/Android/obb"))
    }

    @Test
    fun specialFolderBadgeIcon_ignoresNestedUserFolders() {
        assertNull(specialFolderBadgeIcon("Documents", "/storage/emulated/0/Work/Documents"))
        assertNull(specialFolderBadgeIcon("Download", "/storage/emulated/0/Temp/Download"))
        assertNull(specialFolderBadgeIcon("Projects", "/storage/emulated/0/Projects"))
        assertNull(specialFolderBadgeIcon("Download", null))
    }

    @Test
    fun androidPackageNameForFolder_recognizesPackageDirectories() {
        assertEquals("com.whatsapp", androidPackageNameForFolder("/storage/emulated/0/Android/media/com.whatsapp"))
        assertEquals("org.telegram.messenger", androidPackageNameForFolder("/storage/emulated/0/Android/data/org.telegram.messenger/"))
        assertEquals("com.example.game_hd", androidPackageNameForFolder("/storage/1A2B-3C4D/Android/obb/com.example.game_hd"))

        assertNull(androidPackageNameForFolder("/storage/emulated/0/Android/media/com.whatsapp/WhatsApp"))
        assertNull(androidPackageNameForFolder("/storage/emulated/0/Android/media/.nomedia"))
        assertNull(androidPackageNameForFolder("/storage/emulated/0/Work/Android/media/com.whatsapp"))
        assertNull(androidPackageNameForFolder("/storage/emulated/0/Android/media"))
        assertNull(androidPackageNameForFolder(null))
    }

    @Test
    fun appFolderPackageResolution_handlesBackupAppsAndIgnoresSystemNames() {
        assertEquals("swiftbackup", appFolderLookupKey("/storage/emulated/0/SwiftBackup"))
        assertEquals("databackup", appFolderLookupKey("/storage/emulated/0/DataBackup"))
        assertEquals(
            listOf("org.swiftapps.swiftbackup"),
            appPackageCandidatesForFolder("/storage/emulated/0/SwiftBackup"),
        )
        assertTrue(
            appPackageCandidatesForFolder("/storage/emulated/0/DataBackup")
                .containsAll(listOf("com.xayah.databackup", "com.xayah.databackup.foss")),
        )

        assertNull(appFolderLookupKey("/storage/emulated/0/Backup"))
        assertNull(appFolderLookupKey("/storage/emulated/0/TWRP"))
        assertNull(appFolderLookupKey("/storage/emulated/0/Files"))
        assertNull(appFolderLookupKey("/storage/emulated/0/Work/SwiftBackup"))
    }
}
