package com.example.model

data class HdrInfo(
    val isHdr: Boolean,
    val label: String,
    val transferName: String,
    val toneMappingNotice: String?
)

data class DecoderCapability(
    val isHardwareSupported: Boolean,
    val maxSupportedWidth: Int?,
    val maxSupportedHeight: Int?,
    val warningMessage: String?
)

data class VideoMetadata(
    val uriString: String,
    val displayName: String,
    val durationMs: Long,
    val rawWidth: Int,
    val rawHeight: Int,
    val rotationDegrees: Int,
    val displayWidth: Int,
    val displayHeight: Int,
    val fps: Float,
    val bitrateBps: Long,
    val codecMime: String,
    val codecDisplayName: String,
    val containerMime: String,
    val fileSizeBytes: Long,
    val totalFrameCount: Int?,
    val hdrInfo: HdrInfo,
    val decoderCapability: DecoderCapability
) {
    val frameStepMs: Long
        get() = if (fps > 1f) (1000.0 / fps.toDouble()).toLong().coerceAtLeast(1L) else 33L

    val frameStepUs: Long
        get() = if (fps > 1f) (1_000_000.0 / fps.toDouble()).toLong().coerceAtLeast(1_000L) else 33_333L

    val hasValidResolution: Boolean
        get() = displayWidth > 0 && displayHeight > 0
}

sealed interface VideoInspectionResult {
    data class Success(val metadata: VideoMetadata) : VideoInspectionResult
    data class Error(
        val title: String,
        val message: String,
        val technicalDetail: String? = null
    ) : VideoInspectionResult
}

data class ExtractedFrame(
    val tempPngFilePath: String,
    val width: Int,
    val height: Int,
    val fileSizeBytes: Long,
    val timestampMs: Long,
    val sourceVideoUri: String,
    val sourceVideoName: String,
    val sourceWidth: Int,
    val sourceHeight: Int,
    val wasToneMapped: Boolean,
    val hdrSourceLabel: String?,
    val resolutionWarning: String?,
    val extractionDurationMs: Long
)

sealed interface FrameExtractionResult {
    data class Success(val frame: ExtractedFrame) : FrameExtractionResult
    data class Error(
        val title: String,
        val message: String
    ) : FrameExtractionResult
}

data class SavedFrameRecord(
    val id: Long,
    val mediaStoreUri: String,
    val fileName: String,
    val sourceVideoName: String,
    val sourceVideoUri: String,
    val timestampMs: Long,
    val width: Int,
    val height: Int,
    val fileSizeBytes: Long,
    val createdAt: Long,
    val wasToneMapped: Boolean,
    val hdrSourceLabel: String?,
    val resolutionWarning: String?
)

sealed interface SaveImageResult {
    data class Success(val record: SavedFrameRecord) : SaveImageResult
    data object PermissionRequired : SaveImageResult
    data class Error(val message: String) : SaveImageResult
}
