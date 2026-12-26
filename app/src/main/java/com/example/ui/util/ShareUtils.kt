package com.example.ui.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.network.ReelUrlParser

object ShareUtils {

    fun copyToClipboard(context: Context, label: String, text: String) {
        val manager = context.getSystemService(ClipboardManager::class.java) ?: return
        manager.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun readClipboardText(context: Context): String? {
        return runCatching {
            val manager = context.getSystemService(ClipboardManager::class.java) ?: return null
            val clip = manager.primaryClip ?: return null
            for (i in 0 until clip.itemCount) {
                val item = clip.getItemAt(i) ?: continue
                val candidates = listOfNotNull(
                    item.text?.toString(),
                    runCatching { item.coerceToText(context)?.toString() }.getOrNull(),
                    item.uri?.toString(),
                    item.htmlText?.replace(Regex("<[^>]+>"), " ")
                )
                for (raw in candidates) {
                    val cleaned = raw.replace(Regex("\\s+"), " ").trim()
                    if (cleaned.isNotBlank()) return cleaned
                }
            }
            null
        }.getOrNull()
    }

    fun openExternalUrl(context: Context, url: String): Boolean {
        if (!ReelUrlParser.isSafeHttpsUrl(url)) return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun shareMedia(context: Context, mediaUriString: String?, mimeType: String, caption: String): Boolean {
        if (mediaUriString.isNullOrBlank()) return false
        val uri = runCatching { Uri.parse(mediaUriString) }.getOrNull() ?: return false
        return runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType.ifBlank { "video/mp4" }
                putExtra(Intent.EXTRA_STREAM, uri)
                if (caption.isNotBlank()) {
                    putExtra(Intent.EXTRA_TEXT, caption)
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share media"))
            true
        }.getOrDefault(false)
    }

    fun shareText(context: Context, text: String): Boolean {
        if (text.isBlank()) return false
        return runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(Intent.createChooser(intent, "Share link"))
            true
        }.getOrDefault(false)
    }
}
