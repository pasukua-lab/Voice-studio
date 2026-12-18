package com.example.tts

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Stores Kokoro model assets in app-private storage.
 *
 * Supply verified model and voice-pack URLs from the model distribution you choose.
 * This class deliberately does not guess model URLs or file formats.
 */
class ModelManager(context: Context) {
    val modelDir: File = File(context.filesDir, "kokoro")
    val modelFile: File = File(modelDir, "model_quantized.onnx")
    val voicesFile: File = File(modelDir, "voices.bin")

    fun isModelReady(): Boolean =
        modelFile.isFile && modelFile.length() > 1_000_000L &&
            voicesFile.isFile && voicesFile.length() > 0L

    /**
     * Downloads a file into app storage and emits progress from 0.0f to 1.0f.
     * A temporary file is used so interrupted downloads do not replace a valid asset.
     */
    fun downloadFile(urlString: String, destination: File): Flow<Float> = flow {
        require(urlString.startsWith("https://")) { "Model downloads must use HTTPS." }
        destination.parentFile?.let { parent ->
            if (!parent.exists() && !parent.mkdirs()) {
                throw IllegalStateException("Could not create model directory.")
            }
        }

        val temporary = File(destination.parentFile, destination.name + ".download")
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            connect()
        }

        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw IllegalStateException("Download failed: HTTP ${connection.responseCode}")
            }

            val totalBytes = connection.contentLengthLong
            var downloadedBytes = 0L

            connection.inputStream.use { input ->
                temporary.outputStream().buffered().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count == -1) break
                        output.write(buffer, 0, count)
                        downloadedBytes += count
                        if (totalBytes > 0L) {
                            emit((downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f))
                        }
                    }
                }
            }

            if (!temporary.renameTo(destination)) {
                destination.delete()
                if (!temporary.renameTo(destination)) {
                    throw IllegalStateException("Could not finalize downloaded model file.")
                }
            }
            emit(1.0f)
        } finally {
            connection.disconnect()
            if (temporary.exists()) temporary.delete()
        }
    }.flowOn(Dispatchers.IO)
}
