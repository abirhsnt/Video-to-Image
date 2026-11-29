package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import com.example.data.local.AppDatabase
import com.example.data.local.RecentVideoEntity
import com.example.data.local.SavedFrameEntity
import com.example.media.FrameExtractorEngine
import com.example.media.MediaStoreImageSaver
import com.example.media.MediaStoreSaveOutcome
import com.example.media.VideoMetadataInspector
import com.example.model.ExtractedFrame
import com.example.model.FrameExtractionResult
import com.example.model.SaveImageResult
import com.example.model.SavedFrameRecord
import com.example.model.VideoInspectionResult
import com.example.model.VideoMetadata
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class VideoToImageRepository(
    private val context: Context,
    private val database: AppDatabase = AppDatabase.getInstance(context),
    private val inspector: VideoMetadataInspector = VideoMetadataInspector(context),
    private val extractorEngine: FrameExtractorEngine = FrameExtractorEngine(context),
    val mediaStoreSaver: MediaStoreImageSaver = MediaStoreImageSaver(context)
) {
    private val recentVideoDao = database.recentVideoDao()
    private val savedFrameDao = database.savedFrameDao()

    val recentVideos: Flow<List<RecentVideoEntity>> = recentVideoDao.observeRecentVideos()

    val savedFrames: Flow<List<SavedFrameRecord>> = savedFrameDao.observeSavedFrames()
        .map { list -> list.map { it.toRecord() } }

    fun observeSavedFrame(id: Long): Flow<SavedFrameRecord?> =
        savedFrameDao.observeById(id).map { it?.toRecord() }

    fun takePersistableReadPermission(uri: Uri) {
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: SecurityException) {
            // Some document providers only grant temporary read permission; still usable for current session
        } catch (_: Exception) {
            // Ignore non-persistable URI schemes
        }
    }

    suspend fun inspectAndRecordVideo(uri: Uri): VideoInspectionResult {
        takePersistableReadPermission(uri)
        val result = inspector.inspect(uri)
        if (result is VideoInspectionResult.Success) {
            val meta = result.metadata
            val thumbPath = extractorEngine.extractAndCacheRecentThumbnail(
                uriString = meta.uriString,
                durationMs = meta.durationMs
            )
            recentVideoDao.upsertRecentVideo(
                RecentVideoEntity(
                    uriString = meta.uriString,
                    displayName = meta.displayName,
                    durationMs = meta.durationMs,
                    displayWidth = meta.displayWidth,
                    displayHeight = meta.displayHeight,
                    rotationDegrees = meta.rotationDegrees,
                    fps = meta.fps,
                    codecDisplayName = meta.codecDisplayName,
                    containerMime = meta.containerMime,
                    fileSizeBytes = meta.fileSizeBytes,
                    hdrLabel = meta.hdrInfo.label,
                    isHdr = meta.hdrInfo.isHdr,
                    thumbnailPath = thumbPath,
                    lastOpenedAt = System.currentTimeMillis()
                )
            )
        }
        return result
    }

    suspend fun removeRecentVideo(uriString: String) {
        recentVideoDao.deleteByUri(uriString)
    }

    suspend fun extractTimelineThumbnails(
        uriString: String,
        durationMs: Long,
        count: Int = 10
    ): List<Bitmap> = extractorEngine.extractTimelineStrip(uriString, durationMs, count)

    suspend fun extractOriginalResolutionFrame(
        metadata: VideoMetadata,
        timestampMs: Long
    ): FrameExtractionResult = extractorEngine.extractOriginalResolutionFrame(metadata, timestampMs)

    suspend fun saveExtractedFrameToGallery(frame: ExtractedFrame): SaveImageResult {
        return when (val outcome = mediaStoreSaver.saveLosslessPng(frame)) {
            is MediaStoreSaveOutcome.PermissionRequired -> SaveImageResult.PermissionRequired
            is MediaStoreSaveOutcome.Error -> SaveImageResult.Error(outcome.message)
            is MediaStoreSaveOutcome.Saved -> {
                val entity = SavedFrameEntity(
                    mediaStoreUri = outcome.mediaStoreUri,
                    fileName = outcome.fileName,
                    sourceVideoName = frame.sourceVideoName,
                    sourceVideoUri = frame.sourceVideoUri,
                    timestampMs = frame.timestampMs,
                    width = frame.width,
                    height = frame.height,
                    fileSizeBytes = outcome.fileSizeBytes,
                    createdAt = outcome.createdAt,
                    wasToneMapped = frame.wasToneMapped,
                    hdrSourceLabel = frame.hdrSourceLabel,
                    resolutionWarning = frame.resolutionWarning
                )
                val id = savedFrameDao.insertSavedFrame(entity)
                SaveImageResult.Success(entity.copy(id = id).toRecord())
            }
        }
    }

    fun cleanupTempCapture(path: String?) {
        extractorEngine.deleteTempFile(path)
    }

    suspend fun deleteSavedFrame(record: SavedFrameRecord): Boolean {
        val mediaDeleted = mediaStoreSaver.deleteFromMediaStore(record.mediaStoreUri)
        savedFrameDao.deleteById(record.id)
        return mediaDeleted
    }

    /**
     * Synchronizes Room saved_frames with MediaStore Pictures/Video to Image/:
     * - Removes database rows whose underlying MediaStore file was deleted externally.
     * - Imports any existing PNGs in Pictures/Video to Image/ not yet tracked in Room.
     */
    suspend fun syncSavedFramesWithMediaStore() {
        val existingRows = savedFrameDao.getAllSavedFramesSnapshot()
        val trackedUris = mutableSetOf<String>()

        for (row in existingRows) {
            if (!mediaStoreSaver.doesMediaUriExist(row.mediaStoreUri)) {
                savedFrameDao.deleteById(row.id)
            } else {
                trackedUris.add(row.mediaStoreUri)
            }
        }

        val mediaImages = mediaStoreSaver.queryAppAlbumImages()
        for (img in mediaImages) {
            if (img.uriString !in trackedUris && img.fileName.endsWith(".png", ignoreCase = true)) {
                savedFrameDao.insertSavedFrame(
                    SavedFrameEntity(
                        mediaStoreUri = img.uriString,
                        fileName = img.fileName,
                        sourceVideoName = "Extracted Frame",
                        sourceVideoUri = "",
                        timestampMs = 0L,
                        width = img.width,
                        height = img.height,
                        fileSizeBytes = img.fileSizeBytes,
                        createdAt = img.createdAt,
                        wasToneMapped = false,
                        hdrSourceLabel = null,
                        resolutionWarning = null
                    )
                )
            }
        }
    }

    private fun SavedFrameEntity.toRecord(): SavedFrameRecord = SavedFrameRecord(
        id = id,
        mediaStoreUri = mediaStoreUri,
        fileName = fileName,
        sourceVideoName = sourceVideoName,
        sourceVideoUri = sourceVideoUri,
        timestampMs = timestampMs,
        width = width,
        height = height,
        fileSizeBytes = fileSizeBytes,
        createdAt = createdAt,
        wasToneMapped = wasToneMapped,
        hdrSourceLabel = hdrSourceLabel,
        resolutionWarning = resolutionWarning
    )
}
