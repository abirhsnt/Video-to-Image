package com.example.ui.screens

import android.Manifest
import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.media.MediaStoreImageSaver
import com.example.model.Formatters
import com.example.ui.components.ZoomableImageCanvas
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MonoBadgeStyle
import com.example.ui.theme.MonoTimestampStyle
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.OnVioletContainer
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceBorderSubtle
import com.example.ui.theme.SurfaceLevel1
import com.example.ui.theme.SurfaceLevel2
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletContainer
import com.example.ui.theme.VioletGlow
import com.example.ui.theme.VioletPrimary
import com.example.ui.viewmodel.ExtractionUiState
import java.io.File

@Composable
fun CapturePreviewScreen(
    extractionState: ExtractionUiState,
    mediaStoreSaver: MediaStoreImageSaver,
    onSaveToGallery: () -> Unit,
    onCaptureAnother: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // Only used on Android 8.0–9 (API 26–28) when WRITE_EXTERNAL_STORAGE is required.
    // Android 10+ uses zero-permission scoped MediaStore.
    val legacyPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onSaveToGallery()
        } else {
            onShowMessage("Storage permission is needed on Android 8–9 to save to Pictures/Video to Image.")
        }
    }

    val captured = extractionState as? ExtractionUiState.Captured

    LaunchedEffect(captured?.needsLegacyPermission) {
        if (captured?.needsLegacyPermission == true) {
            legacyPermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
    }

    if (captured == null) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .fillMaxSize()
                .background(ObsidianBackground)
        ) {
            CircularProgressIndicator(color = VioletGlow)
        }
        return
    }

    val frame = captured.frame
    val savedRecord = captured.savedRecord

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBackground)
    ) {
        // 1. Full-Screen Zoomable Lossless PNG Preview
        ZoomableImageCanvas(
            model = File(frame.tempPngFilePath),
            contentDescription = "Extracted lossless PNG frame at ${Formatters.formatDimensions(frame.width, frame.height)}",
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 250.dp)
        )

        // 2. Top Translucent Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsidianBackground.copy(alpha = 0.78f))
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onCaptureAnother,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("preview_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = TextPrimary
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Column {
                    Text(
                        text = stringResource(R.string.preview_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = stringResource(R.string.preview_pinch_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            Surface(
                color = VioletContainer,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, VioletGlow.copy(alpha = 0.4f))
            ) {
                Text(
                    text = stringResource(R.string.preview_format_badge),
                    style = MonoBadgeStyle,
                    color = OnVioletContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        // 3. Bottom Metadata & Export Sheet
        Surface(
            color = SurfaceLevel1,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            border = BorderStroke(1.dp, SurfaceBorder),
            shadowElevation = 12.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 760.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Verified Pixel Metrics Grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricTile(
                        label = stringResource(R.string.preview_resolution_label),
                        value = "${frame.width} × ${frame.height}",
                        subValue = "${Formatters.resolutionTierLabel(frame.width, frame.height)} • ${Formatters.formatMegapixels(frame.width, frame.height)}",
                        highlight = true,
                        modifier = Modifier.weight(1.35f)
                    )
                    MetricTile(
                        label = stringResource(R.string.preview_format_label),
                        value = "PNG",
                        subValue = "Lossless",
                        modifier = Modifier.weight(0.85f)
                    )
                    MetricTile(
                        label = stringResource(R.string.preview_file_size_label),
                        value = Formatters.formatFileSize(frame.fileSizeBytes),
                        subValue = Formatters.formatTimestamp(frame.timestampMs, includeMillis = true),
                        modifier = Modifier.weight(1f)
                    )
                }

                // Transparent HDR Tone-Mapping or Resolution Cap Disclosure
                if (frame.resolutionWarning != null || frame.wasToneMapped) {
                    Surface(
                        color = AmberContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = if (frame.resolutionWarning != null) Icons.Rounded.WarningAmber else Icons.Rounded.Info,
                                contentDescription = null,
                                tint = AmberWarning,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = frame.resolutionWarning
                                    ?: "HDR (${frame.hdrSourceLabel}) source tone-mapped to standard 8-bit sRGB PNG by Android decoder.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary
                            )
                        }
                    }
                }

                // Save / Saved Status Actions
                if (savedRecord != null) {
                    Surface(
                        color = EmeraldContainer,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = EmeraldSuccess,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.preview_saved_to_gallery),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = EmeraldSuccess
                                )
                                Text(
                                    text = savedRecord.fileName,
                                    style = MonoBadgeStyle,
                                    color = TextSecondary
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        mediaStoreSaver.buildShareIntent(
                                            savedRecord.mediaStoreUri,
                                            savedRecord.fileName
                                        )
                                    )
                                }.onFailure {
                                    onShowMessage("No compatible app found to share PNG image.")
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, SurfaceBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("preview_share_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                tint = TextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = stringResource(R.string.gallery_action_share), color = TextPrimary)
                        }

                        OutlinedButton(
                            onClick = {
                                try {
                                    context.startActivity(
                                        mediaStoreSaver.buildOpenInGalleryIntent(savedRecord.mediaStoreUri)
                                    )
                                } catch (_: ActivityNotFoundException) {
                                    onShowMessage("No external image viewer found on this device.")
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, SurfaceBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("preview_open_gallery_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInNew,
                                contentDescription = null,
                                tint = TextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = stringResource(R.string.gallery_action_open_viewer), color = TextPrimary)
                        }
                    }
                } else {
                    Button(
                        onClick = onSaveToGallery,
                        enabled = !captured.isSaving,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VioletPrimary,
                            contentColor = TextPrimary
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("save_to_gallery_button")
                    ) {
                        if (captured.isSaving) {
                            CircularProgressIndicator(
                                color = TextPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(text = "Saving Lossless PNG…", fontWeight = FontWeight.Bold)
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.preview_save_to_gallery),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                // Secondary: Capture Another Frame
                OutlinedButton(
                    onClick = onCaptureAnother,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, SurfaceBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("capture_another_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = null,
                        tint = VioletGlow,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.preview_capture_another),
                        color = TextPrimary,
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    subValue: String,
    highlight: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        color = SurfaceLevel2,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (highlight) VioletPrimary.copy(alpha = 0.5f) else SurfaceBorderSubtle
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = TextMuted
            )
            Text(
                text = value,
                style = MonoTimestampStyle,
                color = if (highlight) VioletGlow else TextPrimary,
                maxLines = 1
            )
            Text(
                text = subValue,
                style = MonoBadgeStyle,
                color = TextSecondary,
                maxLines = 1
            )
        }
    }
}
