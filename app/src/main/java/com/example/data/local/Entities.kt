package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recent_videos")
data class RecentVideoEntity(
    @PrimaryKey val uriString: String,
    val displayName: String,
    val durationMs: Long,
    val displayWidth: Int,
    val displayHeight: Int,
    val rotationDegrees: Int,
    val fps: Float,
    val codecDisplayName: String,
    val containerMime: String,
    val fileSizeBytes: Long,
    val hdrLabel: String,
    val isHdr: Boolean,
    val thumbnailPath: String?,
    val lastOpenedAt: Long
)

@Entity(tableName = "saved_frames")
data class SavedFrameEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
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
