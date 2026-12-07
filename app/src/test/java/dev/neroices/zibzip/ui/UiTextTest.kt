package dev.neroices.zibzip.ui

import dev.neroices.zibzip.R
import dev.neroices.zibzip.domain.FileCategory
import dev.neroices.zibzip.domain.ShizukuAccessReason
import dev.neroices.zibzip.domain.ZibZipException
import org.junit.Assert.assertEquals
import org.junit.Test

class UiTextTest {

    @Test
    fun `toUiText maps ZibZipException variants to expected resources`() {
        assertEquals(
            UiText.res(R.string.error_permission_denied, "/secret"),
            ZibZipException.PermissionDenied("/secret").toUiText(),
        )
        assertEquals(
            UiText.res(R.string.error_shizuku_not_installed),
            ZibZipException.ShizukuRequired("/Android/data", ShizukuAccessReason.NotInstalled, "raw").toUiText(),
        )
        assertEquals(
            UiText.res(R.string.error_shizuku_not_running),
            ZibZipException.ShizukuRequired("/Android/data", ShizukuAccessReason.NotRunning, "raw").toUiText(),
        )
        assertEquals(
            UiText.res(R.string.error_shizuku_permission_required),
            ZibZipException.ShizukuRequired("/Android/data", ShizukuAccessReason.PermissionRequired, "raw").toUiText(),
        )
        assertEquals(
            UiText.res(R.string.error_not_found, "/missing"),
            ZibZipException.NotFound("/missing").toUiText(),
        )
        assertEquals(
            UiText.res(R.string.error_already_exists, "dup.zip"),
            ZibZipException.AlreadyExists("dup.zip").toUiText(),
        )
        assertEquals(
            UiText.res(R.string.error_invalid_name, "bad/name"),
            ZibZipException.InvalidName("bad/name").toUiText(),
        )
        assertEquals(
            UiText.res(R.string.error_insufficient_space),
            ZibZipException.InsufficientSpace(0L, 100L).toUiText(),
        )
        assertEquals(
            UiText.res(R.string.error_insufficient_space_detailed, "2.0 KB", "1.0 KB"),
            ZibZipException.InsufficientSpace(2048L, 1024L).toUiText(),
        )
        assertEquals(
            UiText.res(R.string.error_corrupted_archive, "broken.7z"),
            ZibZipException.CorruptedArchive("broken.7z").toUiText(),
        )
        assertEquals(
            UiText.res(R.string.error_password_required, "secret.zip"),
            ZibZipException.PasswordRequired("secret.zip").toUiText(),
        )
        assertEquals(
            UiText.res(R.string.error_wrong_password, "secret.zip"),
            ZibZipException.WrongPassword("secret.zip").toUiText(),
        )
    }

    @Test
    fun `toUiText handles generic and fallback exceptions`() {
        assertEquals(
            UiText.res(R.string.error_permission_denied_generic),
            SecurityException("denied").toUiText(),
        )
        assertEquals(
            UiText.Dynamic("disk offline"),
            ZibZipException.Io("disk offline").toUiText(),
        )
        assertEquals(
            UiText.res(R.string.error_operation_failed),
            ZibZipException.Unsupported("   ").toUiText(),
        )
        assertEquals(
            UiText.Dynamic("boom"),
            IllegalStateException("boom").toUiText(),
        )
        assertEquals(
            UiText.Dynamic("IllegalStateException"),
            IllegalStateException().toUiText(),
        )
    }

    @Test
    fun `every FileCategory maps to distinct title and empty-state resources`() {
        val categories = FileCategory.entries
        assertEquals(categories.size, categories.map { it.titleRes }.toSet().size)
        assertEquals(categories.size, categories.map { it.emptyTitleRes }.toSet().size)
        assertEquals(categories.size, categories.map { it.emptyMessageRes }.toSet().size)
    }
}
