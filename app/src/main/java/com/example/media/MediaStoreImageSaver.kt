package com.example.media

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.model.ExtractedFrame
import com.example.model.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

sealed interface MediaStoreSaveOutcome {
    data class Saved(
        val mediaStoreUri: String,
        val fileName: String,
        val fileSizeBytes: Long,
        val createdAt: Long
    ) : MediaStoreSaveOutcome

    data object PermissionRequired : MediaStoreSaveOutcome
    data class Error(val message: String) : MediaStoreSaveOutcome
}

data class ScannedMediaStoreImage(
    val uriString: String,
    val fileName: String,
    val width: Int,
    val height: Int,
    val fileSizeBytes: Long,
    val createdAt: Long
)

class MediaStoreImageSaver(private val context: Context) {

    companion object {
        const val ALBUM_FOLDER_NAME = "Video to Image"
        val RELATIVE_PICTURES_PATH: String = "${Environment.DIRECTORY_PICTURES}/$ALBUM_FOLDER_NAME"
    }

    fun needsLegacyWritePermission(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) return false
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) != PackageManager.PERMISSION_GRANTED
    }

    /**
     * Copies the already-encoded lossless PNG byte-for-byte into Pictures/Video to Image/
     * via Android MediaStore — zero recompression, zero JPEG encoding, zero resolution loss.
     */
    suspend fun saveLosslessPng(frame: ExtractedFrame): MediaStoreSaveOutcome = withContext(Dispatchers.IO) {
        val sourceFile = File(frame.tempPngFilePath)
        if (!sourceFile.exists() || sourceFile.length() == 0L) {
            return@withContext MediaStoreSaveOutcome.Error("Temporary PNG file is no longer available. Please capture the frame again.")
        }

        val now = System.currentTimeMillis()
        val fileName = Formatters.buildOutputFileName(frame.width, frame.height, now)

        return@withContext if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveWithScopedMediaStore(sourceFile, fileName, frame.width, frame.height, now)
        } else {
            if (needsLegacyWritePermission()) {
                MediaStoreSaveOutcome.PermissionRequired
            } else {
                saveLegacyPicturesFolder(sourceFile, fileName, frame.width, frame.height, now)
            }
        }
    }

    private fun saveWithScopedMediaStore(
        sourceFile: File,
        fileName: String,
        width: Int,
        height: Int,
        nowMillis: Long
    ): MediaStoreSaveOutcome {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.WIDTH, width)
            put(MediaStore.Images.Media.HEIGHT, height)
            put(MediaStore.Images.Media.DATE_TAKEN, nowMillis)
            put(MediaStore.Images.Media.DATE_ADDED, nowMillis / 1000L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, RELATIVE_PICTURES_PATH)
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        val insertedUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return MediaStoreSaveOutcome.Error("Could not create MediaStore entry in Pictures/Video to Image.")

        return try {
            resolver.openOutputStream(insertedUri)?.use { outputStream ->
                FileInputStream(sourceFile).use { inputStream ->
                    inputStream.copyTo(outputStream, bufferSize = 64 * 1024)
                }
                outputStream.flush()
            } ?: run {
                resolver.delete(insertedUri, null, null)
                return MediaStoreSaveOutcome.Error("Failed to open output stream for saving PNG.")
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val publishValues = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(insertedUri, publishValues, null, null)
            }

            MediaStoreSaveOutcome.Saved(
                mediaStoreUri = insertedUri.toString(),
                fileName = fileName,
                fileSizeBytes = sourceFile.length(),
                createdAt = nowMillis
            )
        } catch (e: Exception) {
            runCatching { resolver.delete(insertedUri, null, null) }
            MediaStoreSaveOutcome.Error(e.localizedMessage ?: "Failed to save lossless PNG to gallery.")
        }
    }

    @Suppress("DEPRECATION")
    private fun saveLegacyPicturesFolder(
        sourceFile: File,
        fileName: String,
        width: Int,
        height: Int,
        nowMillis: Long
    ): MediaStoreSaveOutcome {
        return try {
            val picturesRoot = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
            val targetDir = File(picturesRoot, ALBUM_FOLDER_NAME).apply { mkdirs() }
            val destFile = File(targetDir, fileName)

            FileInputStream(sourceFile).use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                    output.flush()
                }
            }

            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.WIDTH, width)
                put(MediaStore.Images.Media.HEIGHT, height)
                put(MediaStore.Images.Media.DATE_TAKEN, nowMillis)
                put(MediaStore.Images.Media.DATA, destFile.absolutePath)
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", destFile)

            MediaScannerConnection.scanFile(
                context,
                arrayOf(destFile.absolutePath),
                arrayOf("image/png"),
                null
            )

            MediaStoreSaveOutcome.Saved(
                mediaStoreUri = uri.toString(),
                fileName = fileName,
                fileSizeBytes = destFile.length(),
                createdAt = nowMillis
            )
        } catch (e: Exception) {
            MediaStoreSaveOutcome.Error(e.localizedMessage ?: "Unable to write PNG to Pictures/Video to Image.")
        }
    }

    suspend fun deleteFromMediaStore(uriString: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(uriString)
            val deleted = context.contentResolver.delete(uri, null, null)
            deleted > 0 || !doesMediaUriExist(uriString)
        } catch (_: Exception) {
            false
        }
    }

    suspend fun doesMediaUriExist(uriString: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(uriString)
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
        } catch (_: Exception) {
            false
        }
    }

    suspend fun queryAppAlbumImages(): List<ScannedMediaStoreImage> = withContext(Dispatchers.IO) {
        val results = mutableListOf<ScannedMediaStoreImage>()
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.DATE_ADDED
        )
        val selection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?"
        } else {
            "${MediaStore.Images.Media.DATA} LIKE ?"
        }
        val selectionArgs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            arrayOf("%$ALBUM_FOLDER_NAME%")
        } else {
            arrayOf("%/$ALBUM_FOLDER_NAME/%")
        }

        try {
            context.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${MediaStore.Images.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val widthCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
                val heightCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        id
                    )
                    results.add(
                        ScannedMediaStoreImage(
                            uriString = contentUri.toString(),
                            fileName = cursor.getString(nameCol) ?: "Frame.png",
                            width = cursor.getInt(widthCol),
                            height = cursor.getInt(heightCol),
                            fileSizeBytes = cursor.getLong(sizeCol),
                            createdAt = cursor.getLong(dateCol) * 1000L
                        )
                    )
                }
            }
        } catch (_: Exception) {
            // Gracefully return empty if device restricts query
        }
        results
    }

    fun buildShareIntent(uriString: String, fileName: String): Intent {
        val shareUri = resolveShareableUri(uriString)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, shareUri)
            putExtra(Intent.EXTRA_SUBJECT, fileName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, "Share PNG Image")
    }

    fun buildOpenInGalleryIntent(uriString: String): Intent {
        val viewUri = resolveShareableUri(uriString)
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(viewUri, "image/png")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun resolveShareableUri(uriString: String): Uri {
        val parsed = Uri.parse(uriString)
        if (parsed.scheme == "content") return parsed
        val file = File(parsed.path ?: uriString)
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }
}
