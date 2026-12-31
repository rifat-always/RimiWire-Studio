package com.example

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Podcasts
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.feature.recordings.RecordingsScreen
import com.example.feature.scenes.ScenesScreen
import com.example.feature.settings.SettingsScreen
import com.example.feature.streams.StreamsScreen
import com.example.feature.studio.StudioScreen
import com.example.feature.studio.StudioViewModel
import com.example.ui.components.CueCastBrandMark
import com.example.ui.theme.CueCastTheme

private sealed class StudioDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    data object Studio : StudioDestination("studio", "Studio", Icons.Rounded.Videocam, Icons.Outlined.Videocam)
    data object Scenes : StudioDestination("scenes", "Scenes", Icons.Rounded.Layers, Icons.Outlined.Layers)
    data object Recordings : StudioDestination("recordings", "Clips", Icons.Rounded.VideoLibrary, Icons.Outlined.VideoLibrary)
    data object Streams : StudioDestination("streams", "Streams", Icons.Rounded.Podcasts, Icons.Outlined.Podcasts)
    data object Settings : StudioDestination("settings", "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings)

    companion object {
        val entries = listOf(Studio, Scenes, Recordings, Streams, Settings)
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as CueCastApplication).container
        setContent {
            val viewModel: StudioViewModel = viewModel(factory = StudioViewModel.factory(container))
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
            val session by viewModel.sessionState.collectAsStateWithLifecycle()

            DisposableEffect(prefs.keepScreenAwake, session.isRecording, session.isLive) {
                if (prefs.keepScreenAwake && (session.isRecording || session.isLive)) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                onDispose { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
            }

            CueCastTheme(themeMode = prefs.themeMode) {
                CueCastAppShell(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun CueCastAppShell(viewModel: StudioViewModel) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentDest = backStack?.destination

    val navigateTo: (StudioDestination) -> Unit = { dest ->
        navController.navigate(dest.route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideLayout = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!isWideLayout) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        tonalElevation = 0.dp,
                    ) {
                        StudioDestination.entries.forEach { dest ->
                            val selected = currentDest?.hierarchy?.any { it.route == dest.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label,
                                    )
                                },
                                label = { Text(dest.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                modifier = Modifier.testTag("nav_${dest.route}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (isWideLayout) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        header = {
                            CueCastBrandMark(
                                size = 28.dp,
                                modifier = Modifier.padding(vertical = 12.dp),
                            )
                        },
                        modifier = Modifier.windowInsetsPadding(WindowInsets(0, 0, 0, 0)),
                    ) {
                        StudioDestination.entries.forEach { dest ->
                            val selected = currentDest?.hierarchy?.any { it.route == dest.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label,
                                    )
                                },
                                label = { Text(dest.label, maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                modifier = Modifier.testTag("rail_${dest.route}"),
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = StudioDestination.Studio.route,
                    modifier = Modifier.weight(1f),
                ) {
                    composable(StudioDestination.Studio.route) {
                        StudioScreen(
                            viewModel = viewModel,
                            isWideLayout = isWideLayout,
                            onOpenSettings = { navigateTo(StudioDestination.Settings) },
                        )
                    }
                    composable(StudioDestination.Scenes.route) {
                        ScenesScreen(
                            viewModel = viewModel,
                            isWideLayout = isWideLayout,
                            onJumpToStudio = { navigateTo(StudioDestination.Studio) },
                        )
                    }
                    composable(StudioDestination.Recordings.route) {
                        RecordingsScreen(
                            viewModel = viewModel,
                            onJumpToStudio = { navigateTo(StudioDestination.Studio) },
                        )
                    }
                    composable(StudioDestination.Streams.route) {
                        StreamsScreen(viewModel = viewModel)
                    }
                    composable(StudioDestination.Settings.route) {
                        SettingsScreen(viewModel = viewModel)
                    }
                }
            }
        }
    }
}
