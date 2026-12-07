package dev.neroices.zibzip.ui

import android.content.Context
import android.content.res.Resources
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import dev.neroices.zibzip.R
import dev.neroices.zibzip.domain.FileCategory
import dev.neroices.zibzip.domain.ShizukuAccessReason
import dev.neroices.zibzip.domain.SortField
import dev.neroices.zibzip.domain.ZibZipException
import dev.neroices.zibzip.domain.formatSize

@Immutable
sealed interface UiText {
    @Immutable
    data class Dynamic(val value: String) : UiText

    @Immutable
    data class Resource(
        @param:StringRes @get:StringRes val resId: Int,
        val args: List<Any> = emptyList(),
    ) : UiText

    @Immutable
    data class Plural(
        @param:PluralsRes @get:PluralsRes val resId: Int,
        val count: Int,
        val args: List<Any> = emptyList(),
    ) : UiText

    companion object {
        fun res(@StringRes resId: Int, vararg args: Any): UiText =
            Resource(resId, args.toList())

        fun plural(@PluralsRes resId: Int, count: Int, vararg args: Any): UiText =
            Plural(resId, count, args.toList())
    }
}

fun UiText.asString(context: Context): String = resolveWith(context.resources)

fun UiText.asString(resources: Resources): String = resolveWith(resources)

@Composable
@ReadOnlyComposable
fun UiText.asString(): String = when (this) {
    is UiText.Dynamic -> value
    is UiText.Resource -> stringResourceWithArgs(resId, args.map { it.resolveComposable() })
    is UiText.Plural -> pluralResourceWithArgs(resId, count, args.map { it.resolveComposable() })
}

fun Context.itemsLabel(count: Int): String = resources.itemsLabel(count)

fun Resources.itemsLabel(count: Int): String =
    getQuantityString(R.plurals.item_count, count, count)

@Composable
@ReadOnlyComposable
fun itemsLabel(count: Int): String =
    pluralStringResource(R.plurals.item_count, count, count)

fun Throwable.toUiText(): UiText = when (this) {
    is ZibZipException.PermissionDenied -> UiText.res(R.string.error_permission_denied, path)
    is ZibZipException.ShizukuRequired -> when (reason) {
        ShizukuAccessReason.NotInstalled -> UiText.res(R.string.error_shizuku_not_installed)
        ShizukuAccessReason.NotRunning -> UiText.res(R.string.error_shizuku_not_running)
        ShizukuAccessReason.PermissionRequired -> UiText.res(R.string.error_shizuku_permission_required)
    }
    is ZibZipException.NotFound -> UiText.res(R.string.error_not_found, path)
    is ZibZipException.AlreadyExists -> UiText.res(R.string.error_already_exists, name)
    is ZibZipException.InvalidName -> UiText.res(R.string.error_invalid_name, name)
    is ZibZipException.InsufficientSpace ->
        if (needed > 0) {
            UiText.res(R.string.error_insufficient_space_detailed, formatSize(needed), formatSize(available))
        } else {
            UiText.res(R.string.error_insufficient_space)
        }
    is ZibZipException.CorruptedArchive -> UiText.res(R.string.error_corrupted_archive, archive)
    is ZibZipException.PasswordRequired -> UiText.res(R.string.error_password_required, archive)
    is ZibZipException.WrongPassword -> UiText.res(R.string.error_wrong_password, archive)
    is ZibZipException -> message?.takeIf { it.isNotBlank() }?.let(UiText::Dynamic)
        ?: UiText.res(R.string.error_operation_failed)
    is SecurityException -> UiText.res(R.string.error_permission_denied_generic)
    else -> message?.takeIf { it.isNotBlank() }?.let(UiText::Dynamic)
        ?: javaClass.simpleName.takeIf { it.isNotBlank() }?.let(UiText::Dynamic)
        ?: UiText.res(R.string.error_unexpected)
}

fun Throwable.userMessage(context: Context): String = toUiText().asString(context.resources)

fun Throwable.userMessage(resources: Resources): String = toUiText().asString(resources)

@get:StringRes
val FileCategory.titleRes: Int
    get() = when (this) {
        FileCategory.Archives -> R.string.category_archives
        FileCategory.Apps -> R.string.category_apps
        FileCategory.Images -> R.string.category_images
        FileCategory.Videos -> R.string.category_videos
        FileCategory.Audio -> R.string.category_audio
        FileCategory.Documents -> R.string.category_documents
    }

@get:StringRes
val FileCategory.emptyTitleRes: Int
    get() = when (this) {
        FileCategory.Archives -> R.string.category_archives_empty_title
        FileCategory.Apps -> R.string.category_apps_empty_title
        FileCategory.Images -> R.string.category_images_empty_title
        FileCategory.Videos -> R.string.category_videos_empty_title
        FileCategory.Audio -> R.string.category_audio_empty_title
        FileCategory.Documents -> R.string.category_documents_empty_title
    }

@get:StringRes
val FileCategory.emptyMessageRes: Int
    get() = when (this) {
        FileCategory.Archives -> R.string.category_archives_empty_message
        FileCategory.Apps -> R.string.category_apps_empty_message
        FileCategory.Images -> R.string.category_images_empty_message
        FileCategory.Videos -> R.string.category_videos_empty_message
        FileCategory.Audio -> R.string.category_audio_empty_message
        FileCategory.Documents -> R.string.category_documents_empty_message
    }

fun FileCategory.label(context: Context): String = context.getString(titleRes)

@Composable
@ReadOnlyComposable
fun FileCategory.label(): String = stringResource(titleRes)

@get:StringRes
val SortField.labelRes: Int
    get() = when (this) {
        SortField.Name -> R.string.sort_field_name
        SortField.Size -> R.string.sort_field_size
        SortField.Date -> R.string.sort_field_date
        SortField.Type -> R.string.sort_field_type
    }

private fun UiText.resolveWith(resources: Resources): String = when (this) {
    is UiText.Dynamic -> value
    is UiText.Resource -> stringFromResources(resources, resId, args.map { it.resolveWith(resources) })
    is UiText.Plural -> pluralFromResources(resources, resId, count, args.map { it.resolveWith(resources) })
}

private fun Any.resolveWith(resources: Resources): Any =
    if (this is UiText) resolveWith(resources) else this

@Composable
@ReadOnlyComposable
private fun Any.resolveComposable(): Any =
    if (this is UiText) asString() else this

// Branch by arity instead of spreading arrays so detekt's SpreadOperator rule stays clean.
private fun stringFromResources(resources: Resources, @StringRes resId: Int, args: List<Any>): String =
    when (args.size) {
        0 -> resources.getString(resId)
        1 -> resources.getString(resId, args[0])
        2 -> resources.getString(resId, args[0], args[1])
        3 -> resources.getString(resId, args[0], args[1], args[2])
        else -> error("Unsupported string format argument count: ${args.size}")
    }

private fun pluralFromResources(
    resources: Resources,
    @PluralsRes resId: Int,
    count: Int,
    args: List<Any>,
): String = when (args.size) {
    0 -> resources.getQuantityString(resId, count)
    1 -> resources.getQuantityString(resId, count, args[0])
    2 -> resources.getQuantityString(resId, count, args[0], args[1])
    else -> error("Unsupported plural format argument count: ${args.size}")
}

@Composable
@ReadOnlyComposable
private fun stringResourceWithArgs(@StringRes resId: Int, args: List<Any>): String =
    when (args.size) {
        0 -> stringResource(resId)
        1 -> stringResource(resId, args[0])
        2 -> stringResource(resId, args[0], args[1])
        3 -> stringResource(resId, args[0], args[1], args[2])
        else -> error("Unsupported string format argument count: ${args.size}")
    }

@Composable
@ReadOnlyComposable
private fun pluralResourceWithArgs(@PluralsRes resId: Int, count: Int, args: List<Any>): String =
    when (args.size) {
        0 -> pluralStringResource(resId, count)
        1 -> pluralStringResource(resId, count, args[0])
        2 -> pluralStringResource(resId, count, args[0], args[1])
        else -> error("Unsupported plural format argument count: ${args.size}")
    }
