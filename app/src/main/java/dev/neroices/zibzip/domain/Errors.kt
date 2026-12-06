package dev.neroices.zibzip.domain

enum class ShizukuAccessReason {
    NotInstalled,
    NotRunning,
    PermissionRequired,
}

/** Typed failures so the UI can show precise, actionable messages. */
sealed class ZibZipException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class PermissionDenied(val path: String) : ZibZipException("Permission denied: $path")
    class ShizukuRequired(
        val path: String,
        val reason: ShizukuAccessReason,
        message: String,
    ) : ZibZipException(message)
    class NotFound(val path: String) : ZibZipException("Not found: $path")
    class AlreadyExists(val name: String) : ZibZipException("\"$name\" already exists")
    class InvalidName(val name: String) : ZibZipException("\"$name\" is not a valid name")
    class InsufficientSpace(val needed: Long, val available: Long) :
        ZibZipException("Not enough free space")
    class CorruptedArchive(val archive: String, cause: Throwable? = null) :
        ZibZipException("\"$archive\" is damaged or not a valid archive", cause)
    class PasswordRequired(val archive: String) : ZibZipException("\"$archive\" is password protected")
    class WrongPassword(val archive: String) : ZibZipException("Wrong password for \"$archive\"")
    class Unsupported(message: String) : ZibZipException(message)
    class Io(message: String, cause: Throwable? = null) : ZibZipException(message, cause)
}
