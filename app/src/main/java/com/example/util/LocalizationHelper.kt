package com.example.util

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.example.R
import com.google.firebase.Timestamp
import java.util.Locale
import kotlin.math.abs

val LocalAppLanguage = compositionLocalOf { "en" }
val LocalAppResources = compositionLocalOf<Resources?> { null }

@Composable
fun rememberLocalizedResources(languageCode: String): Resources {
    val context = LocalContext.current
    return remember(context, languageCode) {
        val locale = if (languageCode == "hi") Locale("hi", "IN") else Locale.ENGLISH
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        context.createConfigurationContext(config).resources
    }
}

@Composable
@ReadOnlyComposable
fun tr(@StringRes id: Int): String {
    val customRes = LocalAppResources.current
    return customRes?.getString(id) ?: LocalContext.current.getString(id)
}

fun Context.localizedResources(languageCode: String): Resources {
    val locale = if (languageCode == "hi") Locale("hi", "IN") else Locale.ENGLISH
    val config = Configuration(resources.configuration)
    config.setLocale(locale)
    return createConfigurationContext(config).resources
}

@Composable
@ReadOnlyComposable
fun categoryDisplayName(category: String): String = when (category) {
    "All" -> tr(R.string.cat_all)
    "Entertainment" -> tr(R.string.cat_entertainment)
    "Music" -> tr(R.string.cat_music)
    "Gaming" -> tr(R.string.cat_gaming)
    "Education" -> tr(R.string.cat_education)
    "Tech" -> tr(R.string.cat_tech)
    "Vlogs" -> tr(R.string.cat_vlogs)
    "Sports" -> tr(R.string.cat_sports)
    "News" -> tr(R.string.cat_news)
    "Comedy" -> tr(R.string.cat_comedy)
    "Cinema" -> tr(R.string.cat_cinema)
    else -> category
}

fun formatCompactCount(count: Long): String {
    val safe = count.coerceAtLeast(0L)
    return when {
        safe >= 1_000_000_000L -> String.format(Locale.US, "%.1fB", safe / 1_000_000_000.0)
        safe >= 1_000_000L -> String.format(Locale.US, "%.1fM", safe / 1_000_000.0)
        safe >= 1_000L -> String.format(Locale.US, "%.1fK", safe / 1_000.0)
        else -> safe.toString()
    }
}

fun formatDuration(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val h = safe / 3600
    val m = (safe % 3600) / 60
    val s = safe % 60
    return if (h > 0) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%d:%02d", m, s)
    }
}

fun formatRelativeTime(timestamp: Timestamp?, languageCode: String): String {
    val ts = timestamp ?: return if (languageCode == "hi") "अभी" else "Just now"
    val diffSec = abs((System.currentTimeMillis() - ts.toDate().time) / 1000L)
    val hi = languageCode == "hi"
    return when {
        diffSec < 60 -> if (hi) "अभी" else "Just now"
        diffSec < 3600 -> {
            val m = diffSec / 60
            if (hi) "${m} मि. पहले" else "${m}m ago"
        }
        diffSec < 86400 -> {
            val h = diffSec / 3600
            if (hi) "${h} घं. पहले" else "${h}h ago"
        }
        diffSec < 2592000 -> {
            val d = diffSec / 86400
            if (hi) "${d} दिन पहले" else "${d}d ago"
        }
        diffSec < 31536000 -> {
            val mo = diffSec / 2592000
            if (hi) "${mo} माह पहले" else "${mo}mo ago"
        }
        else -> {
            val y = diffSec / 31536000
            if (hi) "${y} वर्ष पहले" else "${y}y ago"
        }
    }
}

fun isSafePlayableUrl(url: String): Boolean {
    val trimmed = url.trim()
    return trimmed.isNotEmpty() &&
        trimmed.length <= 1000 &&
        (trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("content://", ignoreCase = true))
}

fun isSafeImageUrl(url: String): Boolean {
    val trimmed = url.trim()
    return trimmed.isEmpty() ||
        (trimmed.length <= 1000 &&
            (trimmed.startsWith("https://", ignoreCase = true) ||
                trimmed.startsWith("content://", ignoreCase = true)))
}
