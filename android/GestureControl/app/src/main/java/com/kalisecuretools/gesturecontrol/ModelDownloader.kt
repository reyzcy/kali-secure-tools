package com.kalisecuretools.gesturecontrol

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * The hand-landmark model (~10 MB) is deliberately not bundled in the APK/repo. It is
 * fetched once from Google's official MediaPipe model host and cached under the app's
 * private files directory.
 */
object ModelDownloader {

    private const val MODEL_URL =
        "https://storage.googleapis.com/mediapipe-models/hand_landmarker/hand_landmarker/float16/latest/hand_landmarker.task"
    private const val MODEL_FILE_NAME = "hand_landmarker.task"

    fun modelFile(context: Context): File = File(context.filesDir, MODEL_FILE_NAME)

    suspend fun ensureModelDownloaded(context: Context): File = withContext(Dispatchers.IO) {
        val target = modelFile(context)
        if (target.exists() && target.length() > 0) {
            return@withContext target
        }

        val tempFile = File(context.filesDir, "$MODEL_FILE_NAME.tmp")
        val connection = URL(MODEL_URL).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.connect()

            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw IllegalStateException("HTTP ${connection.responseCode} while downloading model")
            }

            connection.inputStream.use { input ->
                tempFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
        } finally {
            connection.disconnect()
        }

        if (!tempFile.renameTo(target)) {
            tempFile.copyTo(target, overwrite = true)
            tempFile.delete()
        }
        target
    }
}
