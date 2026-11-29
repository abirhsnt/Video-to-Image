package com.example

import com.example.model.DecoderCapability
import com.example.model.Formatters
import com.example.model.HdrInfo
import com.example.model.VideoMetadata
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `formatTimestamp handles short and multi-hour videos accurately`() {
        assertEquals("00:00.000", Formatters.formatTimestamp(0L, includeMillis = true))
        assertEquals("00:05.250", Formatters.formatTimestamp(5_250L, includeMillis = true))
        assertEquals("02:14.080", Formatters.formatTimestamp(134_080L, includeMillis = true))
        assertEquals("01:05:30.500", Formatters.formatTimestamp(3_930_500L, includeMillis = true))
        assertEquals("01:05:30", Formatters.formatTimestamp(3_930_500L, includeMillis = false))
    }

    @Test
    fun `resolutionTierLabel classifies 720p 1080p 2K 4K 6K and 8K honestly`() {
        assertEquals("720p", Formatters.resolutionTierLabel(1280, 720))
        assertEquals("1080p", Formatters.resolutionTierLabel(1920, 1080))
        assertEquals("2K", Formatters.resolutionTierLabel(2560, 1440))
        assertEquals("4K", Formatters.resolutionTierLabel(3840, 2160))
        assertEquals("6K", Formatters.resolutionTierLabel(6144, 3456))
        assertEquals("8K", Formatters.resolutionTierLabel(7680, 4320))
        // Portrait 4K video (2160x3840) still reports 4K based on long edge
        assertEquals("4K", Formatters.resolutionTierLabel(2160, 3840))
    }

    @Test
    fun `buildOutputFileName creates unique timestamped png names with dimensions`() {
        val name1 = Formatters.buildOutputFileName(3840, 2160, nowMillis = 1_700_000_000_123L)
        val name2 = Formatters.buildOutputFileName(3840, 2160, nowMillis = 1_700_000_000_456L)
        assertTrue(name1.startsWith("V2I_"))
        assertTrue(name1.endsWith("_3840x2160.png"))
        assertTrue(name1 != name2)
    }

    @Test
    fun `video metadata frameStepMs accurately matches 24fps 30fps and 60fps`() {
        val base = VideoMetadata(
            uriString = "content://video/1",
            displayName = "clip.mp4",
            durationMs = 10_000L,
            rawWidth = 3840,
            rawHeight = 2160,
            rotationDegrees = 0,
            displayWidth = 3840,
            displayHeight = 2160,
            fps = 60f,
            bitrateBps = 45_000_000L,
            codecMime = "video/hevc",
            codecDisplayName = "H.265 (HEVC)",
            containerMime = "video/mp4",
            fileSizeBytes = 50_000_000L,
            totalFrameCount = 600,
            hdrInfo = HdrInfo(false, "SDR", "Rec.709", null),
            decoderCapability = DecoderCapability(true, 7680, 4320, null)
        )
        assertEquals(16L, base.frameStepMs)
        assertEquals(33L, base.copy(fps = 30f).frameStepMs)
        assertEquals(41L, base.copy(fps = 24f).frameStepMs)
    }

    @Test
    fun `formatFileSize and friendlyCodecName format common media codecs`() {
        assertEquals("512 B", Formatters.formatFileSize(512L))
        assertEquals("512.0 KB", Formatters.formatFileSize(512L * 1024L))
        assertEquals("8.50 MB", Formatters.formatFileSize((8.5 * 1024 * 1024).toLong()))
        assertEquals("H.264 (AVC)", Formatters.friendlyCodecName("video/avc"))
        assertEquals("H.265 (HEVC)", Formatters.friendlyCodecName("video/hevc"))
        assertEquals("VP9", Formatters.friendlyCodecName("video/x-vnd.on2.vp9"))
        assertEquals("AV1", Formatters.friendlyCodecName("video/av01"))
    }
}
