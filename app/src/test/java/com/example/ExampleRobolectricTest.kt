package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.media.VideoMetadataInspector
import com.example.model.ExtractedFrame
import com.example.model.VideoInspectionResult
import com.example.ui.screens.CapturePreviewScreen
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.VideoToImageTheme
import com.example.ui.viewmodel.ExtractionUiState
import com.example.media.MediaStoreImageSaver
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `app name matches Video to Image`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Video to Image", appName)
    }

    @Test
    fun `corrupted or unreadable uri returns graceful inspection error`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bogusFile = File(context.cacheDir, "corrupted_test.mp4").apply {
            writeBytes(byteArrayOf(0x00, 0x11, 0x22, 0x33, 0x44))
        }
        val inspector = VideoMetadataInspector(context)
        val result = inspector.inspect(Uri.fromFile(bogusFile))
        assertTrue(
            "Expected VideoInspectionResult.Error for corrupted video bytes",
            result is VideoInspectionResult.Error
        )
        bogusFile.delete()
    }

    @Test
    fun `lossless PNG encoding preserves exact decoded pixel dimensions`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val testResolutions = listOf(
            1280 to 720,   // 720p
            1920 to 1080,  // 1080p
            2560 to 1440,  // 2K
            3840 to 2160   // 4K
        )

        for ((expectedW, expectedH) in testResolutions) {
            val bitmap = Bitmap.createBitmap(expectedW, expectedH, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(Color.rgb(124, 58, 237))
            val outFile = File(context.cacheDir, "verify_${expectedW}x${expectedH}.png")
            FileOutputStream(outFile).use { fos ->
                assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos))
            }
            bitmap.recycle()

            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(outFile.absolutePath, opts)

            assertEquals("PNG width mismatch", expectedW, opts.outWidth)
            assertEquals("PNG height mismatch", expectedH, opts.outHeight)
            assertEquals("image/png", opts.outMimeType)
            outFile.delete()
        }
    }

    @Test
    fun `home screen renders brand header add video button and saved images shortcut`() {
        var galleryOpened = false
        composeTestRule.setContent {
            VideoToImageTheme {
                HomeScreen(
                    recentVideos = emptyList(),
                    savedFrames = emptyList(),
                    onVideoSelected = {},
                    onOpenRecentVideo = {},
                    onRemoveRecentVideo = {},
                    onOpenGallery = { galleryOpened = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Video to Image").assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_video_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("saved_images_shortcut").assertIsDisplayed().performClick()
        assertTrue(galleryOpened)
    }

    @Test
    fun `capture preview screen displays verified resolution png format and save actions`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempPng = File(context.cacheDir, "ui_preview_test.png")
        val bmp = Bitmap.createBitmap(320, 180, Bitmap.Config.ARGB_8888)
        FileOutputStream(tempPng).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()

        var saveClicked = false
        var captureAnotherClicked = false

        val fakeFrame = ExtractedFrame(
            tempPngFilePath = tempPng.absolutePath,
            width = 3840,
            height = 2160,
            fileSizeBytes = 6_450_000L,
            timestampMs = 14_320L,
            sourceVideoUri = "content://test/video.mp4",
            sourceVideoName = "sunset_4k.mp4",
            sourceWidth = 3840,
            sourceHeight = 2160,
            wasToneMapped = false,
            hdrSourceLabel = null,
            resolutionWarning = null,
            extractionDurationMs = 120L
        )

        composeTestRule.setContent {
            VideoToImageTheme {
                CapturePreviewScreen(
                    extractionState = ExtractionUiState.Captured(frame = fakeFrame),
                    mediaStoreSaver = MediaStoreImageSaver(context),
                    onSaveToGallery = { saveClicked = true },
                    onCaptureAnother = { captureAnotherClicked = true },
                    onShowMessage = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("3840 × 2160").assertIsDisplayed()
        composeTestRule.onNodeWithText("LOSSLESS PNG").assertIsDisplayed()
        composeTestRule.onNodeWithTag("save_to_gallery_button").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("capture_another_button").assertIsDisplayed().performClick()

        assertTrue(saveClicked)
        assertTrue(captureAnotherClicked)
        tempPng.delete()
    }

    @Test
    fun `gallery screen empty state navigates back to studio`() {
        var studioClicked = false
        composeTestRule.setContent {
            VideoToImageTheme {
                GalleryScreen(
                    savedFrames = emptyList(),
                    onRefresh = {},
                    onOpenFrame = {},
                    onGoToStudio = { studioClicked = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Saved Images").assertIsDisplayed()
        composeTestRule.onNodeWithTag("gallery_empty_add_video_button").assertIsDisplayed().performClick()
        assertTrue(studioClicked)
    }
}
