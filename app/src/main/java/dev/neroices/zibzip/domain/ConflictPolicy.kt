package dev.neroices.zibzip.domain

/** What to do when an extracted file already exists in the destination. */
enum class ConflictPolicy { KeepBoth, Overwrite, Skip, Ask }
