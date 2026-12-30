package com.dutyalert.app.util

import android.content.Context
import android.net.Uri
import java.security.MessageDigest

object FileHashUtil {
    /**
     * Computes a SHA-256 hash of the file contents (first 2 MB + file size for speed on huge PDFs),
     * falling back to name+size hash if the URI cannot be streamed.
     */
    fun computeHash(context: Context, uri: Uri, fileName: String, fileSize: Long): String {
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            context.contentResolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArray(8192)
                var totalRead = 0L
                val maxBytes = 2L * 1024L * 1024L
                while (totalRead < maxBytes) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                    totalRead += read
                }
                digest.update(fileSize.toString().toByteArray())
                digest.digest().joinToString("") { "%02x".format(it) }
            } ?: fallbackHash(fileName, fileSize)
        }.getOrElse { fallbackHash(fileName, fileSize) }
    }

    private fun fallbackHash(fileName: String, fileSize: Long): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest("$fileName:$fileSize".toByteArray())
            .joinToString("") { "%02x".format(it) }
    }
}
