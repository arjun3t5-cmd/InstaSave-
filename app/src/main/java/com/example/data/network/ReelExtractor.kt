package com.example.data.network

import android.net.Uri
import com.example.data.model.ExtractionResult
import com.example.data.model.ResolvedReel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder

class ReelExtractor(private val client: OkHttpClient) {

    companion object {
        private const val DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        private const val MOBILE_UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        private const val CRAWLER_UA =
            "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)"
        private const val IG_APP_ID = "936619743392459"
        private const val IG_GRAPHQL_DOC_ID = "8845758582119845"
        private const val IG_GRAPHQL_ALT_DOC_ID = "10015901848480474"

        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }

    suspend fun resolve(
        rawInput: String,
        customResolverUrl: String = ""
    ): ExtractionResult = withContext(Dispatchers.IO) {
        val parsed = ReelUrlParser.parse(rawInput)
            ?: return@withContext ExtractionResult.Error(
                title = "Unsupported link",
                message = "Paste a valid Instagram Reel link (instagram.com/reel/...) or a direct .mp4 video URL.",
                sourceUrl = rawInput.trim(),
                canOpenOriginal = false
            )

        // Strategy 1: Direct MP4/Video or Image URL
        if (parsed.isDirectVideo || parsed.isDirectImage) {
            return@withContext resolveDirectMedia(parsed)
        }

        // Strategy 2: Optional user-configured custom HTTPS resolver endpoint
        val resolver = customResolverUrl.trim()
        if (resolver.isNotEmpty()) {
            if (!ReelUrlParser.isSafeHttpsUrl(resolver)) {
                return@withContext ExtractionResult.Error(
                    title = "Invalid resolver URL",
                    message = "Your custom resolver endpoint in Settings must be a public HTTPS URL.",
                    sourceUrl = parsed.normalizedUrl
                )
            }
            tryCustomResolver(resolver, parsed)?.let { return@withContext it }
        }

        // Strategy 3: Instagram public GraphQL persisted query (xdt_shortcode_media)
        if (parsed.isInstagram && !parsed.shortcode.isNullOrBlank()) {
            tryInstagramGraphQl(parsed)?.let { return@withContext it }
        }

        // Strategy 4: Public Instagram embed & OpenGraph/JSON HTML parser
        resolvePublicInstagramHtml(parsed)
    }

    private fun resolveDirectMedia(parsed: ParsedReelUrl): ExtractionResult {
        var mimeType = if (parsed.isDirectVideo) "video/mp4" else "image/jpeg"
        var contentLength: Long? = null

        try {
            val headRequest = Request.Builder()
                .url(parsed.normalizedUrl)
                .head()
                .header("User-Agent", MOBILE_UA)
                .build()
            client.newCall(headRequest).execute().use { response ->
                if (response.isSuccessful) {
                    response.header("Content-Type")?.substringBefore(";")?.trim()?.takeIf {
                        it.isNotBlank()
                    }?.let { mimeType = it }
                    response.header("Content-Length")?.toLongOrNull()?.takeIf { it > 0L }?.let {
                        contentLength = it
                    }
                } else if (response.code == 405 || response.code == 403) {
                    val rangeReq = Request.Builder()
                        .url(parsed.normalizedUrl)
                        .header("Range", "bytes=0-0")
                        .header("User-Agent", MOBILE_UA)
                        .build()
                    client.newCall(rangeReq).execute().use { rangeRes ->
                        rangeRes.header("Content-Type")?.substringBefore(";")?.trim()?.takeIf {
                            it.isNotBlank()
                        }?.let { mimeType = it }
                        rangeRes.header("Content-Range")
                            ?.substringAfter("/")
                            ?.toLongOrNull()
                            ?.takeIf { it > 0L }
                            ?.let { contentLength = it }
                    }
                } else {
                    return ExtractionResult.Error(
                        title = "Link unreachable (${response.code})",
                        message = "The server returned HTTP ${response.code} for this direct media URL.",
                        sourceUrl = parsed.normalizedUrl
                    )
                }
            }
        } catch (e: IOException) {
            return ExtractionResult.Error(
                title = "Connection failed",
                message = e.localizedMessage ?: "Unable to reach the media server.",
                sourceUrl = parsed.normalizedUrl
            )
        }

        val lastSegment = Uri.parse(parsed.normalizedUrl).lastPathSegment
            ?.substringBefore("?")
            ?.takeIf { it.isNotBlank() }
            ?: if (parsed.isDirectVideo) "video.mp4" else "cover.jpg"

        return ExtractionResult.Success(
            ResolvedReel(
                sourceUrl = parsed.normalizedUrl,
                shortcode = null,
                title = lastSegment,
                caption = "Direct media link from ${parsed.host}",
                authorHandle = parsed.host,
                videoUrl = if (parsed.isDirectVideo) parsed.normalizedUrl else null,
                thumbnailUrl = if (parsed.isDirectImage) parsed.normalizedUrl else null,
                mimeType = mimeType,
                fileSizeBytes = contentLength,
                width = null,
                height = null,
                durationMs = null,
                qualityLabel = if (parsed.isDirectVideo) "DIRECT MP4" else "IMAGE",
                isDirectMedia = true
            )
        )
    }

    private fun tryInstagramGraphQl(parsed: ParsedReelUrl): ExtractionResult.Success? {
        val shortcode = parsed.shortcode ?: return null
        val csrfToken = fetchCsrfToken()
        val variablesJson = JSONObject()
            .put("shortcode", shortcode)
            .put("fetch_comment_count", 0)
            .put("fetch_related_profile_media_count", 0)
            .put("parent_comment_count", 0)
            .put("child_comment_count", 0)
            .put("fetch_like_count", 0)
            .put("fetch_tagged_user_count", 0)
            .put("fetch_preview_comment_count", 0)
            .put("has_threaded_comments", false)
            .toString()

        for (docId in listOf(IG_GRAPHQL_DOC_ID, IG_GRAPHQL_ALT_DOC_ID)) {
            try {
                val formBody = FormBody.Builder()
                    .add("variables", variablesJson)
                    .add("doc_id", docId)
                    .build()

                val requestBuilder = Request.Builder()
                    .url("https://www.instagram.com/graphql/query")
                    .post(formBody)
                    .header("User-Agent", DESKTOP_UA)
                    .header("Accept", "*/*")
                    .header("Accept-Language", "en-US,en;q=0.9")
                    .header("X-IG-App-ID", IG_APP_ID)
                    .header("X-Requested-With", "XMLHttpRequest")
                    .header("Origin", "https://www.instagram.com")
                    .header("Referer", parsed.normalizedUrl)
                    .header("Sec-Fetch-Site", "same-origin")
                    .header("Sec-Fetch-Mode", "cors")
                    .header("Sec-Fetch-Dest", "empty")

                if (!csrfToken.isNullOrBlank()) {
                    requestBuilder.header("X-CSRFToken", csrfToken)
                    requestBuilder.header("Cookie", "csrftoken=$csrfToken")
                }

                client.newCall(requestBuilder.build()).execute().use { response ->
                    if (!response.isSuccessful) return@use
                    val body = response.body?.string().orEmpty()
                    if (!body.trimStart().startsWith("{")) return@use

                    val root = JSONObject(body)
                    val data = root.optJSONObject("data") ?: return@use
                    val media = data.optJSONObject("xdt_shortcode_media")
                        ?: data.optJSONObject("shortcode_media")
                        ?: return@use

                    val videoUrl = extractBestVideoUrlFromJson(media)
                        ?.takeIf { ReelUrlParser.isSafeHttpsUrl(it) }
                    val thumbUrl = media.optString("display_url")
                        .ifBlank { media.optString("thumbnail_src") }
                        .takeIf { ReelUrlParser.isSafeHttpsUrl(it) }

                    if (videoUrl != null) {
                        val username = media.optJSONObject("owner")
                            ?.optString("username")
                            ?.removePrefix("@")
                            ?.takeIf { it.isNotBlank() }
                            ?: "instagram"

                        val caption = media.optJSONObject("edge_media_to_caption")
                            ?.optJSONArray("edges")
                            ?.optJSONObject(0)
                            ?.optJSONObject("node")
                            ?.optString("text")
                            .orEmpty()

                        val dims = media.optJSONObject("dimensions")
                        val width = dims?.optInt("width")?.takeIf { it > 0 }
                        val height = dims?.optInt("height")?.takeIf { it > 0 }
                        val durationMs = media.optDouble("video_duration", 0.0)
                            .takeIf { it > 0.0 }
                            ?.let { (it * 1000.0).toLong() }

                        val title = caption.lineSequence().firstOrNull { it.isNotBlank() }
                            ?.trim()?.take(72)
                            ?: "Reel $shortcode"

                        return ExtractionResult.Success(
                            ResolvedReel(
                                sourceUrl = parsed.normalizedUrl,
                                shortcode = shortcode,
                                title = title,
                                caption = caption,
                                authorHandle = "@$username",
                                videoUrl = videoUrl,
                                thumbnailUrl = thumbUrl,
                                mimeType = "video/mp4",
                                fileSizeBytes = fetchContentLength(videoUrl),
                                width = width,
                                height = height,
                                durationMs = durationMs,
                                qualityLabel = "HD MP4"
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                // Fall through to next doc_id or HTML strategy
            }
        }
        return null
    }

    private fun extractBestVideoUrlFromJson(media: JSONObject): String? {
        media.optString("video_url").takeIf { it.isNotBlank() }?.let { return it }
        val versions: JSONArray? = media.optJSONArray("video_versions")
        if (versions != null && versions.length() > 0) {
            var bestUrl: String? = null
            var bestArea = -1
            for (i in 0 until versions.length()) {
                val item = versions.optJSONObject(i) ?: continue
                val url = item.optString("url").takeIf { it.isNotBlank() } ?: continue
                val area = item.optInt("width", 0) * item.optInt("height", 0)
                if (area > bestArea) {
                    bestArea = area
                    bestUrl = url
                }
            }
            if (bestUrl != null) return bestUrl
        }
        return null
    }

    private fun fetchCsrfToken(): String? {
        return runCatching {
            val req = Request.Builder()
                .url("https://www.instagram.com/robots.txt")
                .header("User-Agent", DESKTOP_UA)
                .build()
            client.newCall(req).execute().use { res ->
                res.headers("Set-Cookie")
                    .firstOrNull { it.startsWith("csrftoken=") }
                    ?.substringAfter("csrftoken=")
                    ?.substringBefore(";")
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
            }
        }.getOrNull()
    }

    private fun tryCustomResolver(endpoint: String, parsed: ParsedReelUrl): ExtractionResult? {
        val bodyJson = JSONObject().put("url", parsed.normalizedUrl).toString()
        val attempts = listOf(
            Request.Builder()
                .url(endpoint)
                .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
                .header("Accept", "application/json")
                .header("User-Agent", "ReelVault-Android/1.0")
                .build(),
            Request.Builder()
                .url(
                    if (endpoint.contains("?")) {
                        "$endpoint&url=${URLEncoder.encode(parsed.normalizedUrl, "UTF-8")}"
                    } else {
                        "$endpoint?url=${URLEncoder.encode(parsed.normalizedUrl, "UTF-8")}"
                    }
                )
                .get()
                .header("Accept", "application/json")
                .header("User-Agent", "ReelVault-Android/1.0")
                .build()
        )

        for (request in attempts) {
            try {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use
                    val text = response.body?.string().orEmpty()
                    if (!text.trimStart().startsWith("{")) return@use
                    val json = JSONObject(text)
                    val videoUrl = json.optString("videoUrl")
                        .ifBlank { json.optString("video_url") }
                        .ifBlank { json.optString("url") }
                        .takeIf { ReelUrlParser.isSafeHttpsUrl(it) }
                    val thumbUrl = json.optString("thumbnailUrl")
                        .ifBlank { json.optString("thumbnail_url") }
                        .ifBlank { json.optString("thumbnail") }
                        .takeIf { ReelUrlParser.isSafeHttpsUrl(it) }
                    if (videoUrl != null) {
                        val caption = json.optString("caption")
                            .ifBlank { json.optString("title") }
                            .ifBlank { "Instagram Reel ${parsed.shortcode.orEmpty()}".trim() }
                        val author = json.optString("author")
                            .ifBlank { json.optString("username") }
                            .ifBlank { "instagram" }
                            .removePrefix("@")
                        return ExtractionResult.Success(
                            ResolvedReel(
                                sourceUrl = parsed.normalizedUrl,
                                shortcode = parsed.shortcode,
                                title = caption.lineSequence().firstOrNull().orEmpty().take(72)
                                    .ifBlank { "Reel ${parsed.shortcode.orEmpty()}".trim() },
                                caption = caption,
                                authorHandle = "@$author",
                                videoUrl = videoUrl,
                                thumbnailUrl = thumbUrl,
                                mimeType = "video/mp4",
                                fileSizeBytes = fetchContentLength(videoUrl),
                                width = json.optInt("width").takeIf { it > 0 },
                                height = json.optInt("height").takeIf { it > 0 },
                                durationMs = json.optLong("durationMs").takeIf { it > 0L },
                                qualityLabel = json.optString("quality").ifBlank { "HD MP4" }
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                // Fall through to next strategy
            }
        }
        return null
    }

    private fun resolvePublicInstagramHtml(parsed: ParsedReelUrl): ExtractionResult {
        val candidateRequests = buildList {
            if (parsed.shortcode != null) {
                add("https://www.instagram.com/reel/${parsed.shortcode}/embed/captioned/" to DESKTOP_UA)
                add("https://www.instagram.com/p/${parsed.shortcode}/embed/captioned/" to DESKTOP_UA)
                add("https://www.instagram.com/reel/${parsed.shortcode}/?__a=1&__d=dis" to MOBILE_UA)
            }
            add(parsed.normalizedUrl to CRAWLER_UA)
            add(parsed.normalizedUrl to MOBILE_UA)
        }

        var bestThumb: String? = null
        var bestCaption: String? = null
        var bestAuthor: String? = null
        var lastError: String? = null
        var sawLoginWall = false

        for ((url, ua) in candidateRequests) {
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", ua)
                    .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    .header("Accept-Language", "en-US,en;q=0.9")
                    .header("X-IG-App-ID", IG_APP_ID)
                    .header("Sec-Fetch-Site", "none")
                    .header("Sec-Fetch-Mode", "navigate")
                    .build()

                client.newCall(request).execute().use { response ->
                    val finalUrl = response.request.url.toString()
                    if (finalUrl.contains("/accounts/login")) {
                        sawLoginWall = true
                    }
                    if (!response.isSuccessful) {
                        lastError = "Instagram returned HTTP ${response.code}."
                        return@use
                    }
                    val html = response.body?.string().orEmpty()
                    if (html.isBlank()) return@use

                    if (html.contains("loginForm") || html.contains("/accounts/login/")) {
                        sawLoginWall = true
                    }

                    val extractedVideo = extractVideoUrl(html)
                    val extractedThumb = extractThumbnailUrl(html)
                    val extractedCaption = extractCaption(html)
                    val extractedAuthor = extractAuthor(html)

                    if (bestThumb == null && extractedThumb != null) bestThumb = extractedThumb
                    if (bestCaption == null && !extractedCaption.isNullOrBlank()) bestCaption = extractedCaption
                    if (bestAuthor == null && !extractedAuthor.isNullOrBlank()) bestAuthor = extractedAuthor

                    if (extractedVideo != null) {
                        val size = fetchContentLength(extractedVideo)
                        val authorLabel = bestAuthor?.removePrefix("@")?.takeIf { it.isNotBlank() }
                            ?.let { "@$it" } ?: "@instagram"
                        val captionText = bestCaption.orEmpty()
                        val title = captionText.lineSequence().firstOrNull { it.isNotBlank() }
                            ?.trim()?.take(72)
                            ?: "Reel ${parsed.shortcode ?: ""}".trim()

                        return ExtractionResult.Success(
                            ResolvedReel(
                                sourceUrl = parsed.normalizedUrl,
                                shortcode = parsed.shortcode,
                                title = title,
                                caption = captionText,
                                authorHandle = authorLabel,
                                videoUrl = extractedVideo,
                                thumbnailUrl = bestThumb,
                                mimeType = "video/mp4",
                                fileSizeBytes = size,
                                width = extractIntMeta(html, "og:video:width"),
                                height = extractIntMeta(html, "og:video:height"),
                                durationMs = null,
                                qualityLabel = "HD MP4"
                            )
                        )
                    }
                }
            } catch (e: IOException) {
                lastError = e.localizedMessage ?: "Network error while contacting Instagram."
            }
        }

        val message = when {
            sawLoginWall ->
                "Instagram blocked direct fetching for this Reel. Tap 'Open in Browser' below to load the Reel and download the video directly!"
            bestThumb != null ->
                "Instagram hid the direct stream from background fetch. Tap 'Open in Browser' below to capture & download the video, or save the cover image."
            lastError != null ->
                "$lastError Tap 'Open in Browser' below to load and download the Reel directly."
            else ->
                "Could not grab the video link automatically. Tap 'Open in Browser' below to play the Reel and capture the MP4."
        }

        return ExtractionResult.Error(
            title = if (sawLoginWall) "Direct fetch blocked — use Browser" else "Try Browser download",
            message = message,
            sourceUrl = parsed.normalizedUrl,
            thumbnailFallbackUrl = bestThumb,
            authorFallback = bestAuthor?.let { "@${it.removePrefix("@")}" },
            captionFallback = bestCaption,
            canOpenOriginal = true
        )
    }

    private fun fetchContentLength(url: String): Long? {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .head()
                .header("User-Agent", MOBILE_UA)
                .build()
            client.newCall(req).execute().use { res ->
                res.header("Content-Length")?.toLongOrNull()?.takeIf { it > 0L }
            }
        }.getOrNull()
    }

    private fun extractVideoUrl(html: String): String? {
        val metaKeys = listOf(
            "og:video:secure_url",
            "og:video",
            "twitter:player:stream"
        )
        for (key in metaKeys) {
            extractMetaContent(html, key)?.let { raw ->
                val cleaned = unescapeUrl(raw)
                if (ReelUrlParser.isSafeHttpsUrl(cleaned)) return cleaned
            }
        }

        val jsonPatterns = listOf(
            Regex(""""video_url"\s*:\s*"(https:[^"]+)""""),
            Regex(""""contentUrl"\s*:\s*"(https:[^"]+\.mp4[^"]*)""""),
            Regex(""""playable_url_quality_hd"\s*:\s*"(https:[^"]+)""""),
            Regex(""""playable_url"\s*:\s*"(https:[^"]+)""""),
            Regex(""""video_versions"\s*:\s*\[\s*\{[^}]*?"url"\s*:\s*"(https:[^"]+)""""),
            Regex("""<video[^>]+src="(https:[^"]+)"""")
        )
        for (pattern in jsonPatterns) {
            val match = pattern.find(html)?.groupValues?.getOrNull(1) ?: continue
            val cleaned = unescapeUrl(match)
            if (ReelUrlParser.isSafeHttpsUrl(cleaned) &&
                !cleaned.contains("blank.mp4", ignoreCase = true)
            ) {
                return cleaned
            }
        }
        return null
    }

    private fun extractThumbnailUrl(html: String): String? {
        val metaKeys = listOf("og:image", "twitter:image")
        for (key in metaKeys) {
            extractMetaContent(html, key)?.let { raw ->
                val cleaned = unescapeUrl(raw)
                if (ReelUrlParser.isSafeHttpsUrl(cleaned)) return cleaned
            }
        }
        val patterns = listOf(
            Regex(""""display_url"\s*:\s*"(https:[^"]+)""""),
            Regex(""""thumbnail_src"\s*:\s*"(https:[^"]+)""""),
            Regex("""<img[^>]+class="EmbeddedMediaImage"[^>]+src="(https:[^"]+)"""")
        )
        for (pattern in patterns) {
            val match = pattern.find(html)?.groupValues?.getOrNull(1) ?: continue
            val cleaned = unescapeUrl(match)
            if (ReelUrlParser.isSafeHttpsUrl(cleaned)) return cleaned
        }
        return null
    }

    private fun extractCaption(html: String): String? {
        extractMetaContent(html, "og:description")?.let { desc ->
            val cleaned = unescapeHtml(desc).trim()
            if (cleaned.isNotBlank()) return cleaned
        }
        val embedCaption = Regex(
            """<div class="Caption"[^>]*>(.*?)</div>""",
            setOf(RegexOption.DOT_MATCHES_ALL)
        ).find(html)?.groupValues?.getOrNull(1)
        if (!embedCaption.isNullOrBlank()) {
            val stripped = embedCaption
                .replace(Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE), "\n")
                .replace(Regex("""<[^>]+>"""), "")
            val cleaned = unescapeHtml(stripped).trim()
            if (cleaned.isNotBlank()) return cleaned
        }
        val titleMeta = extractMetaContent(html, "og:title")
        return titleMeta?.let { unescapeHtml(it).trim().takeIf { s -> s.isNotBlank() } }
    }

    private fun extractAuthor(html: String): String? {
        val patterns = listOf(
            Regex("""class="UsernameText"[^>]*>([^<]+)"""),
            Regex(""""username"\s*:\s*"([A-Za-z0-9._]{2,32})""""),
            Regex("""instagram\.com/([A-Za-z0-9._]{2,32})/""")
        )
        for (pattern in patterns) {
            val candidate = pattern.find(html)?.groupValues?.getOrNull(1)?.trim() ?: continue
            if (candidate.lowercase() !in setOf("reel", "reels", "p", "tv", "accounts", "explore", "share")) {
                return candidate
            }
        }
        return null
    }

    private fun extractMetaContent(html: String, key: String): String? {
        val escaped = Regex.escape(key)
        val regexA = Regex(
            """<meta[^>]+(?:property|name)=["']$escaped["'][^>]+content=["']([^"']+)["']""",
            RegexOption.IGNORE_CASE
        )
        regexA.find(html)?.groupValues?.getOrNull(1)?.let { return it }
        val regexB = Regex(
            """<meta[^>]+content=["']([^"']+)["'][^>]+(?:property|name)=["']$escaped["']""",
            RegexOption.IGNORE_CASE
        )
        return regexB.find(html)?.groupValues?.getOrNull(1)
    }

    private fun extractIntMeta(html: String, key: String): Int? {
        return extractMetaContent(html, key)?.trim()?.toIntOrNull()?.takeIf { it > 0 }
    }

    private fun unescapeUrl(raw: String): String {
        return unescapeHtml(raw)
            .replace("""\/""", "/")
            .replace("""\u0026""", "&")
            .replace("""\u003d""", "=")
            .replace("""\u003D""", "=")
            .replace("""\u0025""", "%")
            .replace("""\\""", "")
            .trim()
    }

    private fun unescapeHtml(raw: String): String {
        return raw
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&#x27;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&#x2F;", "/")
            .replace(Regex("""&#(\d+);""")) { match ->
                match.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: match.value
            }
            .replace(Regex("""\\u([0-9a-fA-F]{4})""")) { match ->
                match.groupValues[1].toIntOrNull(16)?.toChar()?.toString() ?: match.value
            }
    }
}
