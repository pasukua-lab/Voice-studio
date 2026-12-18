package com.example.tts

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Kokoro assets live under files/models/kokoro and are never committed to Git. */
class ModelManager(context: Context) {
    val modelDir = File(context.filesDir, "models/kokoro")
    val modelFile: File
        get() = listOf("model.int8.onnx", "model.onnx")
            .map { File(modelDir, it) }.firstOrNull { it.isFile } ?: File(modelDir, "model.int8.onnx")
    val voicesFile = File(modelDir, "voices.bin")
    val tokensFile = File(modelDir, "tokens.txt")
    val espeakDataDir = File(modelDir, "espeak-ng-data")

    fun missingAssets(): List<String> = buildList {
        if (!File(modelDir, "model.int8.onnx").isFile && !File(modelDir, "model.onnx").isFile) add("model.int8.onnx or model.onnx")
        if (!voicesFile.isFile || voicesFile.length() == 0L) add("voices.bin")
        if (!tokensFile.isFile || tokensFile.length() == 0L) add("tokens.txt")
        if (!espeakDataDir.isDirectory || espeakDataDir.list()?.isEmpty() != false) add("espeak-ng-data/")
    }

    fun isModelReady(): Boolean = missingAssets().isEmpty()

    fun downloadFile(urlString: String, destination: File): Flow<Float> = flow {
        require(urlString.startsWith("https://")) { "Model downloads must use HTTPS." }
        destination.parentFile?.let { if (!it.exists() && !it.mkdirs()) error("Could not create model directory.") }
        val temporary = File(destination.parentFile, destination.name + ".download")
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            connect()
        }
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) error("Download failed: HTTP ${connection.responseCode}")
            val total = connection.contentLengthLong
            var downloaded = 0L
            connection.inputStream.use { input ->
                temporary.outputStream().buffered().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        downloaded += count
                        if (total > 0) emit((downloaded.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
            if (!temporary.renameTo(destination)) {
                destination.delete()
                check(temporary.renameTo(destination)) { "Could not finalize downloaded model file." }
            }
            emit(1f)
        } finally {
            connection.disconnect()
            temporary.delete()
        }
    }.flowOn(Dispatchers.IO)
}
