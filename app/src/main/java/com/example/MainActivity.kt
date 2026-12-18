package com.example

import android.app.PictureInPictureParams
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.editor.EditorScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.ShavEditorTheme
import com.example.viewmodel.EditorViewModel
import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute

@Serializable
data object EditorRoute

class MainActivity : ComponentActivity() {

    private val viewModel: EditorViewModel by viewModels()

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        volumeControlStream = AudioManager.STREAM_MUSIC

        handleIncomingMediaIntent(intent)

        setContent {
            val homeState by viewModel.homeState.collectAsStateWithLifecycle()
            val editorState by viewModel.editorState.collectAsStateWithLifecycle()
            val exportState by viewModel.exportState.collectAsStateWithLifecycle()
            val windowSizeClass = calculateWindowSizeClass(this)

            ShavEditorTheme(themeMode = homeState.settings.themeMode) {
                val navController = rememberNavController()

                LaunchedEffect(editorState.project?.id) {
                    val activeId = editorState.project?.id
                    val currentRoute = navController.currentDestination?.route
                    if (activeId != null && currentRoute != EditorRoute::class.qualifiedName) {
                        navController.navigate(EditorRoute) {
                            launchSingleTop = true
                        }
                    } else if (activeId == null && currentRoute == EditorRoute::class.qualifiedName) {
                        navController.popBackStack(HomeRoute, inclusive = false)
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = HomeRoute
                ) {
                    composable<HomeRoute> {
                        HomeScreen(
                            state = homeState,
                            onSearchQueryChange = { viewModel.updateSearchQuery(it) },
                            onToggleSearch = { viewModel.toggleSearchBar() },
                            onSortOrderChange = { viewModel.setSortOrder(it) },
                            onCreateProject = { name, isPhoto, photoFmt, ratio, res, fps, bg ->
                                viewModel.createProject(name, isPhoto, photoFmt, ratio, res, fps, bg)
                            },
                            onOpenProject = { id -> viewModel.openProject(id) },
                            onRenameProject = { id, newName -> viewModel.renameProject(id, newName) },
                            onDuplicateProject = { id -> viewModel.duplicateProject(id) },
                            onDeleteProject = { id -> viewModel.deleteProject(id) },
                            onCameraMediaCaptured = { uri -> viewModel.importMediaUris(listOf(uri)) },
                            onUpdateSettings = { transform -> viewModel.updateSettings(transform) },
                            onResetSettings = { viewModel.resetSettings() }
                        )
                    }

                    composable<EditorRoute> {
                        EditorScreen(
                            state = editorState,
                            exportState = exportState,
                            widthSizeClass = windowSizeClass.widthSizeClass,
                            viewModel = viewModel,
                            onNavigateBack = { viewModel.closeEditor() }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingMediaIntent(intent)
    }

    override fun onPause() {
        super.onPause()
        viewModel.persistActiveProject()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val editor = viewModel.editorState.value
        val project = editor.project
        if (project != null && editor.isPlaying) {
            val ratio = project.aspectRatio
            val rational = Rational(
                ratio.ratioWidth.toInt().coerceAtLeast(1),
                ratio.ratioHeight.toInt().coerceAtLeast(1)
            )
            val paramsBuilder = PictureInPictureParams.Builder().setAspectRatio(rational)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                paramsBuilder.setAutoEnterEnabled(true)
            }
            runCatching { enterPictureInPictureMode(paramsBuilder.build()) }
        }
    }

    private fun handleIncomingMediaIntent(intent: Intent?) {
        if (intent == null) return
        val uris = mutableListOf<Uri>()
        when (intent.action) {
            Intent.ACTION_SEND -> {
                @Suppress("DEPRECATION")
                val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                if (uri != null) uris.add(uri)
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                @Suppress("DEPRECATION")
                val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                if (!list.isNullOrEmpty()) uris.addAll(list)
            }
            Intent.ACTION_VIEW -> {
                intent.data?.let { uris.add(it) }
            }
        }
        if (uris.isEmpty() && intent.clipData != null) {
            val clipData = intent.clipData!!
            for (i in 0 until clipData.itemCount) {
                clipData.getItemAt(i).uri?.let { uris.add(it) }
            }
        }
        if (uris.isNotEmpty()) {
            viewModel.importMediaUris(uris.distinct())
        }
    }
}
