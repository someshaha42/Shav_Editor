package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.model.AspectRatioOption
import com.example.data.model.EditorSettings
import com.example.data.model.PhotoExportFormat
import com.example.data.model.ProjectBackgroundPreset
import com.example.data.model.ResolutionOption
import com.example.data.model.ThemeMode
import com.example.data.model.VideoProject
import com.example.data.timeline.TimelineEngine
import com.example.ui.components.ShavPillToggle
import com.example.ui.theme.LocalShavColors
import com.example.viewmodel.HomeUiState
import com.example.viewmodel.ProjectSortOrder
import java.io.File
import kotlin.random.Random

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    onSearchQueryChange: (String) -> Unit,
    onToggleSearch: () -> Unit,
    onSortOrderChange: (ProjectSortOrder) -> Unit,
    onCreateProject: (
        name: String,
        isPhoto: Boolean,
        photoFormat: PhotoExportFormat,
        aspectRatio: AspectRatioOption,
        resolution: ResolutionOption,
        frameRate: Int,
        background: ProjectBackgroundPreset
    ) -> Unit,
    onOpenProject: (String) -> Unit,
    onRenameProject: (String, String) -> Unit,
    onDuplicateProject: (String) -> Unit,
    onDeleteProject: (String) -> Unit,
    onCameraMediaCaptured: (Uri) -> Unit,
    onUpdateSettings: ((EditorSettings) -> EditorSettings) -> Unit,
    onResetSettings: () -> Unit
) {
    val context = LocalContext.current
    val shavColors = LocalShavColors.current

    var showToolsMenu by remember { mutableStateOf(false) }
    var showCameraMenu by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showNewCanvasSheet by remember { mutableStateOf(false) }
    var newCanvasIsPhoto by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<VideoProject?>(null) }

    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    val takePictureLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) onCameraMediaCaptured(uri)
    }
    val captureVideoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CaptureVideo()) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) onCameraMediaCaptured(uri)
    }

    fun prepareCameraUri(ext: String): Uri {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, "capture_${System.currentTimeMillis()}.$ext")
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file).also {
            pendingCameraUri = it
        }
    }

    val filteredProjects = remember(state.projects, state.searchQuery, state.sortOrder) {
        val q = state.searchQuery.trim().lowercase()
        val matched = if (q.isEmpty()) state.projects else {
            state.projects.filter { it.name.lowercase().contains(q) }
        }
        when (state.sortOrder) {
            ProjectSortOrder.NEWEST -> matched.sortedByDescending { it.updatedAtMs }
            ProjectSortOrder.NAME -> matched.sortedBy { it.name.lowercase() }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .padding(horizontal = 20.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // Top Bar: Tools pill + Camera + Settings
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box {
                    Surface(
                        onClick = { showToolsMenu = true },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.testTag("home_tools_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Build,
                                contentDescription = stringResource(R.string.home_tools),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.home_tools),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showToolsMenu,
                        onDismissRequest = { showToolsMenu = false }
                    ) {
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null) },
                            text = {
                                Column {
                                    Text(
                                        text = stringResource(R.string.home_tools_coming_soon),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    val validCount = state.modelAssets.count { it.isValidBinary }
                                    Text(
                                        text = if (validCount > 0) "$validCount model(s) active" else stringResource(R.string.home_tools_model_status),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            onClick = { showToolsMenu = false }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            IconButton(
                                onClick = { showCameraMenu = true },
                                modifier = Modifier.testTag("home_camera_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CameraAlt,
                                    contentDescription = stringResource(R.string.home_camera_cd)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showCameraMenu,
                            onDismissRequest = { showCameraMenu = false }
                        ) {
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.Image, contentDescription = null) },
                                text = { Text(stringResource(R.string.home_camera_image)) },
                                onClick = {
                                    showCameraMenu = false
                                    takePictureLauncher.launch(prepareCameraUri("jpg"))
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.Videocam, contentDescription = null) },
                                text = { Text(stringResource(R.string.home_camera_video)) },
                                onClick = {
                                    showCameraMenu = false
                                    captureVideoLauncher.launch(prepareCameraUri("mp4"))
                                }
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        IconButton(
                            onClick = { showSettingsSheet = true },
                            modifier = Modifier.testTag("home_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = stringResource(R.string.home_settings_cd)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Headline: Let's create
            Text(
                text = stringResource(R.string.home_lets_prefix),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = stringResource(R.string.home_create_title),
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Dual Hero Action Cards: Empty Canvas & Photo
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HeroCreateCard(
                    title = stringResource(R.string.home_empty_canvas),
                    subtitle = stringResource(R.string.home_all_format_support),
                    icon = Icons.Rounded.Movie,
                    gradient = Brush.linearGradient(listOf(shavColors.heroPurpleStart, shavColors.heroPurpleEnd)),
                    onClick = {
                        newCanvasIsPhoto = false
                        showNewCanvasSheet = true
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("create_empty_canvas_button")
                )
                HeroCreateCard(
                    title = stringResource(R.string.home_photo),
                    subtitle = stringResource(R.string.home_image_only),
                    icon = Icons.Rounded.PhotoLibrary,
                    gradient = Brush.linearGradient(listOf(shavColors.heroCoralStart, shavColors.heroCoralEnd)),
                    onClick = {
                        newCanvasIsPhoto = true
                        showNewCanvasSheet = true
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("create_photo_button")
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Recent Projects Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.home_recent_projects),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        IconButton(
                            onClick = onToggleSearch,
                            modifier = Modifier.testTag("home_search_button")
                        ) {
                            Icon(
                                imageVector = if (state.showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                                contentDescription = stringResource(R.string.home_search_projects_cd)
                            )
                        }
                    }
                    Box {
                        IconButton(onClick = { showSortMenu = true }) {
                            Icon(
                                imageVector = Icons.Rounded.MoreHoriz,
                                contentDescription = stringResource(R.string.home_more_options_cd)
                            )
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.home_sort_newest)) },
                                trailingIcon = {
                                    if (state.sortOrder == ProjectSortOrder.NEWEST) {
                                        Icon(Icons.Rounded.Check, contentDescription = null)
                                    }
                                },
                                onClick = {
                                    onSortOrderChange(ProjectSortOrder.NEWEST)
                                    showSortMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.home_sort_name)) },
                                trailingIcon = {
                                    if (state.sortOrder == ProjectSortOrder.NAME) {
                                        Icon(Icons.Rounded.Check, contentDescription = null)
                                    }
                                },
                                onClick = {
                                    onSortOrderChange(ProjectSortOrder.NAME)
                                    showSortMenu = false
                                }
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = state.showSearch) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text(stringResource(R.string.home_search_placeholder)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (filteredProjects.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Movie,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(52.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.home_empty_projects_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.home_empty_projects_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 156.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(filteredProjects, key = { it.id }) { project ->
                        RecentProjectCard(
                            project = project,
                            onOpen = { onOpenProject(project.id) },
                            onRename = { renameTarget = project },
                            onDuplicate = { onDuplicateProject(project.id) },
                            onDelete = { onDeleteProject(project.id) }
                        )
                    }
                }
            }
        }
    }

    if (showNewCanvasSheet) {
        ModalBottomSheet(
            onDismissRequest = { showNewCanvasSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            ProjectSetupSheetContent(
                isPhotoProject = newCanvasIsPhoto,
                initialNumber = state.projects.size + 1,
                onCreate = { name, photoFmt, ratio, res, fps, bg ->
                    showNewCanvasSheet = false
                    onCreateProject(name, newCanvasIsPhoto, photoFmt, ratio, res, fps, bg)
                }
            )
        }
    }

    if (showSettingsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            SettingsSheetContent(
                settings = state.settings,
                onUpdate = onUpdateSettings,
                onReset = onResetSettings
            )
        }
    }

    renameTarget?.let { target ->
        var text by remember(target.id) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(stringResource(R.string.home_project_rename)) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onRenameProject(target.id, text)
                    renameTarget = null
                }) {
                    Text(stringResource(R.string.common_done))
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text(stringResource(R.string.export_cancel))
                }
            }
        )
    }
}

@Composable
private fun HeroCreateCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    gradient: Brush,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(108.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(gradient)
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.85f),
            modifier = Modifier
                .align(Alignment.TopStart)
                .size(20.dp)
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.align(Alignment.Center)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = Color.White,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.82f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun RecentProjectCard(
    project: VideoProject,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val hasMissing = project.clips.any { it.sourceMissing }

    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("project_card_${project.id}")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.15f)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                Icon(
                    imageVector = if (project.isPhotoProject) Icons.Rounded.Image else Icons.Rounded.Movie,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(40.dp)
                )

                if (hasMissing) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = stringResource(R.string.timeline_missing_media),
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .size(20.dp)
                    )
                }

                Box(modifier = Modifier.align(Alignment.TopEnd)) {
                    IconButton(onClick = { menuExpanded = true }) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreHoriz,
                                contentDescription = stringResource(R.string.home_project_menu_cd),
                                modifier = Modifier.padding(4.dp).size(18.dp)
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null) },
                            text = { Text(stringResource(R.string.home_project_open)) },
                            onClick = {
                                menuExpanded = false
                                onOpen()
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null) },
                            text = { Text(stringResource(R.string.home_project_rename)) },
                            onClick = {
                                menuExpanded = false
                                onRename()
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                            text = { Text(stringResource(R.string.home_project_duplicate)) },
                            onClick = {
                                menuExpanded = false
                                onDuplicate()
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null) },
                            text = { Text(stringResource(R.string.home_project_delete)) },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = "${TimelineEngine.formatTimecode(project.totalDurationUs)} • ${project.estimatedSizeMb} MB",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }
            Text(
                text = project.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
private fun ProjectSetupSheetContent(
    isPhotoProject: Boolean,
    initialNumber: Int,
    onCreate: (
        name: String,
        photoFormat: PhotoExportFormat,
        aspectRatio: AspectRatioOption,
        resolution: ResolutionOption,
        frameRate: Int,
        background: ProjectBackgroundPreset
    ) -> Unit
) {
    var randomNumeric by remember { mutableStateOf(false) }
    var projectName by remember { mutableStateOf("New project $initialNumber") }
    var selectedRatio by remember { mutableStateOf(AspectRatioOption.RATIO_9_16) }
    var selectedRes by remember { mutableStateOf(ResolutionOption.FHD_1080P) }
    var selectedFps by remember { mutableStateOf(60) }
    var selectedPhotoFormat by remember { mutableStateOf(PhotoExportFormat.AUTO) }
    var selectedBg by remember { mutableStateOf(ProjectBackgroundPreset.TRANSPARENT) }

    var showResMenu by remember { mutableStateOf(false) }
    var showFpsMenu by remember { mutableStateOf(false) }
    var showFormatMenu by remember { mutableStateOf(false) }
    var showBgMenu by remember { mutableStateOf(false) }

    val ratios = listOf(
        AspectRatioOption.RATIO_16_9,
        AspectRatioOption.RATIO_9_16,
        AspectRatioOption.RATIO_4_5,
        AspectRatioOption.RATIO_1_1,
        AspectRatioOption.RATIO_4_3
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 560.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        OutlinedTextField(
            value = projectName,
            onValueChange = { projectName = it },
            placeholder = { Text(stringResource(R.string.project_name_hint)) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("project_name_input")
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.project_random_filename),
                style = MaterialTheme.typography.bodyLarge
            )
            ShavPillToggle(
                checked = randomNumeric,
                onCheckedChange = { enabled ->
                    randomNumeric = enabled
                    if (enabled) {
                        projectName = Random.nextInt(100000, 999999).toString()
                    } else {
                        projectName = "New project $initialNumber"
                    }
                }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ratios.forEach { ratio ->
                val isSelected = selectedRatio == ratio
                Surface(
                    onClick = { selectedRatio = ratio },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = if (isSelected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = ratio.label,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (isPhotoProject) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.project_format),
                    style = MaterialTheme.typography.titleMedium
                )
                Box {
                    Surface(
                        onClick = { showFormatMenu = true },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Text(selectedPhotoFormat.label)
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(Icons.Rounded.ExpandMore, contentDescription = null)
                        }
                    }
                    DropdownMenu(
                        expanded = showFormatMenu,
                        onDismissRequest = { showFormatMenu = false }
                    ) {
                        PhotoExportFormat.entries.forEach { fmt ->
                            DropdownMenuItem(
                                text = { Text(fmt.label) },
                                onClick = {
                                    selectedPhotoFormat = fmt
                                    showFormatMenu = false
                                }
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = stringResource(R.string.project_format_jpg_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = stringResource(R.string.project_format_png_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        } else {
            val (w, h) = selectedRes.dimensionsFor(selectedRatio)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.project_resolution),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = stringResource(R.string.project_canvas_size_format, w, h),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box {
                    Surface(
                        onClick = { showResMenu = true },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Text(selectedRes.label)
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(Icons.Rounded.ExpandMore, contentDescription = null)
                        }
                    }
                    DropdownMenu(
                        expanded = showResMenu,
                        onDismissRequest = { showResMenu = false }
                    ) {
                        ResolutionOption.entries.forEach { res ->
                            DropdownMenuItem(
                                text = { Text(res.label) },
                                onClick = {
                                    selectedRes = res
                                    showResMenu = false
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.project_frame_rate),
                    style = MaterialTheme.typography.titleMedium
                )
                Box {
                    Surface(
                        onClick = { showFpsMenu = true },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Text("$selectedFps fps")
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(Icons.Rounded.ExpandMore, contentDescription = null)
                        }
                    }
                    DropdownMenu(
                        expanded = showFpsMenu,
                        onDismissRequest = { showFpsMenu = false }
                    ) {
                        listOf(60, 50, 30, 24).forEach { fps ->
                            DropdownMenuItem(
                                text = { Text("$fps fps") },
                                onClick = {
                                    selectedFps = fps
                                    showFpsMenu = false
                                }
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.project_background),
                style = MaterialTheme.typography.titleMedium
            )
            Box {
                Surface(
                    onClick = { showBgMenu = true },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    when (selectedBg) {
                                        ProjectBackgroundPreset.WHITE -> Color.White
                                        ProjectBackgroundPreset.BLACK -> Color.Black
                                        else -> MaterialTheme.colorScheme.surfaceContainerHighest
                                    }
                                )
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(4.dp))
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(selectedBg.label)
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(Icons.Rounded.ExpandMore, contentDescription = null)
                    }
                }
                DropdownMenu(
                    expanded = showBgMenu,
                    onDismissRequest = { showBgMenu = false }
                ) {
                    ProjectBackgroundPreset.entries.forEach { bg ->
                        DropdownMenuItem(
                            text = { Text(bg.label) },
                            onClick = {
                                selectedBg = bg
                                showBgMenu = false
                            }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = {
                onCreate(
                    projectName,
                    selectedPhotoFormat,
                    selectedRatio,
                    selectedRes,
                    selectedFps,
                    selectedBg
                )
            },
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("confirm_create_project_button")
        ) {
            Text(
                text = stringResource(R.string.project_create_button),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun SettingsSheetContent(
    settings: EditorSettings,
    onUpdate: ((EditorSettings) -> EditorSettings) -> Unit,
    onReset: () -> Unit
) {
    var showThemeMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 560.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.settings_reset),
                style = MaterialTheme.typography.titleLarge
            )
            IconButton(onClick = onReset) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.settings_reset)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        SettingToggleRow(
            title = stringResource(R.string.settings_unlimited_layers),
            subtitle = null,
            checked = settings.allowUnlimitedVideoLayers,
            onCheckedChange = { v -> onUpdate { it.copy(allowUnlimitedVideoLayers = v) } }
        )

        SettingToggleRow(
            title = stringResource(R.string.settings_use_source_media),
            subtitle = stringResource(R.string.settings_use_source_media_desc),
            checked = settings.useSourceMediaFiles,
            onCheckedChange = { v -> onUpdate { it.copy(useSourceMediaFiles = v) } }
        )

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(stringResource(R.string.settings_default_photo_duration))
            Text(
                text = stringResource(R.string.settings_seconds_format, settings.defaultPhotoDurationSec),
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = settings.defaultPhotoDurationSec,
            onValueChange = { v -> onUpdate { it.copy(defaultPhotoDurationSec = v) } },
            valueRange = 0.5f..15f
        )

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(stringResource(R.string.settings_default_transition_duration))
            Text(
                text = stringResource(R.string.settings_seconds_format, settings.defaultTransitionDurationSec),
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = settings.defaultTransitionDurationSec,
            onValueChange = { v -> onUpdate { it.copy(defaultTransitionDurationSec = v) } },
            valueRange = 0.2f..5f
        )

        SettingToggleRow(
            title = stringResource(R.string.settings_link_elements),
            subtitle = stringResource(R.string.settings_link_elements_desc),
            checked = settings.linkElementsToFrame,
            onCheckedChange = { v -> onUpdate { it.copy(linkElementsToFrame = v) } }
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.settings_theme),
                style = MaterialTheme.typography.titleMedium
            )
            Box {
                Surface(
                    onClick = { showThemeMenu = true },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(settings.themeMode.label)
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(Icons.Rounded.ExpandMore, contentDescription = null)
                    }
                }
                DropdownMenu(
                    expanded = showThemeMenu,
                    onDismissRequest = { showThemeMenu = false }
                ) {
                    ThemeMode.entries.forEach { mode ->
                        DropdownMenuItem(
                            text = { Text(mode.label) },
                            trailingIcon = {
                                if (settings.themeMode == mode) {
                                    Icon(Icons.Rounded.Check, contentDescription = null)
                                }
                            },
                            onClick = {
                                onUpdate { it.copy(themeMode = mode) }
                                showThemeMenu = false
                            }
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        ShavPillToggle(checked = checked, onCheckedChange = onCheckedChange)
    }
}
