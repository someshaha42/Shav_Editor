package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.example.data.history.UndoRedoManager
import com.example.data.model.AspectRatioOption
import com.example.data.model.AudioFxSettings
import com.example.data.model.BlendModeOption
import com.example.data.model.CanvasBackgroundSpec
import com.example.data.model.ClipType
import com.example.data.model.ColorClipSpec
import com.example.data.model.CropTransform
import com.example.data.model.CubicBezierCurve
import com.example.data.model.DiscoveredAsset
import com.example.data.model.EditorSettings
import com.example.data.model.EqualizerSettings
import com.example.data.model.EraserMaskData
import com.example.data.model.ExportConfig
import com.example.data.model.ExportProgressState
import com.example.data.model.LocalAudioTrack
import com.example.data.model.PerspectiveTransform
import com.example.data.model.PhotoExportFormat
import com.example.data.model.ProjectBackgroundPreset
import com.example.data.model.ResolutionOption
import com.example.data.model.TextOverlaySpec
import com.example.data.model.TimelineClip
import com.example.data.model.TrackType
import com.example.data.model.VideoProject
import com.example.data.timeline.TimelineEngine
import com.example.service.AssetDiscoveryService
import com.example.service.AudioExtractorService
import com.example.service.AudioRecorderService
import com.example.service.ExportCoordinator
import com.example.service.MediaValidationService
import com.example.service.ProjectStorageService
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

enum class EditorToolPanel {
    NONE,
    CANVAS_ZOOM,
    VOLUME,
    ASPECT_RATIO,
    GROUP_MASKING,
    ADD_MENU,
    CURVE,
    OPACITY,
    SPEED,
    CROP,
    ERASER,
    BACKGROUND,
    BLEND,
    PERSPECTIVE,
    TEXT_EDIT,
    COLOR_PICKER,
    MUSIC_IMPORT,
    RECORD_VOICE,
    EQUALIZER,
    AUDIO_FX,
    EXPORT
}

enum class ProjectSortOrder { NEWEST, NAME }
enum class AudioSortOrder { NEWEST, OLDEST, NAME, DURATION }

data class HomeUiState(
    val projects: List<VideoProject> = emptyList(),
    val searchQuery: String = "",
    val sortOrder: ProjectSortOrder = ProjectSortOrder.NEWEST,
    val showSearch: Boolean = false,
    val settings: EditorSettings = EditorSettings(),
    val modelAssets: List<DiscoveredAsset> = emptyList()
)

data class EditorUiState(
    val project: VideoProject? = null,
    val selectedClipId: String? = null,
    val multiSelectedClipIds: Set<String> = emptySet(),
    val isPlaying: Boolean = false,
    val isFullscreenPreview: Boolean = false,
    val activeToolPanel: EditorToolPanel = EditorToolPanel.NONE,
    val timelineZoomPxPerSec: Float = 84f,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val localAudioTracks: List<LocalAudioTrack> = emptyList(),
    val favoriteAudioIds: Set<String> = emptySet(),
    val discoveredFonts: List<DiscoveredAsset> = emptyList(),
    val discoveredBackgrounds: List<DiscoveredAsset> = emptyList(),
    val importedFontPaths: List<String> = emptyList(),
    val recentFonts: List<String> = emptyList(),
    val pendingAddTargetTrack: TrackType = TrackType.VIDEO_MAIN
) {
    val selectedClip: TimelineClip?
        get() = project?.clips?.firstOrNull { it.id == selectedClipId }
}

class EditorViewModel(
    application: Application,
    private val savedStateHandle: SavedStateHandle
) : AndroidViewModel(application) {

    private val storage = ProjectStorageService(application)
    private val mediaValidator = MediaValidationService(application)
    private val audioExtractor = AudioExtractorService(application)
    private val assetDiscovery = AssetDiscoveryService(application)
    val audioRecorder = AudioRecorderService(application)
    private val undoRedo = UndoRedoManager()

    private val _homeState = MutableStateFlow(HomeUiState())
    val homeState: StateFlow<HomeUiState> = _homeState.asStateFlow()

    private val _editorState = MutableStateFlow(EditorUiState())
    val editorState: StateFlow<EditorUiState> = _editorState.asStateFlow()

    val exportState: StateFlow<ExportProgressState> = ExportCoordinator.state

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        loadInitialData()
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            val projects = storage.loadProjects()
            val settings = storage.loadSettings()
            val favAudio = storage.loadFavoriteAudioIds()
            val recentFonts = storage.loadRecentFonts()
            val fonts = assetDiscovery.discoverAssets("fonts")
            val backgrounds = assetDiscovery.discoverAssets("backgrounds")
            val models = assetDiscovery.discoverAssets("models")
            val localAudio = audioExtractor.loadSavedLocalAudio(favAudio)

            _homeState.update {
                it.copy(
                    projects = projects,
                    settings = settings,
                    modelAssets = models
                )
            }
            _editorState.update {
                it.copy(
                    favoriteAudioIds = favAudio,
                    recentFonts = recentFonts,
                    discoveredFonts = fonts,
                    discoveredBackgrounds = backgrounds,
                    localAudioTracks = localAudio
                )
            }

            // Process-death draft restoration if a project was active
            val activeId = savedStateHandle.get<String>(KEY_ACTIVE_PROJECT_ID) ?: storage.getActiveDraftId()
            if (activeId != null && _editorState.value.project == null) {
                projects.firstOrNull { it.id == activeId }?.let { openProject(it.id) }
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _homeState.update { it.copy(searchQuery = query) }
    }

    fun toggleSearchBar() {
        _homeState.update {
            val next = !it.showSearch
            it.copy(showSearch = next, searchQuery = if (!next) "" else it.searchQuery)
        }
    }

    fun setSortOrder(order: ProjectSortOrder) {
        _homeState.update { it.copy(sortOrder = order) }
    }

    fun updateSettings(transform: (EditorSettings) -> EditorSettings) {
        val updated = transform(_homeState.value.settings)
        _homeState.update { it.copy(settings = updated) }
        viewModelScope.launch { storage.saveSettings(updated) }
    }

    fun resetSettings() {
        val defaults = EditorSettings()
        _homeState.update { it.copy(settings = defaults) }
        viewModelScope.launch { storage.saveSettings(defaults) }
    }

    fun createProject(
        name: String,
        isPhotoProject: Boolean,
        photoFormat: PhotoExportFormat,
        aspectRatio: AspectRatioOption,
        resolution: ResolutionOption,
        frameRate: Int,
        backgroundPreset: ProjectBackgroundPreset
    ): String {
        val bgSpec = when (backgroundPreset) {
            ProjectBackgroundPreset.TRANSPARENT -> CanvasBackgroundSpec(
                type = com.example.data.model.CanvasBackgroundType.NONE
            )
            ProjectBackgroundPreset.BLACK -> CanvasBackgroundSpec(
                type = com.example.data.model.CanvasBackgroundType.COLOR,
                primaryColorArgb = 0xFF000000L
            )
            ProjectBackgroundPreset.WHITE -> CanvasBackgroundSpec(
                type = com.example.data.model.CanvasBackgroundType.COLOR,
                primaryColorArgb = 0xFFFFFFFFL
            )
            ProjectBackgroundPreset.BLUR -> CanvasBackgroundSpec(
                type = com.example.data.model.CanvasBackgroundType.BLUR,
                blurLevel = 3
            )
        }
        val project = VideoProject(
            id = "proj_${UUID.randomUUID().toString().take(8)}",
            name = name.trim().ifBlank { "New project" },
            isPhotoProject = isPhotoProject,
            photoFormat = photoFormat,
            aspectRatio = aspectRatio,
            resolution = resolution,
            frameRate = frameRate,
            backgroundSpec = bgSpec,
            updatedAtMs = System.currentTimeMillis()
        )
        undoRedo.clear()
        savedStateHandle[KEY_ACTIVE_PROJECT_ID] = project.id
        _editorState.update {
            it.copy(
                project = project,
                selectedClipId = null,
                multiSelectedClipIds = emptySet(),
                isPlaying = false,
                activeToolPanel = EditorToolPanel.NONE,
                canUndo = false,
                canRedo = false
            )
        }
        viewModelScope.launch {
            storage.saveProject(project)
            storage.setActiveDraftId(project.id)
            refreshProjectList()
        }
        return project.id
    }

    fun openProject(projectId: String): Boolean {
        val target = _homeState.value.projects.firstOrNull { it.id == projectId } ?: return false
        val validateSources = _homeState.value.settings.useSourceMediaFiles
        val checkedClips = target.clips.map { clip ->
            if (!validateSources || clip.sourceUri.isNullOrBlank()) {
                clip.copy(sourceMissing = false)
            } else {
                val ok = mediaValidator.isUriAccessible(clip.sourceUri)
                clip.copy(sourceMissing = !ok)
            }
        }
        val verifiedProject = target.copy(clips = checkedClips)
        undoRedo.clear()
        savedStateHandle[KEY_ACTIVE_PROJECT_ID] = verifiedProject.id
        _editorState.update {
            it.copy(
                project = verifiedProject,
                selectedClipId = verifiedProject.clips.firstOrNull()?.id,
                multiSelectedClipIds = emptySet(),
                isPlaying = false,
                activeToolPanel = EditorToolPanel.NONE,
                canUndo = false,
                canRedo = false
            )
        }
        viewModelScope.launch { storage.setActiveDraftId(verifiedProject.id) }
        return true
    }

    fun closeEditor() {
        persistActiveProject()
        audioRecorder.stopPreview()
        savedStateHandle[KEY_ACTIVE_PROJECT_ID] = null
        _editorState.update {
            it.copy(
                project = null,
                selectedClipId = null,
                isPlaying = false,
                isFullscreenPreview = false,
                activeToolPanel = EditorToolPanel.NONE
            )
        }
        viewModelScope.launch {
            storage.setActiveDraftId(null)
            refreshProjectList()
        }
    }

    fun renameProject(projectId: String, newName: String) {
        val clean = newName.trim().ifBlank { return }
        viewModelScope.launch {
            val target = _homeState.value.projects.firstOrNull { it.id == projectId } ?: return@launch
            storage.saveProject(target.copy(name = clean, updatedAtMs = System.currentTimeMillis()))
            refreshProjectList()
        }
    }

    fun duplicateProject(projectId: String) {
        viewModelScope.launch {
            val target = _homeState.value.projects.firstOrNull { it.id == projectId } ?: return@launch
            val copy = target.copy(
                id = "proj_${UUID.randomUUID().toString().take(8)}",
                name = "${target.name} (Copy)",
                updatedAtMs = System.currentTimeMillis()
            )
            storage.saveProject(copy)
            refreshProjectList()
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            storage.deleteProject(projectId)
            refreshProjectList()
        }
    }

    private suspend fun refreshProjectList() {
        val loaded = storage.loadProjects()
        _homeState.update { it.copy(projects = loaded) }
    }

    fun persistActiveProject() {
        val current = _editorState.value.project ?: return
        viewModelScope.launch {
            storage.saveProject(current)
            refreshProjectList()
        }
    }

    private fun commitProjectMutation(
        recordUndo: Boolean = true,
        transform: (VideoProject) -> VideoProject
    ) {
        val current = _editorState.value.project ?: return
        if (recordUndo) {
            undoRedo.recordSnapshot(current)
        }
        val next = transform(current)
        _editorState.update {
            it.copy(
                project = next,
                canUndo = undoRedo.canUndo,
                canRedo = undoRedo.canRedo
            )
        }
        viewModelScope.launch {
            storage.saveProject(next)
            refreshProjectList()
        }
    }

    fun undo() {
        val current = _editorState.value.project ?: return
        val restored = undoRedo.undo(current) ?: return
        _editorState.update {
            it.copy(
                project = restored,
                canUndo = undoRedo.canUndo,
                canRedo = undoRedo.canRedo
            )
        }
        viewModelScope.launch { storage.saveProject(restored) }
    }

    fun redo() {
        val current = _editorState.value.project ?: return
        val restored = undoRedo.redo(current) ?: return
        _editorState.update {
            it.copy(
                project = restored,
                canUndo = undoRedo.canUndo,
                canRedo = undoRedo.canRedo
            )
        }
        viewModelScope.launch { storage.saveProject(restored) }
    }

    fun selectClip(clipId: String?) {
        _editorState.update { it.copy(selectedClipId = clipId) }
    }

    fun toggleMultiSelectClip(clipId: String) {
        _editorState.update { state ->
            val set = state.multiSelectedClipIds.toMutableSet()
            if (!set.add(clipId)) set.remove(clipId)
            state.copy(multiSelectedClipIds = set)
        }
    }

    fun setToolPanel(panel: EditorToolPanel) {
        _editorState.update { state ->
            val target = if (state.activeToolPanel == panel) EditorToolPanel.NONE else panel
            state.copy(activeToolPanel = target)
        }
    }

    fun setPendingAddTargetTrack(trackType: TrackType) {
        _editorState.update { it.copy(pendingAddTargetTrack = trackType) }
    }

    fun setPlaying(playing: Boolean) {
        _editorState.update { it.copy(isPlaying = playing) }
    }

    fun togglePlayPause() {
        _editorState.update { it.copy(isPlaying = !it.isPlaying) }
    }

    fun toggleFullscreenPreview() {
        _editorState.update { it.copy(isFullscreenPreview = !it.isFullscreenPreview) }
    }

    fun seekPlayheadUs(timeUs: Long) {
        val project = _editorState.value.project ?: return
        val clamped = timeUs.coerceIn(0L, project.totalDurationUs)
        _editorState.update { it.copy(project = project.copy(playheadUs = clamped)) }
    }

    fun setTimelineZoom(pxPerSec: Float) {
        _editorState.update { it.copy(timelineZoomPxPerSec = pxPerSec.coerceIn(28f, 240f)) }
    }

    fun importMediaUris(
        uris: List<Uri>,
        targetTrackType: TrackType = _editorState.value.pendingAddTargetTrack,
        relinkClipId: String? = null
    ) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            if (_editorState.value.project == null) {
                createProject(
                    name = "Imported Project",
                    isPhotoProject = false,
                    photoFormat = PhotoExportFormat.AUTO,
                    aspectRatio = AspectRatioOption.RATIO_9_16,
                    resolution = ResolutionOption.FHD_1080P,
                    frameRate = 60,
                    backgroundPreset = ProjectBackgroundPreset.BLACK
                )
            }
            val defaultPhotoUs = (_homeState.value.settings.defaultPhotoDurationSec * 1_000_000L).toLong()
            var lastAddedId: String? = null
            var rejected = 0

            uris.forEach { uri ->
                val info = mediaValidator.validateAndInspect(uri)
                if (info == null) {
                    rejected++
                    return@forEach
                }

                if (relinkClipId != null) {
                    commitProjectMutation { proj ->
                        val existing = proj.clips.firstOrNull { it.id == relinkClipId } ?: return@commitProjectMutation proj
                        TimelineEngine.replaceClipModel(
                            proj,
                            existing.copy(
                                sourceUri = info.uri,
                                sourceMissing = false,
                                label = info.displayName,
                                sourceTotalDurationUs = info.durationUs,
                                waveformSamples = info.waveformSamples
                            )
                        )
                    }
                    return@launch
                }

                val trackType = when {
                    info.clipType == ClipType.AUDIO -> TrackType.AUDIO
                    targetTrackType == TrackType.IMAGE_PIP -> TrackType.IMAGE_PIP
                    else -> TrackType.VIDEO_MAIN
                }
                val durUs = if (info.clipType == ClipType.IMAGE) defaultPhotoUs else info.durationUs
                val clip = TimelineClip(
                    id = "",
                    trackId = "",
                    type = info.clipType,
                    label = info.displayName,
                    sourceUri = info.uri,
                    durationUs = durUs,
                    sourceTotalDurationUs = durUs,
                    waveformSamples = info.waveformSamples
                )
                commitProjectMutation { proj ->
                    val (updated, id) = TimelineEngine.addClip(proj, clip, trackType)
                    lastAddedId = id
                    val withThumb = if (updated.thumbnailUri == null && info.clipType != ClipType.AUDIO) {
                        updated.copy(thumbnailUri = info.uri)
                    } else updated
                    withThumb
                }
            }

            if (lastAddedId != null) {
                _editorState.update { it.copy(selectedClipId = lastAddedId, activeToolPanel = EditorToolPanel.NONE) }
                _messages.tryEmit("Added to timeline")
            } else if (rejected > 0) {
                _messages.tryEmit("Selected media is unsupported or corrupted.")
            }
        }
    }

    fun addTextClip(initialText: String = "A Day in Nature") {
        val durUs = (_homeState.value.settings.defaultPhotoDurationSec * 1_000_000L).toLong()
        val clip = TimelineClip(
            id = "",
            trackId = "",
            type = ClipType.TEXT,
            label = initialText,
            durationUs = durUs,
            sourceTotalDurationUs = durUs,
            textOverlay = TextOverlaySpec(text = initialText)
        )
        var addedId = ""
        commitProjectMutation { proj ->
            val (updated, id) = TimelineEngine.addClip(proj, clip, TrackType.TEXT)
            addedId = id
            updated
        }
        _editorState.update {
            it.copy(selectedClipId = addedId, activeToolPanel = EditorToolPanel.TEXT_EDIT)
        }
    }

    fun addColorClip(spec: ColorClipSpec) {
        val durUs = (_homeState.value.settings.defaultPhotoDurationSec * 1_000_000L).toLong()
        val clip = TimelineClip(
            id = "",
            trackId = "",
            type = ClipType.COLOR,
            label = "Color Backdrop",
            durationUs = durUs,
            sourceTotalDurationUs = durUs,
            opacity = spec.opacity,
            colorClip = spec
        )
        var addedId = ""
        val target = if (_editorState.value.pendingAddTargetTrack == TrackType.IMAGE_PIP) {
            TrackType.IMAGE_PIP
        } else {
            TrackType.VIDEO_MAIN
        }
        commitProjectMutation { proj ->
            val (updated, id) = TimelineEngine.addClip(proj, clip, target)
            addedId = id
            updated
        }
        _editorState.update { it.copy(selectedClipId = addedId, activeToolPanel = EditorToolPanel.NONE) }
    }

    fun addAudioTrackToTimeline(track: LocalAudioTrack) {
        val durUs = (track.durationMs * 1000L).coerceAtLeast(1_000_000L)
        viewModelScope.launch {
            val waveform = mediaValidator.extractWaveformSamples(Uri.parse(track.uri), 64)
            val clip = TimelineClip(
                id = "",
                trackId = "",
                type = ClipType.AUDIO,
                label = track.title,
                sourceUri = track.uri,
                durationUs = durUs,
                sourceTotalDurationUs = durUs,
                waveformSamples = waveform
            )
            var addedId = ""
            commitProjectMutation { proj ->
                val (updated, id) = TimelineEngine.addClip(proj, clip, TrackType.AUDIO)
                addedId = id
                updated
            }
            _editorState.update {
                it.copy(selectedClipId = addedId, activeToolPanel = EditorToolPanel.NONE)
            }
        }
    }

    fun addRecordedVoiceover(file: File) {
        viewModelScope.launch {
            val uri = Uri.fromFile(file)
            val info = mediaValidator.validateAndInspect(uri, ClipType.AUDIO)
            val durUs = info?.durationUs ?: 3_000_000L
            val clip = TimelineClip(
                id = "",
                trackId = "",
                type = ClipType.AUDIO,
                label = file.nameWithoutExtension,
                sourceUri = uri.toString(),
                durationUs = durUs,
                sourceTotalDurationUs = durUs,
                waveformSamples = info?.waveformSamples ?: List(48) { 0.45f }
            )
            var addedId = ""
            commitProjectMutation { proj ->
                val (updated, id) = TimelineEngine.addClip(proj, clip, TrackType.AUDIO)
                addedId = id
                updated
            }
            refreshAudioLibrary()
            _editorState.update {
                it.copy(selectedClipId = addedId, activeToolPanel = EditorToolPanel.NONE)
            }
        }
    }

    fun extractAudioFromVideoClips(clips: List<TimelineClip>) {
        if (clips.isEmpty()) return
        viewModelScope.launch {
            var count = 0
            clips.forEach { clip ->
                val uriStr = clip.sourceUri ?: return@forEach
                val extracted = audioExtractor.extractAudioFromVideo(Uri.parse(uriStr), clip.label)
                if (extracted != null) {
                    count++
                    addAudioTrackToTimeline(extracted)
                }
            }
            refreshAudioLibrary()
            if (count > 0) {
                _messages.tryEmit("Extracted audio from $count clip(s)")
            } else {
                _messages.tryEmit("No audio track found in selected clip")
            }
        }
    }

    fun toggleFavoriteAudio(trackId: String) {
        val next = _editorState.value.favoriteAudioIds.toMutableSet().apply {
            if (!add(trackId)) remove(trackId)
        }
        _editorState.update { state ->
            state.copy(
                favoriteAudioIds = next,
                localAudioTracks = state.localAudioTracks.map {
                    it.copy(isFavorite = it.id in next)
                }
            )
        }
        viewModelScope.launch { storage.saveFavoriteAudioIds(next) }
    }

    fun refreshAudioLibrary() {
        viewModelScope.launch {
            val tracks = audioExtractor.loadSavedLocalAudio(_editorState.value.favoriteAudioIds)
            _editorState.update { it.copy(localAudioTracks = tracks) }
        }
    }

    fun importCustomFont(uri: Uri) {
        viewModelScope.launch {
            val dir = File(getApplication<Application>().filesDir, "imported_fonts").apply { mkdirs() }
            val outFile = File(dir, "font_${System.currentTimeMillis()}.ttf")
            runCatching {
                getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
                    outFile.outputStream().use { output -> input.copyTo(output) }
                }
            }.onSuccess {
                if (outFile.exists() && outFile.length() > 0L) {
                    _editorState.update {
                        it.copy(importedFontPaths = it.importedFontPaths + outFile.absolutePath)
                    }
                    _messages.tryEmit("Font imported")
                }
            }
        }
    }

    fun recordRecentFont(fontName: String) {
        val updated = (listOf(fontName) + _editorState.value.recentFonts).distinct().take(10)
        _editorState.update { it.copy(recentFonts = updated) }
        viewModelScope.launch { storage.saveRecentFonts(updated) }
    }

    // Clip actions
    fun splitSelectedClip() {
        val clipId = _editorState.value.selectedClipId ?: return
        commitProjectMutation { TimelineEngine.splitClipAtPlayhead(it, clipId) }
    }

    fun duplicateSelectedClip() {
        val clipId = _editorState.value.selectedClipId ?: return
        var newId: String? = null
        commitProjectMutation { proj ->
            val (updated, id) = TimelineEngine.duplicateClip(proj, clipId)
            newId = id
            updated
        }
        if (newId != null) _editorState.update { it.copy(selectedClipId = newId) }
    }

    fun deleteSelectedClip() {
        val clipId = _editorState.value.selectedClipId ?: return
        commitProjectMutation { TimelineEngine.deleteClip(it, clipId) }
        _editorState.update {
            it.copy(
                selectedClipId = it.project?.clips?.firstOrNull()?.id,
                activeToolPanel = EditorToolPanel.NONE
            )
        }
    }

    fun flipSelectedClip(horizontal: Boolean) {
        val clip = _editorState.value.selectedClip ?: return
        commitProjectMutation { proj ->
            TimelineEngine.replaceClipModel(
                proj,
                if (horizontal) clip.copy(flipHorizontal = !clip.flipHorizontal)
                else clip.copy(flipVertical = !clip.flipVertical)
            )
        }
    }

    fun addKeyframeOnSelectedClip() {
        val clipId = _editorState.value.selectedClipId ?: return
        commitProjectMutation { TimelineEngine.addOrUpdateKeyframe(it, clipId) }
        _messages.tryEmit("Keyframe added")
    }

    fun updateSelectedClip(recordUndo: Boolean = true, transform: (TimelineClip) -> TimelineClip) {
        val clip = _editorState.value.selectedClip ?: return
        commitProjectMutation(recordUndo = recordUndo) { proj ->
            TimelineEngine.replaceClipModel(proj, transform(clip))
        }
    }

    fun updateClipTransformFromGesture(clipId: String, offsetX: Float, offsetY: Float, scale: Float, rotationDeg: Float) {
        val proj = _editorState.value.project ?: return
        val clip = proj.clips.firstOrNull { it.id == clipId } ?: return
        val updated = clip.copy(
            offsetX = offsetX.coerceIn(-1.2f, 1.2f),
            offsetY = offsetY.coerceIn(-1.2f, 1.2f),
            scale = scale.coerceIn(0.2f, 4f),
            rotationDeg = rotationDeg
        )
        _editorState.update {
            it.copy(project = TimelineEngine.replaceClipModel(proj, updated))
        }
    }

    fun trimClip(clipId: String, isStart: Boolean, deltaUs: Long) {
        commitProjectMutation(recordUndo = false) { proj ->
            if (isStart) TimelineEngine.trimClipStart(proj, clipId, deltaUs)
            else TimelineEngine.trimClipEnd(proj, clipId, deltaUs)
        }
    }

    fun moveClipHorizontally(clipId: String, deltaUs: Long) {
        commitProjectMutation(recordUndo = false) { proj ->
            TimelineEngine.moveClipTime(proj, clipId, deltaUs)
        }
    }

    fun moveClipToTrack(clipId: String, targetTrackId: String) {
        commitProjectMutation { TimelineEngine.moveClipToTrack(it, clipId, targetTrackId) }
    }

    fun toggleTrackLock(trackId: String) {
        commitProjectMutation(recordUndo = false) { TimelineEngine.toggleTrackLock(it, trackId) }
    }

    fun updateProjectSettings(recordUndo: Boolean = true, transform: (VideoProject) -> VideoProject) {
        commitProjectMutation(recordUndo = recordUndo, transform = transform)
    }

    fun mergeMultiSelectedToGroup(maskingEnabled: Boolean) {
        val ids = _editorState.value.multiSelectedClipIds.toList()
        if (ids.size < 2) return
        commitProjectMutation { TimelineEngine.mergeClipsToGroup(it, ids, maskingEnabled) }
        _editorState.update { it.copy(multiSelectedClipIds = emptySet()) }
    }

    fun startExport(config: ExportConfig) {
        val project = _editorState.value.project ?: return
        ExportCoordinator.startExport(getApplication(), project, config)
    }

    fun pauseOrResumeExport() {
        ExportCoordinator.togglePause()
    }

    fun cancelExport() {
        ExportCoordinator.cancelExport(getApplication())
    }

    fun resetExportState() {
        ExportCoordinator.resetState()
    }

    fun availableStorageBytes(): Long = ExportCoordinator.availableStorageBytes(getApplication())

    override fun onCleared() {
        audioRecorder.releaseAll()
        super.onCleared()
    }

    companion object {
        private const val KEY_ACTIVE_PROJECT_ID = "active_project_id"
    }
}
