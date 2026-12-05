package dev.neroices.zibzip.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtectedStoragePathsTest {

    @Test
    fun isStorageRoot_identifiesPrimarySdcardAndExternalVolumes() {
        assertTrue(ProtectedStoragePaths.isStorageRoot("/storage/emulated/0"))
        assertTrue(ProtectedStoragePaths.isStorageRoot("/storage/emulated/10/"))
        assertTrue(ProtectedStoragePaths.isStorageRoot("/sdcard"))
        assertTrue(ProtectedStoragePaths.isStorageRoot("/mnt/sdcard"))
        assertTrue(ProtectedStoragePaths.isStorageRoot("/storage/1234-ABCD"))

        assertFalse(ProtectedStoragePaths.isStorageRoot("/storage/emulated"))
        assertFalse(ProtectedStoragePaths.isStorageRoot("/storage/self"))
        assertFalse(ProtectedStoragePaths.isStorageRoot("/storage/emulated/0/Android"))
    }

    @Test
    fun isRestrictedAndroidPath_matchesDataAndObbTreesOnly() {
        assertTrue(ProtectedStoragePaths.isRestrictedAndroidPath("/storage/emulated/0/Android/data"))
        assertTrue(ProtectedStoragePaths.isRestrictedAndroidPath("/storage/emulated/0/Android/data/"))
        assertTrue(ProtectedStoragePaths.isRestrictedAndroidPath("/storage/emulated/0/Android/data/com.example/files/log.txt"))
        assertTrue(ProtectedStoragePaths.isRestrictedAndroidPath("/storage/emulated/0/Android/obb"))
        assertTrue(ProtectedStoragePaths.isRestrictedAndroidPath("/storage/emulated/0/Android/obb/com.game/main.obb"))
        assertTrue(ProtectedStoragePaths.isRestrictedAndroidPath("/sdcard/Android/data/com.app"))
        assertTrue(ProtectedStoragePaths.isRestrictedAndroidPath("/storage/ABCD-1234/Android/obb/com.app"))

        assertFalse(ProtectedStoragePaths.isRestrictedAndroidPath("/storage/emulated/0/Android"))
        assertFalse(ProtectedStoragePaths.isRestrictedAndroidPath("/storage/emulated/0/Android/media"))
        assertFalse(ProtectedStoragePaths.isRestrictedAndroidPath("/storage/emulated/0/Android/media/com.whatsapp"))
        assertFalse(ProtectedStoragePaths.isRestrictedAndroidPath("/storage/emulated/0/Download"))
        assertFalse(ProtectedStoragePaths.isRestrictedAndroidPath("/storage/emulated/0/Download/Android/data"))
        assertFalse(ProtectedStoragePaths.isRestrictedAndroidPath("/storage/emulated/0/MyFolder/data"))
    }
}
