package dev.neroices.zibzip.ui.fileops

import android.system.Os
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.neroices.zibzip.domain.ArchiveFormat
import kotlinx.coroutines.launch
import java.io.File
import java.text.DateFormat
import java.util.Date

internal val SheetCornerShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
internal val SheetFieldShape = RoundedCornerShape(12.dp)
internal val SheetSegmentInnerShape = RoundedCornerShape(9.dp)
internal val SheetButtonShape = RoundedCornerShape(12.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FileOpBottomSheet(
    title: String,
    subtitle: String?,
    onDismiss: () -> Unit,
    footer: @Composable ColumnScope.(dismissAndThen: (() -> Unit) -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    dismissible: Boolean = true,
    headerLeading: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    var programmaticHide by remember { mutableStateOf(false) }
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        confirmValueChange = { next -> dismissible || programmaticHide || next != SheetValue.Hidden },
    )
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme

    val dismissAndThen: (() -> Unit) -> Unit = { onComplete ->
        if (!programmaticHide) {
            programmaticHide = true
            scope.launch {
                sheetState.hide()
            }.invokeOnCompletion {
                onComplete()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (dismissible) onDismiss() },
        sheetState = sheetState,
        sheetMaxWidth = 440.dp,
        shape = SheetCornerShape,
        containerColor = cs.surfaceContainerLow,
        sheetGesturesEnabled = dismissible,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = dismissible),
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                width = 32.dp,
                height = 4.dp,
                color = cs.outlineVariant.copy(alpha = 0.7f),
            )
        },
    ) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 24.dp),
        ) {
            if (headerLeading != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    headerLeading()
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 20.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = cs.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                color = cs.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = cs.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        color = cs.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                content = content,
            )

            Spacer(Modifier.height(16.dp))
            footer(dismissAndThen)
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
internal fun SheetSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge.copy(
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(top = 16.dp, bottom = 8.dp),
    )
}

@Composable
internal fun SheetRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    subtitleTextDirection: TextDirection = TextDirection.Content,
    leadingIcon: ImageVector? = null,
    leadingTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    trailingText: String? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    showDivider: Boolean = true,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    Column(modifier = modifier.fillMaxWidth()) {
        if (showDivider) {
            HorizontalDivider(thickness = 1.dp, color = cs.outlineVariant.copy(alpha = 0.45f))
        }
        val rowModifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .let { base ->
                if (onClick != null) {
                    base
                        .clip(SheetFieldShape)
                        .clickable(enabled = enabled, onClick = onClick)
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                } else {
                    base
                        .heightIn(min = 48.dp)
                        .padding(vertical = 8.dp)
                }
            }
            .alpha(if (enabled) 1f else 0.45f)
        Row(
            modifier = rowModifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = leadingTint,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = cs.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(textDirection = subtitleTextDirection),
                        color = cs.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (trailingContent != null) {
                trailingContent()
            } else if (!trailingText.isNullOrEmpty()) {
                Text(
                    text = trailingText,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = cs.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun SheetCheckboxRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true,
    showDivider: Boolean = true,
) {
    val cs = MaterialTheme.colorScheme
    Column(modifier = modifier.fillMaxWidth()) {
        if (showDivider) {
            HorizontalDivider(thickness = 1.dp, color = cs.outlineVariant.copy(alpha = 0.45f))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp)
                .clip(SheetFieldShape)
                .toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Checkbox,
                    onValueChange = onCheckedChange,
                )
                .heightIn(min = 48.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .alpha(if (enabled) 1f else 0.45f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyLarge,
                    color = cs.onSurface,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
internal fun SheetRadioRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    subtitleTextDirection: TextDirection = TextDirection.Content,
    showDivider: Boolean = true,
) {
    val cs = MaterialTheme.colorScheme
    Column(modifier = modifier.fillMaxWidth()) {
        if (showDivider) {
            HorizontalDivider(thickness = 1.dp, color = cs.outlineVariant.copy(alpha = 0.45f))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp)
                .clip(SheetFieldShape)
                .selectable(
                    selected = selected,
                    role = Role.RadioButton,
                    onClick = onClick,
                )
                .heightIn(min = 48.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RadioButton(
                selected = selected,
                onClick = null,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .animateContentSize(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    ),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyLarge,
                    color = cs.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(textDirection = subtitleTextDirection),
                        color = cs.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
internal fun <T> SheetSegmentedControl(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, cs.outlineVariant.copy(alpha = 0.65f), SheetFieldShape)
            .clip(SheetFieldShape)
            .padding(3.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            val bg by animateColorAsState(
                targetValue = if (isSelected) cs.secondaryContainer else Color.Transparent,
                animationSpec = tween(durationMillis = 160),
                label = "segmentBg",
            )
            val fg by animateColorAsState(
                targetValue = if (isSelected) cs.onSecondaryContainer else cs.onSurface,
                animationSpec = tween(durationMillis = 160),
                label = "segmentFg",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(SheetSegmentInnerShape)
                    .background(bg)
                    .selectable(
                        selected = isSelected,
                        role = Role.RadioButton,
                        onClick = { onSelect(value) },
                    )
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun SheetTextField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    errorText: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onKeyboardAction: (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val borderColor by animateColorAsState(
        targetValue = when {
            errorText != null -> cs.error
            focused -> cs.primary
            else -> cs.outline.copy(alpha = 0.7f)
        },
        animationSpec = tween(durationMillis = 150),
        label = "fieldBorder",
    )
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .border(if (focused || errorText != null) 1.5.dp else 1.dp, borderColor, SheetFieldShape)
                .clip(SheetFieldShape)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (label != null) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (errorText != null) cs.error else cs.onSurfaceVariant,
                    )
                }
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    if (state.text.isEmpty() && placeholder != null) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyLarge,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        state = state,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = cs.onSurface),
                        cursorBrush = SolidColor(cs.primary),
                        keyboardOptions = keyboardOptions,
                        onKeyboardAction = onKeyboardAction?.let { action -> KeyboardActionHandler { action() } },
                        interactionSource = interactionSource,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        if (errorText != null) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodySmall,
                color = cs.error,
                modifier = Modifier.padding(start = 12.dp, top = 4.dp),
            )
        }
    }
}

@Composable
internal fun SheetPasswordField(
    state: TextFieldState,
    showPassword: Boolean,
    toggleLabel: String,
    onToggleVisibility: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    errorText: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onKeyboardAction: (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val borderColor by animateColorAsState(
        targetValue = when {
            errorText != null -> cs.error
            focused -> cs.primary
            else -> cs.outline.copy(alpha = 0.7f)
        },
        animationSpec = tween(durationMillis = 150),
        label = "passwordBorder",
    )
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .border(if (focused || errorText != null) 1.5.dp else 1.dp, borderColor, SheetFieldShape)
                .clip(SheetFieldShape)
                .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (label != null) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (errorText != null) cs.error else cs.onSurfaceVariant,
                    )
                }
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    if (state.text.isEmpty() && placeholder != null) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyLarge,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicSecureTextField(
                        state = state,
                        textObfuscationMode = if (showPassword) {
                            TextObfuscationMode.Visible
                        } else {
                            TextObfuscationMode.RevealLastTyped
                        },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = cs.onSurface),
                        cursorBrush = SolidColor(cs.primary),
                        keyboardOptions = keyboardOptions,
                        onKeyboardAction = onKeyboardAction?.let { action -> KeyboardActionHandler { action() } },
                        interactionSource = interactionSource,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            TextButton(
                onClick = onToggleVisibility,
                modifier = Modifier.heightIn(min = 48.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
            ) {
                Text(
                    text = toggleLabel,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
        if (errorText != null) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodySmall,
                color = cs.error,
                modifier = Modifier.padding(start = 12.dp, top = 4.dp),
            )
        }
    }
}

@Composable
internal fun SheetActionBar(
    secondaryLabel: String,
    onSecondaryClick: () -> Unit,
    primaryLabel: String,
    onPrimaryClick: () -> Unit,
    modifier: Modifier = Modifier,
    primaryEnabled: Boolean = true,
    secondaryEnabled: Boolean = true,
    primaryDestructive: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    val primaryBg by animateColorAsState(
        targetValue = if (primaryDestructive) cs.error else cs.primary,
        animationSpec = tween(durationMillis = 180),
        label = "primaryBtnBg",
    )
    val primaryFg by animateColorAsState(
        targetValue = if (primaryDestructive) cs.onError else cs.onPrimary,
        animationSpec = tween(durationMillis = 180),
        label = "primaryBtnFg",
    )
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(
            onClick = onSecondaryClick,
            enabled = secondaryEnabled,
            shape = SheetButtonShape,
            border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.75f)),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp),
        ) {
            Text(
                text = secondaryLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Button(
            onClick = onPrimaryClick,
            enabled = primaryEnabled,
            shape = SheetButtonShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = primaryBg,
                contentColor = primaryFg,
            ),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp),
        ) {
            Text(
                text = primaryLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

internal fun swapArchiveExtension(
    currentName: String,
    oldFormat: ArchiveFormat,
    newFormat: ArchiveFormat,
): String {
    val trimmed = currentName.trim()
    if (trimmed.isEmpty()) return newFormat.primarySuffix
    val strippedFromOld = oldFormat.stripSuffix(trimmed)
    val base = if (strippedFromOld != trimmed) {
        strippedFromOld
    } else {
        ArchiveFormat.detect(trimmed)?.stripSuffix(trimmed) ?: trimmed
    }
    return base + newFormat.primarySuffix
}

internal fun validateArchiveFileName(name: String, format: ArchiveFormat): Boolean {
    val trimmed = name.trim()
    if (trimmed.isEmpty() || trimmed.length > 255) return false
    if ('/' in trimmed || '\u0000' in trimmed) return false
    if (trimmed == "." || trimmed == "..") return false
    val stem = format.stripSuffix(trimmed)
    return stem.isNotBlank() && stem != "." && stem != ".."
}

internal fun formatUnixMode(mode: Int): String {
    val bits = intArrayOf(
        0b100_000_000, 0b010_000_000, 0b001_000_000,
        0b000_100_000, 0b000_010_000, 0b000_001_000,
        0b000_000_100, 0b000_000_010, 0b000_000_001,
    )
    val chars = charArrayOf('r', 'w', 'x', 'r', 'w', 'x', 'r', 'w', 'x')
    return buildString(9) {
        for (i in bits.indices) {
            append(if (mode and bits[i] != 0) chars[i] else '-')
        }
    }
}

internal fun readFilePermissions(path: String): String {
    val posix = runCatching {
        val stat = Os.lstat(path)
        formatUnixMode(stat.st_mode and 0x1FF)
    }.getOrNull()
    if (posix != null) return posix
    val file = File(path)
    if (!file.exists()) return "---------"
    val r = if (file.canRead()) 'r' else '-'
    val w = if (file.canWrite()) 'w' else '-'
    val x = if (file.canExecute()) 'x' else '-'
    return "$r$w${x}------"
}

internal fun formatEtaSeconds(done: Long, total: Long, speedBytesPerSec: Long): String? {
    if (total <= 0L || done >= total || speedBytesPerSec <= 0L) return null
    val remainingBytes = total - done
    val seconds = ((remainingBytes + speedBytesPerSec - 1) / speedBytesPerSec).coerceAtLeast(1L)
    return when {
        seconds < 60L -> "${seconds} s"
        seconds < 3600L -> "${seconds / 60} min ${seconds % 60} s"
        else -> "${seconds / 3600} h ${(seconds % 3600) / 60} min"
    }
}

@Composable
internal fun rememberFormattedDate(millis: Long): String {
    val locale = LocalLocale.current.platformLocale
    return remember(millis, locale) {
        if (millis <= 0L) "" else DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(Date(millis))
    }
}

@Composable
internal fun rememberFormattedDateTime(millis: Long): String {
    val locale = LocalLocale.current.platformLocale
    return remember(millis, locale) {
        if (millis <= 0L) "" else DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale).format(Date(millis))
    }
}
