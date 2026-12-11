package dev.neroices.zibzip.data

/** Signature sniffing for files whose name or MIME type is missing or unreliable. */
object FileMagic {

    enum class ElfKind { Relocatable, Executable, SharedObject, Core, Other }

    fun sniffExtension(head: ByteArray): String? {
        fun startsWith(vararg signature: Int): Boolean =
            head.size >= signature.size &&
                signature.indices.all { (head[it].toInt() and 0xFF) == signature[it] }

        return when {
            startsWith(0x50, 0x4B, 0x03, 0x04) ||
                startsWith(0x50, 0x4B, 0x05, 0x06) ||
                startsWith(0x50, 0x4B, 0x07, 0x08) -> "zip"
            startsWith(0x37, 0x7A, 0xBC, 0xAF, 0x27, 0x1C) -> "7z"
            startsWith(0x52, 0x61, 0x72, 0x21, 0x1A, 0x07) -> "rar"
            startsWith(0x1F, 0x8B) -> "gz"
            startsWith(0x42, 0x5A, 0x68) -> "bz2"
            startsWith(0xFD, 0x37, 0x7A, 0x58, 0x5A, 0x00) -> "xz"
            startsWith(0x28, 0xB5, 0x2F, 0xFD) -> "zst"
            startsWith(0x25, 0x50, 0x44, 0x46) -> "pdf"
            startsWith(0x7F, 0x45, 0x4C, 0x46) -> "elf"
            startsWith(0xFF, 0xD8, 0xFF) -> "jpg"
            startsWith(0x89, 0x50, 0x4E, 0x47) -> "png"
            startsWith(0x47, 0x49, 0x46, 0x38) -> "gif"
            startsWith(0x66, 0x4C, 0x61, 0x43) -> "flac"
            head.hasAsciiAt(257, "ustar") -> "tar"
            head.hasAsciiAt(0, "RIFF") && head.hasAsciiAt(8, "WEBP") -> "webp"
            head.hasAsciiAt(4, "ftyp") -> "mp4"
            else -> null
        }
    }

    fun elfKind(head: ByteArray): ElfKind? {
        if (head.size < 6) return null
        if ((head[0].toInt() and 0xFF) != 0x7F ||
            head[1] != 'E'.code.toByte() ||
            head[2] != 'L'.code.toByte() ||
            head[3] != 'F'.code.toByte()
        ) {
            return null
        }
        if (head.size < 18) return ElfKind.Other
        val littleEndian = when (head[5].toInt()) {
            1 -> true
            2 -> false
            else -> return ElfKind.Other
        }
        val type = if (littleEndian) {
            (head[16].toInt() and 0xFF) or ((head[17].toInt() and 0xFF) shl 8)
        } else {
            ((head[16].toInt() and 0xFF) shl 8) or (head[17].toInt() and 0xFF)
        }
        return when (type) {
            1 -> ElfKind.Relocatable
            2 -> ElfKind.Executable
            3 -> ElfKind.SharedObject
            4 -> ElfKind.Core
            else -> ElfKind.Other
        }
    }

    private fun ByteArray.hasAsciiAt(offset: Int, value: String): Boolean {
        if (size < offset + value.length) return false
        return value.indices.all { (this[offset + it].toInt() and 0xFF) == value[it].code }
    }
}
