package com.example.media

import android.content.Context
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import com.example.model.DecoderCapability
import com.example.model.Formatters
import com.example.model.HdrInfo
import com.example.model.VideoInspectionResult
import com.example.model.VideoMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class VideoMetadataInspector(private val context: Context) {

    suspend fun inspect(uri: Uri): VideoInspectionResult = withContext(Dispatchers.IO) {
        val contentResolver = context.contentResolver

        // Verify URI is readable before invoking native extractors
        try {
            contentResolver.openAssetFileDescriptor(uri, "r")?.use { /* readable */ }
                ?: return@withContext VideoInspectionResult.Error(
                    title = "File Unavailable",
                    message = "Unable to open this video file. It may have been moved, deleted, or permission expired."
                )
        } catch (e: SecurityException) {
            return@withContext VideoInspectionResult.Error(
                title = "Permission Required",
                message = "Access to this video file is no longer permitted. Please select it again using ADD VIDEO.",
                technicalDetail = e.message
            )
        } catch (e: Exception) {
            return@withContext VideoInspectionResult.Error(
                title = "Cannot Open File",
                message = "This file could not be read from device storage.",
                technicalDetail = e.message
            )
        }

        var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "Video"
        var fileSizeBytes = 0L
        val containerMime = contentResolver.getType(uri).orEmpty().ifBlank { "video/*" }

        try {
            contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) {
                        cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        fileSizeBytes = cursor.getLong(sizeIdx)
                    }
                }
            }
        } catch (_: Exception) {
            // Non-fatal: fallback displayName and 0 size remain
        }

        var rawWidth = 0
        var rawHeight = 0
        var rotation = 0
        var durationMs = 0L
        var bitrateBps = 0L
        var fps = 0f
        var codecMime = ""
        var totalFrameCount: Int? = null
        var colorTransfer: Int? = null

        val extractor = MediaExtractor()
        var hasVideoTrack = false
        try {
            extractor.setDataSource(context, uri, null)
            for (index in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(index)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/")) {
                    hasVideoTrack = true
                    codecMime = mime
                    if (format.containsKey(MediaFormat.KEY_WIDTH)) {
                        rawWidth = format.getInteger(MediaFormat.KEY_WIDTH)
                    }
                    if (format.containsKey(MediaFormat.KEY_HEIGHT)) {
                        rawHeight = format.getInteger(MediaFormat.KEY_HEIGHT)
                    }
                    if (format.containsKey(MediaFormat.KEY_ROTATION)) {
                        rotation = format.getInteger(MediaFormat.KEY_ROTATION)
                    }
                    if (format.containsKey(MediaFormat.KEY_DURATION)) {
                        durationMs = format.getLong(MediaFormat.KEY_DURATION) / 1000L
                    }
                    if (format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                        fps = runCatching { format.getFloat(MediaFormat.KEY_FRAME_RATE) }
                            .getOrElse {
                                runCatching { format.getInteger(MediaFormat.KEY_FRAME_RATE).toFloat() }
                                    .getOrDefault(0f)
                            }
                    }
                    if (format.containsKey(MediaFormat.KEY_COLOR_TRANSFER)) {
                        colorTransfer = format.getInteger(MediaFormat.KEY_COLOR_TRANSFER)
                    }
                    break
                }
            }
        } catch (e: Exception) {
            // Continue to MediaMetadataRetriever fallback before failing
        } finally {
            runCatching { extractor.release() }
        }

        val retriever = MediaMetadataRetriever()
        var retrieverSucceeded = false
        try {
            retriever.setDataSource(context, uri)
            retrieverSucceeded = true

            val hasVideo = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)
            if (hasVideo != null && hasVideo.equals("no", ignoreCase = true) && !hasVideoTrack) {
                return@withContext VideoInspectionResult.Error(
                    title = "No Video Track Found",
                    message = "The selected file does not contain a playable video track."
                )
            }

            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.takeIf { it > 0L }
                ?.let { durationMs = it }

            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull()
                ?.takeIf { it > 0 }
                ?.let { if (rawWidth <= 0) rawWidth = it }

            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull()
                ?.takeIf { it > 0 }
                ?.let { if (rawHeight <= 0) rawHeight = it }

            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull()
                ?.let { rotation = it }

            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toLongOrNull()
                ?.let { bitrateBps = it }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)
                    ?.toIntOrNull()
                    ?.takeIf { it > 0 }
                    ?.let { frameCount ->
                        totalFrameCount = frameCount
                        if (fps <= 0f && durationMs > 0L) {
                            fps = (frameCount * 1000f) / durationMs.toFloat()
                        }
                    }
            }

            if (fps <= 0f) {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)
                    ?.toFloatOrNull()
                    ?.takeIf { it > 0f }
                    ?.let { fps = it }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && colorTransfer == null) {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_COLOR_TRANSFER)
                    ?.toIntOrNull()
                    ?.let { colorTransfer = it }
            }
        } catch (e: Exception) {
            if (!hasVideoTrack) {
                return@withContext VideoInspectionResult.Error(
                    title = "Unsupported or Corrupted Video",
                    message = "Android's media framework could not read this file. It may be corrupted or use an unsupported container/codec on this device.",
                    technicalDetail = e.message
                )
            }
        } finally {
            runCatching { retriever.release() }
        }

        if (!hasVideoTrack && !retrieverSucceeded) {
            return@withContext VideoInspectionResult.Error(
                title = "Unsupported Video Format",
                message = "No supported video track was detected in \"$displayName\"."
            )
        }

        if (durationMs <= 0L && rawWidth <= 0 && rawHeight <= 0) {
            return@withContext VideoInspectionResult.Error(
                title = "Corrupted Video File",
                message = "Could not determine valid video dimensions or duration for \"$displayName\"."
            )
        }

        val normalizedRotation = ((rotation % 360) + 360) % 360
        val isSwapped = normalizedRotation == 90 || normalizedRotation == 270
        val displayWidth = if (isSwapped) rawHeight else rawWidth
        val displayHeight = if (isSwapped) rawWidth else rawHeight

        val hdrInfo = resolveHdrInfo(codecMime, colorTransfer)
        val decoderCapability = checkDecoderCapability(codecMime, rawWidth, rawHeight, displayWidth, displayHeight)

        VideoInspectionResult.Success(
            VideoMetadata(
                uriString = uri.toString(),
                displayName = displayName,
                durationMs = durationMs.coerceAtLeast(0L),
                rawWidth = rawWidth,
                rawHeight = rawHeight,
                rotationDegrees = normalizedRotation,
                displayWidth = displayWidth,
                displayHeight = displayHeight,
                fps = fps.coerceIn(0f, 240f),
                bitrateBps = bitrateBps,
                codecMime = codecMime.ifBlank { containerMime },
                codecDisplayName = Formatters.friendlyCodecName(codecMime.ifBlank { containerMime }),
                containerMime = containerMime,
                fileSizeBytes = fileSizeBytes,
                totalFrameCount = totalFrameCount,
                hdrInfo = hdrInfo,
                decoderCapability = decoderCapability
            )
        )
    }

    private fun resolveHdrInfo(codecMime: String, colorTransfer: Int?): HdrInfo {
        if (codecMime.equals("video/dolby-vision", ignoreCase = true)) {
            return HdrInfo(
                isHdr = true,
                label = "Dolby Vision",
                transferName = "Dolby Vision HDR",
                toneMappingNotice = "Dolby Vision HDR detected. Exported 8-bit PNG frames are tone-mapped to sRGB by the Android decoder."
            )
        }
        return when (colorTransfer) {
            MediaFormat.COLOR_TRANSFER_ST2084 -> HdrInfo(
                isHdr = true,
                label = "HDR10",
                transferName = "PQ (ST 2084)",
                toneMappingNotice = "HDR10 (PQ) video detected. Exported 8-bit PNG frames undergo SDR tone-mapping during native decoding."
            )
            MediaFormat.COLOR_TRANSFER_HLG -> HdrInfo(
                isHdr = true,
                label = "HLG HDR",
                transferName = "Hybrid Log-Gamma (HLG)",
                toneMappingNotice = "HLG HDR video detected. Exported 8-bit PNG frames undergo SDR tone-mapping during native decoding."
            )
            else -> HdrInfo(
                isHdr = false,
                label = "SDR",
                transferName = "Standard Dynamic Range (Rec.709)",
                toneMappingNotice = null
            )
        }
    }

    private fun checkDecoderCapability(
        codecMime: String,
        rawWidth: Int,
        rawHeight: Int,
        displayWidth: Int,
        displayHeight: Int
    ): DecoderCapability {
        if (codecMime.isBlank() || !codecMime.startsWith("video/") || rawWidth <= 0 || rawHeight <= 0) {
            return DecoderCapability(
                isHardwareSupported = true,
                maxSupportedWidth = null,
                maxSupportedHeight = null,
                warningMessage = null
            )
        }

        return try {
            val codecList = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            var matchedAnyDecoder = false
            var sizeSupported = false
            var maxW = 0
            var maxH = 0

            for (info in codecList.codecInfos) {
                if (info.isEncoder) continue
                if (!info.supportedTypes.any { it.equals(codecMime, ignoreCase = true) }) continue
                matchedAnyDecoder = true
                val capabilities = runCatching { info.getCapabilitiesForType(codecMime) }.getOrNull()
                val videoCaps = capabilities?.videoCapabilities ?: continue

                val wUpper = videoCaps.supportedWidths.upper
                val hUpper = videoCaps.supportedHeights.upper
                if (wUpper * hUpper > maxW * maxH) {
                    maxW = wUpper
                    maxH = hUpper
                }
                if (videoCaps.isSizeSupported(rawWidth, rawHeight) ||
                    videoCaps.isSizeSupported(rawHeight, rawWidth)
                ) {
                    sizeSupported = true
                }
            }

            if (!matchedAnyDecoder) {
                DecoderCapability(
                    isHardwareSupported = false,
                    maxSupportedWidth = null,
                    maxSupportedHeight = null,
                    warningMessage = "No native Android decoder found for ${Formatters.friendlyCodecName(codecMime)} on this device. Frame extraction may fail."
                )
            } else if (!sizeSupported) {
                DecoderCapability(
                    isHardwareSupported = false,
                    maxSupportedWidth = maxW.takeIf { it > 0 },
                    maxSupportedHeight = maxH.takeIf { it > 0 },
                    warningMessage = "This device's ${Formatters.friendlyCodecName(codecMime)} decoder reports a maximum of ${maxW}×${maxH}, below the source ${displayWidth}×${displayHeight}. Captured frames will never be artificially upscaled."
                )
            } else {
                DecoderCapability(
                    isHardwareSupported = true,
                    maxSupportedWidth = maxW.takeIf { it > 0 },
                    maxSupportedHeight = maxH.takeIf { it > 0 },
                    warningMessage = null
                )
            }
        } catch (_: Exception) {
            DecoderCapability(
                isHardwareSupported = true,
                maxSupportedWidth = null,
                maxSupportedHeight = null,
                warningMessage = null
            )
        }
    }
}
