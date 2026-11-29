package com.example.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

object Formatters {

    fun formatTimestamp(ms: Long, includeMillis: Boolean = true): String {
        val clamped = ms.coerceAtLeast(0L)
        val totalSeconds = clamped / 1000L
        val millis = clamped % 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L

        return if (hours > 0L) {
            if (includeMillis) {
                String.format(Locale.US, "%02d:%02d:%02d.%03d", hours, minutes, seconds, millis)
            } else {
                String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
            }
        } else {
            if (includeMillis) {
                String.format(Locale.US, "%02d:%02d.%03d", minutes, seconds, millis)
            } else {
                String.format(Locale.US, "%02d:%02d", minutes, seconds)
            }
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = bytes / 1024.0
        if (kb < 1.0) return "$bytes B"
        val mb = kb / 1024.0
        if (mb < 1.0) return String.format(Locale.US, "%.1f KB", kb)
        val gb = mb / 1024.0
        if (gb < 1.0) return String.format(Locale.US, "%.2f MB", mb)
        return String.format(Locale.US, "%.2f GB", gb)
    }

    fun resolutionTierLabel(width: Int, height: Int): String {
        val longEdge = max(width, height)
        return when {
            longEdge >= 7400 -> "8K"
            longEdge >= 5800 -> "6K"
            longEdge >= 3600 -> "4K"
            longEdge >= 2400 -> "2K"
            longEdge >= 1800 -> "1080p"
            longEdge >= 1200 -> "720p"
            longEdge > 0 -> "${minOf(width, height)}p"
            else -> "Unknown"
        }
    }

    fun formatDimensions(width: Int, height: Int): String {
        return if (width > 0 && height > 0) "${width} × ${height}" else "Unknown"
    }

    fun formatMegapixels(width: Int, height: Int): String {
        if (width <= 0 || height <= 0) return ""
        val mp = (width.toLong() * height.toLong()) / 1_000_000.0
        return if (mp >= 10.0) {
            String.format(Locale.US, "%.1f MP", mp)
        } else {
            String.format(Locale.US, "%.2f MP", mp)
        }
    }

    fun formatBitrate(bps: Long): String {
        if (bps <= 0L) return "Unknown"
        val mbps = bps / 1_000_000.0
        return if (mbps >= 1.0) {
            String.format(Locale.US, "%.1f Mbps", mbps)
        } else {
            "${(bps / 1000.0).roundToInt()} kbps"
        }
    }

    fun formatFps(fps: Float): String {
        if (fps <= 0f) return "Variable"
        return if (kotlin.math.abs(fps - fps.roundToInt()) < 0.05f) {
            "${fps.roundToInt()} fps"
        } else {
            String.format(Locale.US, "%.2f fps", fps)
        }
    }

    fun formatDate(epochMillis: Long): String {
        val formatter = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
        return formatter.format(Date(epochMillis))
    }

    fun formatDateTime(epochMillis: Long): String {
        val formatter = SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.getDefault())
        return formatter.format(Date(epochMillis))
    }

    fun buildOutputFileName(width: Int, height: Int, nowMillis: Long = System.currentTimeMillis()): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date(nowMillis))
        return "V2I_${stamp}_${width}x${height}.png"
    }

    fun friendlyCodecName(mime: String): String {
        return when (mime.lowercase(Locale.US)) {
            "video/avc" -> "H.264 (AVC)"
            "video/hevc" -> "H.265 (HEVC)"
            "video/x-vnd.on2.vp9" -> "VP9"
            "video/x-vnd.on2.vp8" -> "VP8"
            "video/av01" -> "AV1"
            "video/dolby-vision" -> "Dolby Vision"
            "video/mp4v-es" -> "MPEG-4"
            "video/3gpp" -> "H.263"
            else -> mime.removePrefix("video/").uppercase(Locale.US).ifBlank { "Unknown" }
        }
    }
}
