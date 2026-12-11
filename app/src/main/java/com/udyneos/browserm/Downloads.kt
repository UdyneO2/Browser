package com.udyneos.browserm

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.webkit.CookieManager
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import uniffi.udyneos_core.DownloadInfo
import uniffi.udyneos_core.DownloadRequest
import java.io.File

object Downloads {
    fun dir(ctx: Context): File {
        val d = ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: File(ctx.filesDir, "Download")
        d.mkdirs()
        return d
    }

    private fun uniqueFile(dir: File, name: String): File {
        val taken = Engine.core.downloadList().map { it.destPath }.toSet()
        val base = name.substringBeforeLast('.', name)
        val ext = name.substringAfterLast('.', "")
        var f = File(dir, name)
        var i = 1
        while (f.exists() || f.absolutePath in taken) {
            f = File(dir, if (ext.isEmpty()) "$base ($i)" else "$base ($i).$ext")
            i++
        }
        return f
    }

    /** Starts a segmented download. Returns the download id. */
    fun start(ctx: Context, url: String, fileName: String, userAgent: String = "", referer: String = ""): String {
        val dest = uniqueFile(dir(ctx), fileName)
        val cookie = try {
            CookieManager.getInstance().getCookie(url) ?: ""
        } catch (_: Exception) {
            ""
        }
        val id = Engine.core.downloadStart(
            DownloadRequest(url, dest.absolutePath, Engine.prefs.segments.toUInt(), userAgent, cookie, referer),
        )
        DownloadService.ensureRunning(ctx)
        return id
    }

    fun mimeOf(path: String): String {
        val ext = path.substringAfterLast('.', "").lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
    }

    fun isPlayable(path: String): Boolean {
        val m = mimeOf(path)
        return m.startsWith("video/") || m.startsWith("audio/")
    }

    fun uriFor(ctx: Context, f: File): Uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)

    fun play(ctx: Context, info: DownloadInfo) {
        ctx.startActivity(Intent(ctx, PlayerActivity::class.java).setData(Uri.fromFile(File(info.destPath))))
    }

    fun open(ctx: Context, info: DownloadInfo) {
        val f = File(info.destPath)
        val i = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uriFor(ctx, f), mimeOf(info.destPath))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            ctx.startActivity(i)
        } catch (_: Exception) {
        }
    }

    fun share(ctx: Context, info: DownloadInfo) {
        val f = File(info.destPath)
        val i = Intent(Intent.ACTION_SEND)
            .setType(mimeOf(info.destPath))
            .putExtra(Intent.EXTRA_STREAM, uriFor(ctx, f))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(Intent.createChooser(i, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Copies the finished file into the shared Downloads folder. */
    fun saveToDownloads(ctx: Context, info: DownloadInfo): Boolean = try {
        val src = File(info.destPath)
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, src.name)
            put(MediaStore.Downloads.MIME_TYPE, mimeOf(info.destPath))
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Browserm")
        }
        val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        if (uri == null) {
            false
        } else {
            ctx.contentResolver.openOutputStream(uri)?.use { out -> src.inputStream().use { it.copyTo(out) } }
            true
        }
    } catch (_: Exception) {
        false
    }

    fun formatBytes(n: Long): String {
        if (n < 1024) return "$n B"
        val u = arrayOf("KB", "MB", "GB", "TB")
        var v = n / 1024.0
        var i = 0
        while (v >= 1024 && i < u.size - 1) {
            v /= 1024
            i++
        }
        return if (v >= 100) "%.0f %s".format(v, u[i]) else "%.1f %s".format(v, u[i])
    }
}
