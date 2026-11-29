package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.VideoToImageRepository
import com.example.data.local.RecentVideoEntity
import com.example.model.ExtractedFrame
import com.example.model.FrameExtractionResult
import com.example.model.SaveImageResult
import com.example.model.SavedFrameRecord
import com.example.model.VideoInspectionResult
import com.example.model.VideoMetadata
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ActiveVideoUiState {
    data object Idle : ActiveVideoUiState
    data object Loading : ActiveVideoUiState
    data class Ready(
        val metadata: VideoMetadata,
        val timelineThumbnails: List<Bitmap> = emptyList(),
        val isLoadingThumbnails: Boolean = true
    ) : ActiveVideoUiState

    data class Error(
        val title: String,
        val message: String,
        val technicalDetail: String? = null
    ) : ActiveVideoUiState
}

sealed interface ExtractionUiState {
    data object Idle : ExtractionUiState
    data class Extracting(val targetTimestampMs: Long) : ExtractionUiState
    data class Captured(
        val frame: ExtractedFrame,
        val isSaving: Boolean = false,
        val savedRecord: SavedFrameRecord? = null,
        val saveError: String? = null,
        val needsLegacyPermission: Boolean = false
    ) : ExtractionUiState

    data class Error(
        val title: String,
        val message: String
    ) : ExtractionUiState
}

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    val repository = VideoToImageRepository(application.applicationContext)

    val recentVideos: StateFlow<List<RecentVideoEntity>> = repository.recentVideos
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val savedFrames: StateFlow<List<SavedFrameRecord>> = repository.savedFrames
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _activeVideoState = MutableStateFlow<ActiveVideoUiState>(ActiveVideoUiState.Idle)
    val activeVideoState: StateFlow<ActiveVideoUiState> = _activeVideoState.asStateFlow()

    private val _extractionState = MutableStateFlow<ExtractionUiState>(ExtractionUiState.Idle)
    val extractionState: StateFlow<ExtractionUiState> = _extractionState.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private var thumbnailJob: Job? = null
    private var openVideoJob: Job? = null
    private var extractionJob: Job? = null

    init {
        refreshSavedFrames()
    }

    fun openVideoUri(uri: Uri, onReadyToNavigate: () -> Unit = {}) {
        openVideoJob?.cancel()
        thumbnailJob?.cancel()
        recycleCurrentTimelineThumbnails()

        _activeVideoState.value = ActiveVideoUiState.Loading
        _extractionState.value = ExtractionUiState.Idle
        onReadyToNavigate()

        openVideoJob = viewModelScope.launch {
            when (val result = repository.inspectAndRecordVideo(uri)) {
                is VideoInspectionResult.Error -> {
                    _activeVideoState.value = ActiveVideoUiState.Error(
                        title = result.title,
                        message = result.message,
                        technicalDetail = result.technicalDetail
                    )
                }

                is VideoInspectionResult.Success -> {
                    val metadata = result.metadata
                    _activeVideoState.value = ActiveVideoUiState.Ready(
                        metadata = metadata,
                        timelineThumbnails = emptyList(),
                        isLoadingThumbnails = metadata.durationMs > 0L
                    )
                    if (metadata.durationMs > 0L) {
                        loadTimelineThumbnails(metadata)
                    }
                }
            }
        }
    }

    private fun loadTimelineThumbnails(metadata: VideoMetadata) {
        thumbnailJob?.cancel()
        thumbnailJob = viewModelScope.launch {
            val strip = repository.extractTimelineThumbnails(
                uriString = metadata.uriString,
                durationMs = metadata.durationMs,
                count = 10
            )
            val current = _activeVideoState.value
            if (current is ActiveVideoUiState.Ready && current.metadata.uriString == metadata.uriString) {
                _activeVideoState.value = current.copy(
                    timelineThumbnails = strip,
                    isLoadingThumbnails = false
                )
            } else {
                strip.forEach { if (!it.isRecycled) it.recycle() }
            }
        }
    }

    fun captureFrameAt(timestampMs: Long, onCaptured: () -> Unit) {
        val currentVideo = _activeVideoState.value as? ActiveVideoUiState.Ready ?: return
        if (_extractionState.value is ExtractionUiState.Extracting) return

        // Clean up any previous unsaved temp PNG before starting a new extraction
        val prev = _extractionState.value
        if (prev is ExtractionUiState.Captured) {
            repository.cleanupTempCapture(prev.frame.tempPngFilePath)
        }

        _extractionState.value = ExtractionUiState.Extracting(timestampMs)

        extractionJob?.cancel()
        extractionJob = viewModelScope.launch {
            when (val result = repository.extractOriginalResolutionFrame(currentVideo.metadata, timestampMs)) {
                is FrameExtractionResult.Success -> {
                    _extractionState.value = ExtractionUiState.Captured(frame = result.frame)
                    onCaptured()
                }

                is FrameExtractionResult.Error -> {
                    _extractionState.value = ExtractionUiState.Error(
                        title = result.title,
                        message = result.message
                    )
                    _snackbarMessage.value = "${result.title}: ${result.message}"
                }
            }
        }
    }

    fun saveCurrentCaptureToGallery() {
        val current = _extractionState.value as? ExtractionUiState.Captured ?: return
        if (current.isSaving || current.savedRecord != null) return

        _extractionState.value = current.copy(
            isSaving = true,
            saveError = null,
            needsLegacyPermission = false
        )

        viewModelScope.launch {
            when (val result = repository.saveExtractedFrameToGallery(current.frame)) {
                is SaveImageResult.Success -> {
                    _extractionState.value = current.copy(
                        isSaving = false,
                        savedRecord = result.record,
                        saveError = null,
                        needsLegacyPermission = false
                    )
                    _snackbarMessage.value = "Saved lossless PNG (${result.record.width}×${result.record.height}) to Pictures/Video to Image"
                }

                is SaveImageResult.PermissionRequired -> {
                    _extractionState.value = current.copy(
                        isSaving = false,
                        needsLegacyPermission = true
                    )
                }

                is SaveImageResult.Error -> {
                    _extractionState.value = current.copy(
                        isSaving = false,
                        saveError = result.message
                    )
                    _snackbarMessage.value = result.message
                }
            }
        }
    }

    fun clearCurrentCapture() {
        val current = _extractionState.value
        if (current is ExtractionUiState.Captured) {
            repository.cleanupTempCapture(current.frame.tempPngFilePath)
        }
        _extractionState.value = ExtractionUiState.Idle
    }

    fun removeRecentVideo(uriString: String) {
        viewModelScope.launch {
            repository.removeRecentVideo(uriString)
        }
    }

    fun observeSavedFrame(id: Long): Flow<SavedFrameRecord?> = repository.observeSavedFrame(id)

    fun deleteSavedFrame(record: SavedFrameRecord, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteSavedFrame(record)
            _snackbarMessage.value = "Deleted ${record.fileName}"
            onDeleted()
        }
    }

    fun refreshSavedFrames() {
        viewModelScope.launch {
            repository.syncSavedFramesWithMediaStore()
        }
    }

    fun showMessage(message: String) {
        _snackbarMessage.value = message
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    private fun recycleCurrentTimelineThumbnails() {
        val current = _activeVideoState.value
        if (current is ActiveVideoUiState.Ready) {
            current.timelineThumbnails.forEach { if (!it.isRecycled) it.recycle() }
        }
    }

    override fun onCleared() {
        super.onCleared()
        thumbnailJob?.cancel()
        openVideoJob?.cancel()
        extractionJob?.cancel()
        recycleCurrentTimelineThumbnails()
        val current = _extractionState.value
        if (current is ExtractionUiState.Captured) {
            repository.cleanupTempCapture(current.frame.tempPngFilePath)
        }
    }
}
