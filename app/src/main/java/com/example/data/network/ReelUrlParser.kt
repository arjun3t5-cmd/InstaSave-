package com.example.data.network

import android.net.Uri
import java.net.InetAddress
import java.util.Locale

data class ParsedReelUrl(
    val normalizedUrl: String,
    val host: String,
    val shortcode: String?,
    val isInstagram: Boolean,
    val isDirectVideo: Boolean,
    val isDirectImage: Boolean
)

object ReelUrlParser {

    private val URL_REGEX = Regex("""https?://[^\s"'<>()]+""", RegexOption.IGNORE_CASE)

    private val INSTAGRAM_HOSTS = setOf(
        "instagram.com",
        "www.instagram.com",
        "m.instagram.com",
        "instagr.am",
        "www.instagr.am"
    )

    private val SHORTCODE_REGEX = Regex(
        """/(?:reel|reels|p|tv|share/reel|share/p)/([A-Za-z0-9_-]{5,32})"""
    )

    private val VIDEO_EXTENSIONS = listOf(".mp4", ".mov", ".webm", ".m4v")
    private val IMAGE_EXTENSIONS = listOf(".jpg", ".jpeg", ".png", ".webp")

    fun extractFirstUrl(rawText: String?): String? {
        if (rawText.isNullOrBlank()) return null
        val match = URL_REGEX.find(rawText.trim())?.value ?: return null
        return match.trimEnd('.', ',', ';', ')', ']', '}')
    }

    fun isSupportedClipboardText(rawText: String?): Boolean {
        val parsed = parse(rawText) ?: return false
        return parsed.isInstagram || parsed.isDirectVideo
    }

    fun parse(rawInput: String?): ParsedReelUrl? {
        val extracted = extractFirstUrl(rawInput) ?: rawInput?.trim()?.takeIf {
            it.startsWith("instagram.com/", ignoreCase = true) ||
                it.startsWith("www.instagram.com/", ignoreCase = true) ||
                it.startsWith("instagr.am/", ignoreCase = true)
        }?.let { "https://$it" } ?: return null

        val upgraded = if (extracted.startsWith("http://", ignoreCase = true)) {
            "https://" + extracted.substring(7)
        } else {
            extracted
        }

        val uri = runCatching { Uri.parse(upgraded) }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true)) return null
        val host = uri.host?.lowercase(Locale.US)?.takeIf { it.isNotBlank() } ?: return null
        if (isDisallowedHost(host)) return null

        val path = uri.path.orEmpty()
        val lowerPath = path.lowercase(Locale.US)
        val isInstagram = INSTAGRAM_HOSTS.contains(host) || host.endsWith(".instagram.com")
        val shortcode = if (isInstagram) {
            SHORTCODE_REGEX.find(path)?.groupValues?.getOrNull(1)
        } else {
            null
        }
        val isDirectVideo = VIDEO_EXTENSIONS.any { lowerPath.endsWith(it) }
        val isDirectImage = IMAGE_EXTENSIONS.any { lowerPath.endsWith(it) }

        if (!isInstagram && !isDirectVideo && !isDirectImage) {
            return null
        }

        val normalizedUrl = if (isInstagram && shortcode != null) {
            if (lowerPath.contains("/p/")) {
                "https://www.instagram.com/p/$shortcode/"
            } else if (lowerPath.contains("/tv/")) {
                "https://www.instagram.com/tv/$shortcode/"
            } else {
                "https://www.instagram.com/reel/$shortcode/"
            }
        } else {
            upgraded
        }

        return ParsedReelUrl(
            normalizedUrl = normalizedUrl,
            host = host,
            shortcode = shortcode,
            isInstagram = isInstagram,
            isDirectVideo = isDirectVideo,
            isDirectImage = isDirectImage
        )
    }

    fun isSafeHttpsUrl(rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank()) return false
        val uri = runCatching { Uri.parse(rawUrl.trim()) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        val host = uri.host?.lowercase(Locale.US) ?: return false
        return !isDisallowedHost(host)
    }

    private fun isDisallowedHost(host: String): Boolean {
        if (host == "localhost" || host == "127.0.0.1" || host == "::1" || host == "0.0.0.0") {
            return true
        }
        if (host.endsWith(".local") || host.endsWith(".internal")) return true
        if (host.matches(Regex("""^\d{1,3}(\.\d{1,3}){3}$"""))) {
            return runCatching {
                val addr = InetAddress.getByName(host)
                addr.isLoopbackAddress ||
                    addr.isSiteLocalAddress ||
                    addr.isLinkLocalAddress ||
                    addr.isAnyLocalAddress
            }.getOrDefault(true)
        }
        return false
    }
}
