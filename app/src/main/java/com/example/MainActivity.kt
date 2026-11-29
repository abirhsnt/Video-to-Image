package com.example

import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.VideoSettings
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.VideoSettings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.ui.navigation.CapturePreviewRoute
import com.example.ui.navigation.GalleryRoute
import com.example.ui.navigation.HomeRoute
import com.example.ui.navigation.PlayerRoute
import com.example.ui.navigation.SavedImageDetailRoute
import com.example.ui.screens.CapturePreviewScreen
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.SavedImageDetailScreen
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.OnVioletContainer
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceLevel1
import com.example.ui.theme.SurfaceLevel2
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VideoToImageTheme
import com.example.ui.theme.VioletContainer
import com.example.ui.theme.VioletGlow
import com.example.ui.viewmodel.StudioViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            VideoToImageTheme {
                VideoToImageApp()
            }
        }
    }
}

@Composable
fun VideoToImageApp(
    viewModel: StudioViewModel = viewModel()
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val recentVideos by viewModel.recentVideos.collectAsStateWithLifecycle()
    val savedFrames by viewModel.savedFrames.collectAsStateWithLifecycle()
    val activeVideoState by viewModel.activeVideoState.collectAsStateWithLifecycle()
    val extractionState by viewModel.extractionState.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMessage) {
        val message = snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(
            message = message,
            duration = SnackbarDuration.Short
        )
        viewModel.consumeSnackbar()
    }

    val isHomeSelected = currentDestination?.hasRoute<HomeRoute>() == true
    val isGallerySelected = currentDestination?.hasRoute<GalleryRoute>() == true
    val showTopLevelNav = isHomeSelected || isGallerySelected

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBackground)
    ) {
        val useNavigationRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (showTopLevelNav && useNavigationRail) {
                NavigationRail(
                    containerColor = SurfaceLevel1,
                    contentColor = TextPrimary,
                    modifier = Modifier
                        .fillMaxHeight()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                ) {
                    NavigationRailItem(
                        selected = isHomeSelected,
                        onClick = {
                            if (!isHomeSelected) {
                                navController.navigate(HomeRoute) {
                                    popUpTo(HomeRoute) { inclusive = false }
                                    launchSingleTop = true
                                }
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = if (isHomeSelected) Icons.Rounded.VideoSettings else Icons.Outlined.VideoSettings,
                                contentDescription = stringResource(R.string.nav_studio)
                            )
                        },
                        label = { Text(stringResource(R.string.nav_studio)) },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = OnVioletContainer,
                            selectedTextColor = VioletGlow,
                            indicatorColor = VioletContainer,
                            unselectedIconColor = TextMuted,
                            unselectedTextColor = TextMuted
                        ),
                        modifier = Modifier.testTag("nav_studio_tab")
                    )

                    NavigationRailItem(
                        selected = isGallerySelected,
                        onClick = {
                            if (!isGallerySelected) {
                                navController.navigate(GalleryRoute) {
                                    popUpTo(HomeRoute) { inclusive = false }
                                    launchSingleTop = true
                                }
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = if (isGallerySelected) Icons.Rounded.PhotoLibrary else Icons.Outlined.PhotoLibrary,
                                contentDescription = stringResource(R.string.nav_gallery)
                            )
                        },
                        label = { Text(stringResource(R.string.nav_gallery)) },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = OnVioletContainer,
                            selectedTextColor = VioletGlow,
                            indicatorColor = VioletContainer,
                            unselectedIconColor = TextMuted,
                            unselectedTextColor = TextMuted
                        ),
                        modifier = Modifier.testTag("nav_gallery_tab")
                    )
                }
            }

            Scaffold(
                containerColor = ObsidianBackground,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    ) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = SurfaceLevel2,
                            contentColor = TextPrimary,
                            actionColor = VioletGlow,
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                },
                bottomBar = {
                    if (showTopLevelNav && !useNavigationRail) {
                        NavigationBar(
                            containerColor = SurfaceLevel1,
                            contentColor = TextPrimary,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            NavigationBarItem(
                                selected = isHomeSelected,
                                onClick = {
                                    if (!isHomeSelected) {
                                        navController.navigate(HomeRoute) {
                                            popUpTo(HomeRoute) { inclusive = false }
                                            launchSingleTop = true
                                        }
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (isHomeSelected) Icons.Rounded.VideoSettings else Icons.Outlined.VideoSettings,
                                        contentDescription = stringResource(R.string.nav_studio)
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_studio)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = OnVioletContainer,
                                    selectedTextColor = VioletGlow,
                                    indicatorColor = VioletContainer,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                ),
                                modifier = Modifier.testTag("nav_studio_tab")
                            )

                            NavigationBarItem(
                                selected = isGallerySelected,
                                onClick = {
                                    if (!isGallerySelected) {
                                        navController.navigate(GalleryRoute) {
                                            popUpTo(HomeRoute) { inclusive = false }
                                            launchSingleTop = true
                                        }
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (isGallerySelected) Icons.Rounded.PhotoLibrary else Icons.Outlined.PhotoLibrary,
                                        contentDescription = stringResource(R.string.nav_gallery)
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_gallery)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = OnVioletContainer,
                                    selectedTextColor = VioletGlow,
                                    indicatorColor = VioletContainer,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                ),
                                modifier = Modifier.testTag("nav_gallery_tab")
                            )
                        }
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = HomeRoute,
                    modifier = Modifier.fillMaxSize()
                ) {
                    composable<HomeRoute> {
                        HomeScreen(
                            recentVideos = recentVideos,
                            savedFrames = savedFrames,
                            onVideoSelected = { uri ->
                                viewModel.openVideoUri(uri) {
                                    navController.navigate(PlayerRoute)
                                }
                            },
                            onOpenRecentVideo = { recent ->
                                viewModel.openVideoUri(Uri.parse(recent.uriString)) {
                                    navController.navigate(PlayerRoute)
                                }
                            },
                            onRemoveRecentVideo = { uriStr ->
                                viewModel.removeRecentVideo(uriStr)
                            },
                            onOpenGallery = {
                                navController.navigate(GalleryRoute) {
                                    popUpTo(HomeRoute) { inclusive = false }
                                    launchSingleTop = true
                                }
                            },
                            contentPadding = PaddingValues(
                                top = innerPadding.calculateTopPadding(),
                                bottom = innerPadding.calculateBottomPadding()
                            ),
                            modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)
                        )
                    }

                    composable<GalleryRoute> {
                        GalleryScreen(
                            savedFrames = savedFrames,
                            onRefresh = { viewModel.refreshSavedFrames() },
                            onOpenFrame = { frame ->
                                navController.navigate(SavedImageDetailRoute(frame.id))
                            },
                            onGoToStudio = {
                                navController.navigate(HomeRoute) {
                                    popUpTo(HomeRoute) { inclusive = false }
                                    launchSingleTop = true
                                }
                            },
                            contentPadding = PaddingValues(
                                top = innerPadding.calculateTopPadding(),
                                bottom = innerPadding.calculateBottomPadding()
                            ),
                            modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)
                        )
                    }

                    composable<PlayerRoute> {
                        PlayerScreen(
                            videoState = activeVideoState,
                            extractionState = extractionState,
                            onBack = { navController.popBackStack() },
                            onChooseAnotherVideo = { uri ->
                                viewModel.openVideoUri(uri)
                            },
                            onCaptureFrame = { timestampMs ->
                                viewModel.captureFrameAt(timestampMs) {
                                    navController.navigate(CapturePreviewRoute)
                                }
                            }
                        )
                    }

                    composable<CapturePreviewRoute> {
                        CapturePreviewScreen(
                            extractionState = extractionState,
                            mediaStoreSaver = viewModel.repository.mediaStoreSaver,
                            onSaveToGallery = { viewModel.saveCurrentCaptureToGallery() },
                            onCaptureAnother = {
                                viewModel.clearCurrentCapture()
                                navController.popBackStack()
                            },
                            onShowMessage = { msg -> viewModel.showMessage(msg) }
                        )
                    }

                    composable<SavedImageDetailRoute> { entry ->
                        val route = entry.toRoute<SavedImageDetailRoute>()
                        val frame by remember(route.frameId) {
                            viewModel.observeSavedFrame(route.frameId)
                        }.collectAsStateWithLifecycle(initialValue = null)

                        SavedImageDetailScreen(
                            frame = frame,
                            mediaStoreSaver = viewModel.repository.mediaStoreSaver,
                            onBack = { navController.popBackStack() },
                            onDelete = { record ->
                                viewModel.deleteSavedFrame(record) {
                                    navController.popBackStack()
                                }
                            },
                            onShowMessage = { msg -> viewModel.showMessage(msg) }
                        )
                    }
                }
            }
        }
    }
}
