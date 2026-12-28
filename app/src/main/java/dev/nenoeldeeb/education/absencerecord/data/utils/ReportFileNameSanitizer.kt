package dev.nenoeldeeb.education.absencerecord.data.utils

import kotlinx.datetime.LocalDate

/**
 * Builds filesystem-safe report PNG filenames without platform-specific APIs.
 *
 * Replaces only path-separator and traversal tokens (`/`, `\`, null bytes, and
 * `..`) so spaces and Unicode/Arabic names remain readable, and bounds the name
 * segment to [MAX_NAME_UTF8_BYTES] on whole Unicode code-point boundaries so
 * the full filename stays below the 255-byte `ext4`/`f2fs` component limit.
 */
object ReportFileNameSanitizer {
    const val MAX_NAME_UTF8_BYTES = 200

    fun sanitizeStudentName(studentName: String): String {
        var sanitized =
            buildString(studentName.length) {
                for (ch in studentName) {
                    if (ch == '/' || ch == '\\' || ch == '\u0000') {
                        append('_')
                    } else {
                        append(ch)
                    }
                }
            }
        while (sanitized.contains("..")) {
            sanitized = sanitized.replace("..", "_")
        }
        val nonEmpty = sanitized.ifEmpty { "_" }
        return truncateToUtf8Bytes(nonEmpty, MAX_NAME_UTF8_BYTES).ifEmpty { "_" }
    }

    fun buildReportFileName(
        studentName: String,
        month: LocalDate
    ): String = "calendar_${sanitizeStudentName(studentName)}_$month.png"

    private fun truncateToUtf8Bytes(
        value: String,
        maxBytes: Int
    ): String {
        if (value.encodeToByteArray().size <= maxBytes) return value
        val result = StringBuilder()
        var usedBytes = 0
        var index = 0
        while (index < value.length) {
            val ch = value[index]
            val isSurrogatePair =
                ch.isHighSurrogate() &&
                    index + 1 < value.length &&
                    value[index + 1].isLowSurrogate()
            val step = if (isSurrogatePair) 2 else 1
            val codePointBytes = value.substring(index, index + step).encodeToByteArray().size
            if (usedBytes + codePointBytes > maxBytes) break
            result.appendRange(value, index, index + step)
            usedBytes += codePointBytes
            index += step
        }
        return result.toString()
    }
}