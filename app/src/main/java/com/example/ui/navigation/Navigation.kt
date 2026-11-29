package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute

@Serializable
data object GalleryRoute

@Serializable
data object PlayerRoute

@Serializable
data object CapturePreviewRoute

@Serializable
data class SavedImageDetailRoute(val frameId: Long)
