package dev.neroices.zibzip.domain

/** Identifies storage roots and restricted Android/data or Android/obb subtrees. */
object ProtectedStoragePaths {
    private val EMULATED_ROOT_REGEX = Regex("^/storage/emulated/\\d+$")
    private val EXTERNAL_VOLUME_ROOT_REGEX = Regex("^/storage/([^/]+)$")
    private val RESTRICTED_BUCKETS = setOf("data", "obb")

    fun isStorageRoot(path: String): Boolean {
        val clean = path.trimEnd('/')
        if (clean == "/sdcard" || clean == "/mnt/sdcard") return true
        if (EMULATED_ROOT_REGEX.matches(clean)) return true
        val volumeMatch = EXTERNAL_VOLUME_ROOT_REGEX.matchEntire(clean) ?: return false
        val name = volumeMatch.groupValues[1]
        return name != "emulated" && name != "self"
    }

    /**
     * Returns true when [path] is `<volumeRoot>/Android/data` or `<volumeRoot>/Android/obb`
     * or any descendant inside them.
     */
    fun isRestrictedAndroidPath(path: String): Boolean {
        val clean = path.trimEnd('/')
        if (clean.isEmpty()) return false

        val segments = clean.split('/')
        for (i in 1 until segments.size - 1) {
            if (!segments[i].equals("android", ignoreCase = true)) continue
            val bucket = segments[i + 1].lowercase()
            if (bucket !in RESTRICTED_BUCKETS) continue
            val rootPrefix = segments.take(i).joinToString("/")
            if (isStorageRoot(rootPrefix)) return true
        }
        return false
    }

    /** Returns true when moving [destDir] depends on a restricted Android/data or obb location. */
    fun touchesRestrictedAndroidPath(paths: Iterable<String>): Boolean =
        paths.any { isRestrictedAndroidPath(it) }
}
