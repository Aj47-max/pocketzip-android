package com.pocketzip.app.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

object Formatters {

    fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return "Unknown size"
        if (bytes < 1024L) return "$bytes B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroup = (log10(bytes.toDouble()) / log10(1024.0)).toInt()
            .coerceIn(0, units.lastIndex)
        val value = bytes / 1024.0.pow(digitGroup.toDouble())
        return String.format(Locale.US, "%.1f %s", value, units[digitGroup])
    }

    fun defaultZipFileName(nowMillis: Long = System.currentTimeMillis()): String {
        val formatter = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US)
        return "PocketZip_${formatter.format(Date(nowMillis))}.zip"
    }

    fun stripZipExtension(fileName: String): String {
        return if (fileName.endsWith(".zip", ignoreCase = true)) {
            fileName.dropLast(4)
        } else {
            fileName
        }
    }
}
