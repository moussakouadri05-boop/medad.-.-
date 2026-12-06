package com.medad.reader.domain

/** Formats genuinely supported by this release. */
enum class DocumentFormat(val key: String, val label: String) {
    PDF("pdf", "PDF"),
    TXT("txt", "TXT"),
    UNSUPPORTED("unsupported", "؟");

    companion object {
        fun fromKey(key: String): DocumentFormat = values().firstOrNull { it.key == key } ?: UNSUPPORTED

        fun detect(fileName: String, mimeType: String?): DocumentFormat {
            val ext = fileName.substringAfterLast('.', "").lowercase()
            return when {
                ext == "pdf" -> PDF
                ext == "txt" || ext == "text" -> TXT
                mimeType == "application/pdf" -> PDF
                mimeType == "text/plain" -> TXT
                else -> UNSUPPORTED
            }
        }
    }
}
