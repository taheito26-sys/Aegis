package com.taha.aegis.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.ln
import kotlin.math.pow

fun Long.toReadableBytes(): String {
    if (this <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val index = (ln(this.toDouble()) / ln(1024.0)).toInt().coerceIn(0, units.lastIndex)
    val value = this / 1024.0.pow(index)
    return String.format(Locale.US, "%.1f %s", value, units[index])
}

fun Long.toRelativeTime(): String {
    if (this <= 0L) return "never"
    val diff = System.currentTimeMillis() - this
    val minutes = TimeUnit.MILLISECONDS.toMinutes(diff)
    return when {
        minutes < 1 -> "just now"
        minutes < 60 -> "$minutes min ago"
        minutes < 1440 -> "${minutes / 60} h ago"
        else -> "${minutes / 1440} d ago"
    }
}

fun Long.toReportDate(): String =
    SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(this))

fun Int.toPercentLabel(): String = "$this%"
