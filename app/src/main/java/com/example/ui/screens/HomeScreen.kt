package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Hd
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PrecisionManufacturing
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.local.RecentVideoEntity
import com.example.model.Formatters
import com.example.model.SavedFrameRecord
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MonoBadgeStyle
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
import com.example.ui.theme.VioletDeep
import com.example.ui.theme.VioletGlow
import com.example.ui.theme.VioletPrimary
import com.example.ui.theme.VioletVibrant
import java.io.File

@Composable
fun HomeScreen(
    recentVideos: List<RecentVideoEntity>,
    savedFrames: List<SavedFrameRecord>,
    onVideoSelected: (Uri) -> Unit,
    onOpenRecentVideo: (RecentVideoEntity) -> Unit,
    onRemoveRecentVideo: (String) -> Unit,
    onOpenGallery: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    modifier: Modifier = Modifier
) {
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onVideoSelected(uri)
        }
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBackground)
    ) {
        LazyColumn(
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = contentPadding.calculateTopPadding() + 16.dp,
                bottom = contentPadding.calculateBottomPadding() + 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
        ) {
            // 1. Brand Header
            item(key = "brand_header") {
                BrandHeader()
            }

            // 2. Hero Studio Action Card with Prominent ADD VIDEO Button
            item(key = "hero_add_video") {
                HeroAddVideoCard(
                    onAddVideoClick = {
                        videoPickerLauncher.launch(arrayOf("video/*"))
                    }
                )
            }

            // 3. Saved Images Shortcut Card
            item(key = "saved_images_shortcut") {
                SavedImagesShortcutCard(
                    savedFrames = savedFrames,
                    onClick = onOpenGallery
                )
            }

            // 4. Recent Videos Section Header
            item(key = "recent_videos_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.section_recent_videos),
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    if (recentVideos.isNotEmpty()) {
                        Surface(
                            color = SurfaceLevel2,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, SurfaceBorderSubtle)
                        ) {
                            Text(
                                text = "${recentVideos.size}",
                                style = MonoBadgeStyle,
                                color = TextSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // 5. Recent Videos List or Empty State
            if (recentVideos.isEmpty()) {
                item(key = "recent_videos_empty") {
                    RecentVideosEmptyCard()
                }
            } else {
                items(
                    items = recentVideos,
                    key = { it.uriString }
                ) { video ->
                    RecentVideoCard(
                        video = video,
                        onClick = { onOpenRecentVideo(video) },
                        onRemove = { onRemoveRecentVideo(video.uriString) }
                    )
                }
            }
        }
    }
}

@Composable
private fun BrandHeader() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_app_logo_artwork_1795930452806),
            contentDescription = stringResource(R.string.cd_app_logo),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(listOf(VioletGlow.copy(alpha = 0.6f), SurfaceBorder)),
                    shape = RoundedCornerShape(16.dp)
                )
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.app_tagline),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun HeroAddVideoCard(
    onAddVideoClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = SurfaceLevel1,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    VioletVibrant.copy(alpha = 0.45f),
                    SurfaceBorder,
                    VioletDeep.copy(alpha = 0.35f)
                )
            )
        ),
        shadowElevation = 8.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Subtle optical cinema studio artwork background
            Image(
                painter = painterResource(id = R.drawable.img_studio_hero_1795930453198),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.42f,
                modifier = Modifier.matchParentSize()
            )

            // Deep obsidian scrim for crisp legibility
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                ObsidianBackground.copy(alpha = 0.50f),
                                ObsidianBackground.copy(alpha = 0.84f),
                                SurfaceLevel1.copy(alpha = 0.96f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Offline privacy badge
                Surface(
                    color = EmeraldContainer.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.35f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = EmeraldSuccess,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = stringResource(R.string.offline_privacy_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldSuccess
                        )
                    }
                }

                // Spec highlights row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StudioSpecChip(
                        icon = Icons.Rounded.Hd,
                        label = stringResource(R.string.spec_original_res),
                        modifier = Modifier.weight(1f)
                    )
                    StudioSpecChip(
                        icon = Icons.Rounded.HighQuality,
                        label = stringResource(R.string.spec_lossless_png),
                        modifier = Modifier.weight(1f)
                    )
                    StudioSpecChip(
                        icon = Icons.Rounded.Tune,
                        label = stringResource(R.string.spec_frame_accurate),
                        modifier = Modifier.weight(1f)
                    )
                }

                // Prominent Purple ADD VIDEO CTA
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            brush = Brush.linearGradient(
                                colors = listOf(VioletDeep, VioletPrimary, VioletVibrant),
                                start = Offset(0f, 0f),
                                end = Offset(800f, 120f)
                            )
                        )
                        .border(
                            width = 1.dp,
                            color = VioletGlow.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(18.dp)
                        )
                        .testTag("add_video_button")
                        .clickable(onClick = onAddVideoClick)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(TextPrimary.copy(alpha = 0.18f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = TextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.action_add_video),
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.action_add_video_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
        }
    }
}

@Composable
private fun StudioSpecChip(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = SurfaceLevel2.copy(alpha = 0.85f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, SurfaceBorderSubtle),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = VioletGlow,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SavedImagesShortcutCard(
    savedFrames: List<SavedFrameRecord>,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = SurfaceLevel1,
        border = BorderStroke(1.dp, SurfaceBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("saved_images_shortcut")
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(VioletContainer)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = null,
                        tint = VioletGlow,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.section_saved_images),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = if (savedFrames.isEmpty()) {
                            stringResource(R.string.section_saved_images_empty)
                        } else {
                            "${savedFrames.size} lossless PNG ${if (savedFrames.size == 1) "frame" else "frames"} • Pictures/Video to Image"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForwardIos,
                    contentDescription = null,
                    tint = TextMuted,
                    modifier = Modifier.size(16.dp)
                )
            }

            if (savedFrames.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    savedFrames.take(4).forEach { frame ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1.35f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(SurfaceLevel2)
                                .border(1.dp, SurfaceBorderSubtle, RoundedCornerShape(10.dp))
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(Uri.parse(frame.mediaStoreUri))
                                    .size(320, 240)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = frame.fileName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Surface(
                                color = ObsidianBackground.copy(alpha = 0.78f),
                                shape = RoundedCornerShape(5.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(4.dp)
                            ) {
                                Text(
                                    text = Formatters.resolutionTierLabel(frame.width, frame.height),
                                    style = MonoBadgeStyle,
                                    color = VioletGlow,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    // Fill remaining slots cleanly when fewer than 4
                    repeat((4 - savedFrames.size).coerceAtLeast(0)) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentVideoCard(
    video: RecentVideoEntity,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    val context = LocalContext.current
    val thumbFile = video.thumbnailPath?.let { File(it) }?.takeIf { it.exists() }
    val tier = Formatters.resolutionTierLabel(video.displayWidth, video.displayHeight)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfaceLevel1,
        border = BorderStroke(1.dp, SurfaceBorderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("recent_video_card")
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Video thumbnail preview
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .width(96.dp)
                    .height(64.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceLevel2)
                    .border(1.dp, SurfaceBorder, RoundedCornerShape(12.dp))
            ) {
                if (thumbFile != null) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(thumbFile)
                            .crossfade(true)
                            .build(),
                        contentDescription = video.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = VioletGlow.copy(alpha = 0.7f),
                        modifier = Modifier.size(26.dp)
                    )
                }

                // Duration badge overlay
                if (video.durationMs > 0L) {
                    Surface(
                        color = ObsidianBackground.copy(alpha = 0.82f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                    ) {
                        Text(
                            text = Formatters.formatTimestamp(video.durationMs, includeMillis = false),
                            style = MonoBadgeStyle,
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Video metadata info
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = video.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (video.displayWidth > 0 && video.displayHeight > 0) {
                        Surface(
                            color = VioletContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "$tier • ${video.displayWidth}×${video.displayHeight}",
                                style = MonoBadgeStyle,
                                color = OnVioletContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    if (video.isHdr) {
                        Surface(
                            color = AmberContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = video.hdrLabel,
                                style = MonoBadgeStyle,
                                color = AmberWarning,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Text(
                    text = buildString {
                        append(video.codecDisplayName)
                        if (video.fps > 0f) {
                            append(" • ")
                            append(Formatters.formatFps(video.fps))
                        }
                        if (video.fileSizeBytes > 0L) {
                            append(" • ")
                            append(Formatters.formatFileSize(video.fileSizeBytes))
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onRemove,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_remove_recent),
                    tint = TextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun RecentVideosEmptyCard() {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = SurfaceLevel1,
        border = BorderStroke(1.dp, SurfaceBorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(SurfaceLevel2)
                    .border(1.dp, SurfaceBorder, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.VideoLibrary,
                    contentDescription = null,
                    tint = VioletGlow.copy(alpha = 0.8f),
                    modifier = Modifier.size(26.dp)
                )
            }
            Text(
                text = stringResource(R.string.section_recent_videos_empty_title),
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Text(
                text = stringResource(R.string.section_recent_videos_empty_body),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}
