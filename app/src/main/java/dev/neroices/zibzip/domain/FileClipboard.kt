package dev.neroices.zibzip.domain

import androidx.compose.runtime.Immutable

/** Items placed on the app clipboard by Copy / Move, waiting for a Paste. */
@Immutable
data class FileClipboard(val paths: List<String>, val cut: Boolean)
