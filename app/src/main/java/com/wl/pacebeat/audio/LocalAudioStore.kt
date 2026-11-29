package com.wl.pacebeat.audio

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class ImportedAudio(val fileName: String, val displayName: String)

object LocalAudioStore {
    private const val MAX_BYTES = 20 * 1024 * 1024

    fun file(context: Context, name: String): File {
        require(name.matches(Regex("countdown_[a-fA-F0-9-]+\\.[a-zA-Z0-9]+")))
        return File(File(context.filesDir, "countdown_audio"), name)
    }

    suspend fun import(context: Context, uri: Uri): ImportedAudio {
        val name = "countdown_${UUID.randomUUID()}.audio"
        val target = file(context, name)
        try {
            return withContext(Dispatchers.IO) {
                val displayName = runCatching {
                    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                        ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
                }.getOrNull()?.take(120) ?: uri.lastPathSegment?.take(120) ?: "自定义音频"
                target.parentFile?.mkdirs()
                context.contentResolver.openInputStream(uri)?.use { input ->
                    target.outputStream().use { output ->
                        val buffer = ByteArray(8192)
                        var total = 0
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read < 0) break
                            total += read
                            require(total <= MAX_BYTES) { "请选择 20 MB 以内的音频" }
                            output.write(buffer, 0, read)
                        }
                        require(total > 0) { "音频文件为空" }
                    }
                } ?: error("无法读取所选音频")
                val metadata = MediaMetadataRetriever()
                try {
                    runCatching {
                        metadata.setDataSource(target.absolutePath)
                        require((metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L) > 0)
                        require(metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes")
                    }.getOrElse { throw IllegalArgumentException("无法识别音频，请选择有效的音频文件") }
                } finally {
                    metadata.release()
                }
                ImportedAudio(name, displayName)
            }
        } catch (error: Exception) {
            target.delete()
            throw error
        }
    }

    fun delete(context: Context, name: String) {
        runCatching { file(context, name).delete() }
    }
}
