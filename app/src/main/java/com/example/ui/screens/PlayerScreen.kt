package com.example.ui.screens

import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FirstPage
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LastPage
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.model.Formatters
import com.example.model.VideoMetadata
import com.example.ui.components.PrecisionTimeline
import com.example.ui.components.ShutterCaptureButton
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MonoBadgeStyle
import com.example.ui.theme.MonoTimestampStyle
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.OnVioletContainer
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceBorderSubtle
import com.example.ui.theme.SurfaceLevel1
import com.example.ui.theme.SurfaceLevel2
import com.example.ui.theme.SurfaceLevel3
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletContainer
import com.example.ui.theme.VioletGlow
import com.example.ui.theme.VioletPrimary
import com.example.ui.theme.VioletVibrant
import com.example.ui.viewmodel.ActiveVideoUiState
import com.example.ui.viewmodel.ExtractionUiState
import kotlinx.coroutines.delay

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    videoState: ActiveVideoUiState,
    extractionState: ExtractionUiState,
    onBack: () -> Unit,
    onChooseAnotherVideo: (Uri) -> Unit,
    onCaptureFrame: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onChooseAnotherVideo(uri)
        }
    }

    var showInfoSheet by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        when (videoState) {
            is ActiveVideoUiState.Idle,
            is ActiveVideoUiState.Loading -> {
                PlayerLoadingContent(onBack = onBack)
            }

            is ActiveVideoUiState.Error -> {
                PlayerErrorContent(
                    title = videoState.title,
                    message = videoState.message,
                    technicalDetail = videoState.technicalDetail,
                    onBack = onBack,
                    onPickAnother = { videoPickerLauncher.launch(arrayOf("video/*")) }
                )
            }

            is ActiveVideoUiState.Ready -> {
                PlayerReadyContent(
                    state = videoState,
                    isExtracting = extractionState is ExtractionUiState.Extracting,
                    onBack = onBack,
                    onShowInfo = { showInfoSheet = true },
                    onCaptureFrame = onCaptureFrame,
                    onPickAnother = { videoPickerLauncher.launch(arrayOf("video/*")) }
                )

                if (showInfoSheet) {
                    ModalBottomSheet(
                        onDismissRequest = { showInfoSheet = false },
                        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                        containerColor = SurfaceLevel1,
                        contentColor = TextPrimary
                    ) {
                        VideoInfoSheetContent(metadata = videoState.metadata)
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun PlayerReadyContent(
    state: ActiveVideoUiState.Ready,
    isExtracting: Boolean,
    onBack: () -> Unit,
    onShowInfo: () -> Unit,
    onCaptureFrame: (Long) -> Unit,
    onPickAnother: () -> Unit
) {
    val metadata = state.metadata
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var isPlaying by remember(metadata.uriString) { mutableStateOf(false) }
    var currentPositionMs by remember(metadata.uriString) { mutableLongStateOf(0L) }
    var effectiveDurationMs by remember(metadata.uriString) {
        mutableLongStateOf(metadata.durationMs.coerceAtLeast(0L))
    }
    var isScrubbing by remember(metadata.uriString) { mutableStateOf(false) }
    var playbackError by remember(metadata.uriString) { mutableStateOf<String?>(null) }
    var showShutterFlash by remember { mutableStateOf(false) }

    val flashAlpha by animateFloatAsState(
        targetValue = if (showShutterFlash) 0.55f else 0f,
        animationSpec = tween(durationMillis = 160),
        label = "shutter_flash_alpha"
    )

    LaunchedEffect(showShutterFlash) {
        if (showShutterFlash) {
            delay(170L)
            showShutterFlash = false
        }
    }

    val exoPlayer = remember(metadata.uriString) {
        ExoPlayer.Builder(context)
            .build()
            .apply {
                setSeekParameters(SeekParameters.EXACT)
                setMediaItem(MediaItem.fromUri(Uri.parse(metadata.uriString)))
                playWhenReady = false
                prepare()
            }
    }

    // Observe ExoPlayer playback state and errors
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    playbackError = null
                    val playerDur = exoPlayer.duration
                    if (playerDur > 0L && effectiveDurationMs <= 0L) {
                        effectiveDurationMs = playerDur
                    }
                }
                if (playbackState == Player.STATE_ENDED) {
                    isPlaying = false
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isPlaying = false
                playbackError = "Playback preview unavailable (${error.errorCodeName}). Frame extraction may still work if the system decoder supports this codec."
            }
        }
        exoPlayer.addListener(listener)

        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                exoPlayer.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // High-frequency position sync loop while playing
    LaunchedEffect(exoPlayer, isPlaying, isScrubbing) {
        while (isPlaying && !isScrubbing) {
            currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            val playerDur = exoPlayer.duration
            if (playerDur > 0L && playerDur != effectiveDurationMs) {
                effectiveDurationMs = playerDur
            }
            delay(33L)
        }
    }

    fun seekPreciselyTo(targetMs: Long) {
        val clamped = if (effectiveDurationMs > 0L) {
            targetMs.coerceIn(0L, effectiveDurationMs)
        } else {
            targetMs.coerceAtLeast(0L)
        }
        currentPositionMs = clamped
        exoPlayer.seekTo(clamped)
    }

    fun stepFrame(direction: Int) {
        exoPlayer.pause()
        val step = metadata.frameStepMs
        val target = currentPositionMs + (direction * step)
        seekPreciselyTo(target)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBackground),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Top Studio Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 840.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("player_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = TextPrimary
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = metadata.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (metadata.hasValidResolution) {
                        Text(
                            text = "${metadata.displayWidth}×${metadata.displayHeight} • ${Formatters.resolutionTierLabel(metadata.displayWidth, metadata.displayHeight)}",
                            style = MonoBadgeStyle,
                            color = VioletGlow
                        )
                    }
                    if (metadata.hdrInfo.isHdr) {
                        Surface(
                            color = AmberContainer,
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = metadata.hdrInfo.label,
                                style = MonoBadgeStyle,
                                color = AmberWarning,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }

            IconButton(
                onClick = onShowInfo,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("video_info_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = stringResource(R.string.cd_video_info),
                    tint = TextSecondary
                )
            }
        }

        // Optional HDR / Decoder Warning Strip
        val warningText = metadata.decoderCapability.warningMessage
            ?: metadata.hdrInfo.toneMappingNotice
        if (warningText != null || playbackError != null) {
            Surface(
                color = if (playbackError != null) CrimsonContainer else AmberContainer,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    1.dp,
                    if (playbackError != null) CrimsonError.copy(alpha = 0.4f) else AmberWarning.copy(alpha = 0.35f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 840.dp)
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = if (playbackError != null) CrimsonError else AmberWarning,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = playbackError ?: warningText.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 2. Video Preview Viewport
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.Black)
                .border(1.dp, SurfaceBorderSubtle, RoundedCornerShape(20.dp))
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        player = exoPlayer
                    }
                },
                update = { view ->
                    if (view.player !== exoPlayer) {
                        view.player = exoPlayer
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // Crisp camera shutter flash feedback
            if (flashAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.White.copy(alpha = flashAlpha))
                )
            }

            // Live timestamp & frame rate HUD overlay
            Surface(
                color = ObsidianBackground.copy(alpha = 0.78f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, SurfaceBorder),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = Formatters.formatTimestamp(currentPositionMs, includeMillis = true),
                        style = MonoTimestampStyle,
                        color = TextPrimary
                    )
                    if (metadata.fps > 0f) {
                        Text(
                            text = Formatters.formatFps(metadata.fps),
                            style = MonoBadgeStyle,
                            color = VioletGlow
                        )
                    }
                }
            }

            // Extracting progress overlay badge
            androidx.compose.animation.AnimatedVisibility(
                visible = isExtracting,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Surface(
                    color = ObsidianBackground.copy(alpha = 0.90f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, VioletVibrant.copy(alpha = 0.6f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
                    ) {
                        CircularProgressIndicator(
                            color = VioletGlow,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.player_extracting),
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                    }
                }
            }
        }

        // 3. Control Deck (Transport + Precision Timeline + Central Capture Shutter)
        Surface(
            color = SurfaceLevel1,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            border = BorderStroke(1.dp, SurfaceBorderSubtle),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 840.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                // Playback & Frame-by-Frame Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TransportButton(
                        icon = Icons.Rounded.FirstPage,
                        contentDescription = stringResource(R.string.cd_jump_start),
                        testTag = "jump_start_button",
                        onClick = {
                            exoPlayer.pause()
                            seekPreciselyTo(0L)
                        }
                    )

                    FrameStepButton(
                        icon = Icons.Rounded.SkipPrevious,
                        label = "-1f",
                        contentDescription = stringResource(R.string.cd_prev_frame),
                        testTag = "prev_frame_button",
                        onClick = { stepFrame(-1) }
                    )

                    // Play / Pause pill
                    Surface(
                        color = SurfaceLevel3,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, VioletVibrant.copy(alpha = 0.45f)),
                        modifier = Modifier.size(54.dp)
                    ) {
                        IconButton(
                            onClick = {
                                if (exoPlayer.isPlaying) {
                                    exoPlayer.pause()
                                } else {
                                    if (exoPlayer.playbackState == Player.STATE_ENDED) {
                                        exoPlayer.seekTo(0L)
                                    }
                                    exoPlayer.play()
                                }
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("play_pause_button")
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(if (isPlaying) R.string.cd_pause else R.string.cd_play),
                                tint = TextPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    FrameStepButton(
                        icon = Icons.Rounded.SkipNext,
                        label = "+1f",
                        contentDescription = stringResource(R.string.cd_next_frame),
                        testTag = "next_frame_button",
                        onClick = { stepFrame(1) }
                    )

                    TransportButton(
                        icon = Icons.Rounded.LastPage,
                        contentDescription = stringResource(R.string.cd_jump_end),
                        testTag = "jump_end_button",
                        onClick = {
                            exoPlayer.pause()
                            val endPos = (effectiveDurationMs - metadata.frameStepMs).coerceAtLeast(0L)
                            seekPreciselyTo(endPos)
                        }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Precision Horizontal Video Timeline
                PrecisionTimeline(
                    currentPositionMs = currentPositionMs,
                    durationMs = effectiveDurationMs,
                    thumbnails = state.timelineThumbnails,
                    isLoadingThumbnails = state.isLoadingThumbnails,
                    onScrubStart = {
                        isScrubbing = true
                        exoPlayer.pause()
                    },
                    onScrubTo = { targetMs ->
                        seekPreciselyTo(targetMs)
                    },
                    onScrubEnd = { finalMs ->
                        isScrubbing = false
                        seekPreciselyTo(finalMs)
                    }
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Large Central Camera Shutter Button
                ShutterCaptureButton(
                    isExtracting = isExtracting,
                    enabled = true,
                    onClick = {
                        exoPlayer.pause()
                        val captureMs = exoPlayer.currentPosition.coerceAtLeast(currentPositionMs)
                        currentPositionMs = captureMs
                        showShutterFlash = true
                        onCaptureFrame(captureMs)
                    }
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = if (isExtracting) {
                        stringResource(R.string.player_extracting)
                    } else if (metadata.hasValidResolution) {
                        "Capture ${metadata.displayWidth}×${metadata.displayHeight} Lossless PNG"
                    } else {
                        "Capture Lossless PNG"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isExtracting) VioletGlow else TextSecondary
                )
            }
        }
    }
}

@Composable
private fun TransportButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = TextSecondary,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
private fun FrameStepButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        color = SurfaceLevel2,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, SurfaceBorder),
        onClick = onClick,
        modifier = Modifier
            .height(48.dp)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = VioletGlow,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MonoBadgeStyle,
                color = TextPrimary
            )
        }
    }
}

@Composable
private fun PlayerLoadingContent(onBack: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(color = VioletVibrant)
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Inspecting video stream & decoder capabilities…",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
    }
}

@Composable
private fun PlayerErrorContent(
    title: String,
    message: String,
    technicalDetail: String?,
    onBack: () -> Unit,
    onPickAnother: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("player_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = TextPrimary
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(CrimsonContainer)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = CrimsonError,
                    modifier = Modifier.size(36.dp)
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
            if (!technicalDetail.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = SurfaceLevel2,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = technicalDetail,
                        style = MonoBadgeStyle,
                        color = TextMuted,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = onPickAnother,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VioletPrimary,
                    contentColor = TextPrimary
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .height(50.dp)
                    .testTag("choose_another_video_button")
            ) {
                Text(text = stringResource(R.string.player_choose_another))
            }
        }
    }
}

@Composable
private fun VideoInfoSheetContent(metadata: VideoMetadata) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 8.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.player_info_title),
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary
        )

        InfoRow("File Name", metadata.displayName)
        InfoRow(
            "Display Resolution",
            if (metadata.hasValidResolution) {
                "${metadata.displayWidth} × ${metadata.displayHeight} (${Formatters.resolutionTierLabel(metadata.displayWidth, metadata.displayHeight)}, ${Formatters.formatMegapixels(metadata.displayWidth, metadata.displayHeight)})"
            } else {
                "Unknown"
            }
        )
        if (metadata.rotationDegrees != 0) {
            InfoRow("Coded Dimensions", "${metadata.rawWidth} × ${metadata.rawHeight} (Rotated ${metadata.rotationDegrees}°)")
        }
        InfoRow("Duration", Formatters.formatTimestamp(metadata.durationMs, includeMillis = true))
        InfoRow("Frame Rate", Formatters.formatFps(metadata.fps))
        InfoRow("Video Codec", "${metadata.codecDisplayName} (${metadata.codecMime})")
        InfoRow("Container", metadata.containerMime)
        InfoRow("Bitrate", Formatters.formatBitrate(metadata.bitrateBps))
        InfoRow("File Size", Formatters.formatFileSize(metadata.fileSizeBytes))
        InfoRow("Color / Dynamic Range", "${metadata.hdrInfo.label} — ${metadata.hdrInfo.transferName}")
        InfoRow(
            "Device Decoder Check",
            if (metadata.decoderCapability.isHardwareSupported) {
                val cap = if (metadata.decoderCapability.maxSupportedWidth != null && metadata.decoderCapability.maxSupportedHeight != null) {
                    " (up to ${metadata.decoderCapability.maxSupportedWidth}×${metadata.decoderCapability.maxSupportedHeight})"
                } else ""
                "Supported$cap"
            } else {
                metadata.decoderCapability.warningMessage ?: "Limited hardware decoder support"
            },
            valueColor = if (metadata.decoderCapability.isHardwareSupported) EmeraldSuccess else AmberWarning
        )

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
    valueColor: Color = TextPrimary
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = TextMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = valueColor
        )
        HorizontalDivider(
            color = SurfaceBorderSubtle,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}
