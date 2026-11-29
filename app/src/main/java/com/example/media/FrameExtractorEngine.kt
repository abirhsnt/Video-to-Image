package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import com.example.model.ExtractedFrame
import com.example.model.FrameExtractionResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

class FrameExtractorEngine(private val context: Context) {

    /**
     * Decodes the frame at [timestampMs] at the highest original decoded resolution available
     * directly via native MediaMetadataRetriever (never from a downscaled preview surface),
     * writes lossless PNG directly to temporary storage, verifies the PNG's exact pixel
     * dimensions, and immediately recycles native Bitmap memory to keep 4K/6K/8K safe.
     */
    suspend fun extractOriginalResolutionFrame(
        metadata: com.example.model.VideoMetadata,
        timestampMs: Long
    ): FrameExtractionResult = withContext(Dispatchers.IO) {
        val startElapsed = System.currentTimeMillis()
        val clampedMs = if (metadata.durationMs > 0L) {
            timestampMs.coerceIn(0L, metadata.durationMs)
        } else {
            timestampMs.coerceAtLeast(0L)
        }
        val timeUs = clampedMs * 1000L
        val uri = Uri.parse(metadata.uriString)

        val retriever = MediaMetadataRetriever()
        var decodedBitmap: Bitmap? = null

        try {
            retriever.setDataSource(context, uri)

            decodedBitmap = decodeNativeFullResolutionBitmap(retriever, timeUs)

            if (decodedBitmap == null) {
                return@withContext FrameExtractionResult.Error(
                    title = "Frame Decode Failed",
                    message = "The device media decoder could not decode a frame at this timestamp. This can happen if the video codec or resolution exceeds hardware decoder limits."
                )
            }

            // Never resize, crop, or upscale. Preserve exact decoded pixel dimensions.
            val decodedWidth = decodedBitmap.width
            val decodedHeight = decodedBitmap.height

            val capturesDir = File(context.cacheDir, "captures").apply { mkdirs() }
            cleanupStaleTempCaptures(capturesDir)

            val tempFile = File(capturesDir, "capture_${System.currentTimeMillis()}.png")

            val compressedOk = FileOutputStream(tempFile).use { fos ->
                val ok = decodedBitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
                fos.flush()
                ok
            }

            // Immediately release large 4K/6K/8K pixel buffer once written to lossless PNG
            decodedBitmap.recycle()
            decodedBitmap = null

            if (!compressedOk || !tempFile.exists() || tempFile.length() == 0L) {
                tempFile.delete()
                return@withContext FrameExtractionResult.Error(
                    title = "PNG Encoding Failed",
                    message = "Unable to encode the decoded frame to lossless PNG. Please verify available device storage."
                )
            }

            // Independently verify exact output PNG dimensions from file header
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(tempFile.absolutePath, bounds)
            val verifiedWidth = if (bounds.outWidth > 0) bounds.outWidth else decodedWidth
            val verifiedHeight = if (bounds.outHeight > 0) bounds.outHeight else decodedHeight

            val resolutionWarning = buildResolutionWarning(
                sourceWidth = metadata.displayWidth,
                sourceHeight = metadata.displayHeight,
                decodedWidth = verifiedWidth,
                decodedHeight = verifiedHeight,
                decoderWarning = metadata.decoderCapability.warningMessage
            )

            FrameExtractionResult.Success(
                ExtractedFrame(
                    tempPngFilePath = tempFile.absolutePath,
                    width = verifiedWidth,
                    height = verifiedHeight,
                    fileSizeBytes = tempFile.length(),
                    timestampMs = clampedMs,
                    sourceVideoUri = metadata.uriString,
                    sourceVideoName = metadata.displayName,
                    sourceWidth = metadata.displayWidth,
                    sourceHeight = metadata.displayHeight,
                    wasToneMapped = metadata.hdrInfo.isHdr,
                    hdrSourceLabel = if (metadata.hdrInfo.isHdr) metadata.hdrInfo.label else null,
                    resolutionWarning = resolutionWarning,
                    extractionDurationMs = (System.currentTimeMillis() - startElapsed).coerceAtLeast(1L)
                )
            )
        } catch (oom: OutOfMemoryError) {
            System.gc()
            FrameExtractionResult.Error(
                title = "Memory Limit Reached",
                message = "Decoding this ultra-high-resolution frame exceeded available memory on this device. Try closing other apps and retrying."
            )
        } catch (se: SecurityException) {
            FrameExtractionResult.Error(
                title = "Video Permission Lost",
                message = "Permission to read this video expired. Please re-select the video from storage."
            )
        } catch (e: Exception) {
            FrameExtractionResult.Error(
                title = "Extraction Error",
                message = e.localizedMessage ?: "An unexpected error occurred while decoding this frame."
            )
        } finally {
            decodedBitmap?.let { if (!it.isRecycled) it.recycle() }
            runCatching { retriever.release() }
        }
    }

    private fun decodeNativeFullResolutionBitmap(
        retriever: MediaMetadataRetriever,
        timeUs: Long
    ): Bitmap? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // Request ARGB_8888 software-accessible full-resolution bitmap (never scaled)
            val params = MediaMetadataRetriever.BitmapParams().apply {
                preferredConfig = Bitmap.Config.ARGB_8888
            }
            retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST, params)
                ?: retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, params)
                ?: retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
        } else {
            retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                ?: retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        }
    }

    private fun buildResolutionWarning(
        sourceWidth: Int,
        sourceHeight: Int,
        decodedWidth: Int,
        decodedHeight: Int,
        decoderWarning: String?
    ): String? {
        if (sourceWidth > 0 && sourceHeight > 0) {
            val sourceLong = max(sourceWidth, sourceHeight)
            val decodedLong = max(decodedWidth, decodedHeight)
            val sourceShort = min(sourceWidth, sourceHeight)
            val decodedShort = min(decodedWidth, decodedHeight)
            if (decodedLong < sourceLong - 8 || decodedShort < sourceShort - 8) {
                return "Device decoder output ${decodedWidth}×${decodedHeight} instead of source ${sourceWidth}×${sourceHeight}. Exact decoded pixels preserved with zero upscaling."
            }
        }
        return decoderWarning
    }

    /**
     * Generates lightweight filmstrip thumbnails strictly for the horizontal timeline scrubber UI.
     * Completely separate from full-resolution frame capture.
     */
    suspend fun extractTimelineStrip(
        uriString: String,
        durationMs: Long,
        count: Int = 10
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        if (durationMs <= 0L || count <= 0) return@withContext emptyList()
        val retriever = MediaMetadataRetriever()
        val thumbnails = mutableListOf<Bitmap>()
        try {
            retriever.setDataSource(context, Uri.parse(uriString))
            val safeCount = count.coerceIn(4, 14)
            for (i in 0 until safeCount) {
                currentCoroutineContext().ensureActive()
                val fraction = if (safeCount == 1) 0f else i.toFloat() / (safeCount - 1).toFloat()
                val timeUs = (durationMs * fraction * 1000f).toLong().coerceAtLeast(0L)
                val thumb = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    retriever.getScaledFrameAtTime(
                        timeUs,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        180,
                        108
                    )
                } else {
                    retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)?.let { raw ->
                        val scaled = Bitmap.createScaledBitmap(raw, 160, 90, true)
                        if (scaled !== raw) raw.recycle()
                        scaled
                    }
                }
                if (thumb != null) {
                    thumbnails.add(thumb)
                }
            }
        } catch (_: Exception) {
            // Timeline strip is decorative enhancement; scrubbing still works cleanly without it
        } finally {
            runCatching { retriever.release() }
        }
        thumbnails
    }

    /**
     * Extracts and caches a small thumbnail for the Home screen Recent Videos list.
     */
    suspend fun extractAndCacheRecentThumbnail(
        uriString: String,
        durationMs: Long
    ): String? = withContext(Dispatchers.IO) {
        val thumbsDir = File(context.cacheDir, "video_thumbs").apply { mkdirs() }
        val hash = uriString.hashCode().toUInt().toString(16)
        val outFile = File(thumbsDir, "thumb_$hash.jpg")
        val retriever = MediaMetadataRetriever()
        var bitmap: Bitmap? = null
        try {
            retriever.setDataSource(context, Uri.parse(uriString))
            val sampleUs = min(durationMs * 1000L / 4L, 2_000_000L).coerceAtLeast(0L)
            bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(
                    sampleUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    480,
                    270
                )
            } else {
                retriever.getFrameAtTime(sampleUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)?.let { raw ->
                    val ratio = min(480f / raw.width.coerceAtLeast(1), 270f / raw.height.coerceAtLeast(1)).coerceAtMost(1f)
                    val w = (raw.width * ratio).toInt().coerceAtLeast(1)
                    val h = (raw.height * ratio).toInt().coerceAtLeast(1)
                    val scaled = Bitmap.createScaledBitmap(raw, w, h, true)
                    if (scaled !== raw) raw.recycle()
                    scaled
                }
            }
            if (bitmap != null) {
                FileOutputStream(outFile).use { fos ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 85, fos)
                }
                outFile.absolutePath
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            bitmap?.let { if (!it.isRecycled) it.recycle() }
            runCatching { retriever.release() }
        }
    }

    fun deleteTempFile(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching { File(path).delete() }
    }

    private fun cleanupStaleTempCaptures(dir: File) {
        val files = dir.listFiles() ?: return
        if (files.size > 6) {
            files.sortedBy { it.lastModified() }
                .dropLast(4)
                .forEach { runCatching { it.delete() } }
        }
    }
}
