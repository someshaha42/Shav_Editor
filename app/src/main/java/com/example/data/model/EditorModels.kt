package com.example.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class AspectRatioOption(val label: String, val ratioWidth: Float, val ratioHeight: Float) {
    ORIGINAL("Original", 16f, 9f),
    RATIO_9_16("9:16", 9f, 16f),
    RATIO_1_1("1:1", 1f, 1f),
    RATIO_16_9("16:9", 16f, 9f),
    RATIO_4_5("4:5", 4f, 5f),
    RATIO_5_8("5.8", 9f, 19.5f),
    RATIO_3_4("3:4", 3f, 4f),
    RATIO_4_3("4:3", 4f, 3f);

    fun asFloat(): Float = ratioWidth / ratioHeight
}

@Serializable
enum class ResolutionOption(val label: String, val shortEdge: Int) {
    HD_720P("HD 720p", 720),
    FHD_1080P("FHD 1080p", 1080),
    UHD_4K("4K 2160p", 2160);

    fun dimensionsFor(aspectRatio: AspectRatioOption): Pair<Int, Int> {
        val ratio = aspectRatio.asFloat()
        return if (ratio >= 1f) {
            val height = shortEdge
            val width = ((height * ratio).toInt() / 2) * 2
            width to height
        } else {
            val width = shortEdge
            val height = ((width / ratio).toInt() / 2) * 2
            width to height
        }
    }
}

@Serializable
enum class PhotoExportFormat(val label: String) {
    AUTO("Auto"),
    PNG("PNG"),
    JPG("JPG")
}

@Serializable
enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System Default")
}

@Serializable
enum class ProjectBackgroundPreset(val label: String) {
    TRANSPARENT("Transparent"),
    BLACK("Black"),
    WHITE("White"),
    BLUR("Blur")
}

@Serializable
enum class TrackType {
    TEXT,
    IMAGE_PIP,
    VIDEO_MAIN,
    AUDIO
}

@Serializable
enum class ClipType {
    VIDEO,
    IMAGE,
    AUDIO,
    TEXT,
    COLOR
}

@Serializable
enum class BlendModeOption(val label: String) {
    NORMAL("Normal"),
    LIGHTEN("Lighten"),
    SCREEN("Screen"),
    DODGE("Dodge"),
    DARKEN("Darken"),
    MULTIPLY("Multiply"),
    OVERLAY("Overlay"),
    HARD("Hard"),
    ISOLATE("Isolate"),
    CONTRAST("Contrast"),
    DIVIDE("Divide")
}

@Serializable
enum class EasingPreset(val label: String) {
    CUSTOM("Custom Curve"),
    LINEAR("Linear"),
    EASE_IN("Ease In"),
    EASE_OUT("Ease Out"),
    EASE_IN_OUT("Ease In Out")
}

@Serializable
data class CubicBezierCurve(
    val p1x: Float = 0.42f,
    val p1y: Float = 0.0f,
    val p2x: Float = 0.58f,
    val p2y: Float = 1.0f,
    val preset: EasingPreset = EasingPreset.EASE_IN_OUT
) {
    companion object {
        fun fromPreset(preset: EasingPreset): CubicBezierCurve = when (preset) {
            EasingPreset.LINEAR -> CubicBezierCurve(0.25f, 0.25f, 0.75f, 0.75f, EasingPreset.LINEAR)
            EasingPreset.EASE_IN -> CubicBezierCurve(0.42f, 0f, 1f, 1f, EasingPreset.EASE_IN)
            EasingPreset.EASE_OUT -> CubicBezierCurve(0f, 0f, 0.58f, 1f, EasingPreset.EASE_OUT)
            EasingPreset.EASE_IN_OUT -> CubicBezierCurve(0.42f, 0f, 0.58f, 1f, EasingPreset.EASE_IN_OUT)
            EasingPreset.CUSTOM -> CubicBezierCurve(0.35f, 0.05f, 0.65f, 0.95f, EasingPreset.CUSTOM)
        }
    }
}

@Serializable
enum class PerspectivePreset(val label: String) {
    NORMAL("Normal"),
    VERTICAL("Vertical"),
    HORIZONTAL("Horizontal"),
    RIGHT("Right"),
    LEFT("Left"),
    CUSTOM("Custom")
}

@Serializable
data class PerspectiveTransform(
    val enabled: Boolean = false,
    val preset: PerspectivePreset = PerspectivePreset.NORMAL,
    val topLeftX: Float = 0f,
    val topLeftY: Float = 0f,
    val topRightX: Float = 1f,
    val topRightY: Float = 0f,
    val bottomLeftX: Float = 0f,
    val bottomLeftY: Float = 1f,
    val bottomRightX: Float = 1f,
    val bottomRightY: Float = 1f
) {
    companion object {
        fun fromPreset(preset: PerspectivePreset): PerspectiveTransform = when (preset) {
            PerspectivePreset.NORMAL -> PerspectiveTransform(enabled = false, preset = preset)
            PerspectivePreset.VERTICAL -> PerspectiveTransform(
                enabled = true, preset = preset,
                topLeftX = 0.14f, topLeftY = 0.04f,
                topRightX = 0.86f, topRightY = 0.04f,
                bottomLeftX = 0.02f, bottomLeftY = 0.96f,
                bottomRightX = 0.98f, bottomRightY = 0.96f
            )
            PerspectivePreset.HORIZONTAL -> PerspectiveTransform(
                enabled = true, preset = preset,
                topLeftX = 0.06f, topLeftY = 0.12f,
                topRightX = 0.94f, topRightY = 0.02f,
                bottomLeftX = 0.06f, bottomLeftY = 0.88f,
                bottomRightX = 0.94f, bottomRightY = 0.98f
            )
            PerspectivePreset.RIGHT -> PerspectiveTransform(
                enabled = true, preset = preset,
                topLeftX = 0.04f, topLeftY = 0.03f,
                topRightX = 0.94f, topRightY = 0.14f,
                bottomLeftX = 0.04f, bottomLeftY = 0.97f,
                bottomRightX = 0.94f, bottomRightY = 0.86f
            )
            PerspectivePreset.LEFT -> PerspectiveTransform(
                enabled = true, preset = preset,
                topLeftX = 0.06f, topLeftY = 0.14f,
                topRightX = 0.96f, topRightY = 0.03f,
                bottomLeftX = 0.06f, bottomLeftY = 0.86f,
                bottomRightX = 0.96f, bottomRightY = 0.97f
            )
            PerspectivePreset.CUSTOM -> PerspectiveTransform(enabled = true, preset = preset)
        }
    }
}

@Serializable
data class CropTransform(
    val enabled: Boolean = false,
    val aspectLabel: String = "Free",
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f,
    val feather: Float = 0f,
    val featherInner: Boolean = false,
    val innerMaskHide: Boolean = false,
    val outerMaskHide: Boolean = false
)

@Serializable
data class NormalizedPoint(val x: Float, val y: Float)

@Serializable
data class EraserStroke(
    val points: List<NormalizedPoint>,
    val size: Float = 68f,
    val opacity: Float = 100f,
    val hardness: Float = 53f,
    val isRestore: Boolean = false
)

@Serializable
data class EraserMaskData(
    val enabled: Boolean = false,
    val inverted: Boolean = false,
    val strokes: List<EraserStroke> = emptyList()
)

@Serializable
enum class CanvasBackgroundType {
    NONE,
    IMAGE,
    BLUR,
    COLOR,
    GRADIENT,
    PATTERN,
    TEXTURE
}

@Serializable
data class CanvasBackgroundSpec(
    val type: CanvasBackgroundType = CanvasBackgroundType.NONE,
    val blurLevel: Int = 0,
    val primaryColorArgb: Long = 0xFF000000L,
    val secondaryColorArgb: Long = 0xFF1E222EL,
    val patternIndex: Int = 0,
    val assetName: String? = null,
    val imageUri: String? = null
)

@Serializable
data class EqualizerSettings(
    val enabled: Boolean = false,
    val bandsDb: List<Float> = List(10) { 0f }
) {
    companion object {
        val FREQUENCY_LABELS = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")
    }
}

@Serializable
data class NoiseGateFx(
    val enabled: Boolean = false,
    val mix: Float = 100f,
    val thresholdDb: Float = -50f,
    val attackMs: Float = 5f,
    val holdMs: Float = 50f,
    val releaseMs: Float = 100f,
    val rangeDb: Float = 80f
)

@Serializable
data class FilterFx(
    val enabled: Boolean = false,
    val mix: Float = 100f,
    val cutoffHz: Float = 5000f,
    val resonance: Float = 0.71f,
    val slope24Db: Boolean = false
)

@Serializable
data class ReverbFx(
    val enabled: Boolean = false,
    val mix: Float = 81f,
    val roomSize: Float = 50f,
    val decaySec: Float = 1.6f,
    val damping: Float = 50f,
    val wet: Float = 30f,
    val dry: Float = 100f,
    val width: Float = 100f,
    val preDelayMs: Float = 0f
)

@Serializable
data class EchoFx(
    val enabled: Boolean = false,
    val mix: Float = 60f,
    val timeMs: Float = 250f,
    val feedback: Float = 35f,
    val echoLevel: Float = 30f,
    val pingPong: Boolean = false,
    val lowCutHz: Float = 80f
)

@Serializable
data class HallFx(
    val enabled: Boolean = false,
    val echo: Float = 55f,
    val reverberation: Float = 71f
)

@Serializable
data class AudioFxSettings(
    val noiseGate: NoiseGateFx = NoiseGateFx(),
    val lowPass: FilterFx = FilterFx(cutoffHz = 5000f),
    val highPass: FilterFx = FilterFx(cutoffHz = 200f),
    val reverb: ReverbFx = ReverbFx(),
    val echo: EchoFx = EchoFx(),
    val hall: HallFx = HallFx()
)

@Serializable
data class KeyframePoint(
    val id: String,
    val timeOffsetUs: Long,
    val scale: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f
)

@Serializable
enum class TextCaseMode {
    UPPER, TITLE, LOWER
}

@Serializable
enum class TextAlignOption {
    LEFT, CENTER, RIGHT
}

@Serializable
data class TextOverlaySpec(
    val text: String = "A Day in Nature",
    val fontName: String = "SansSerif",
    val fontAssetPath: String? = null,
    val fontSizeSp: Float = 28f,
    val colorArgb: Long = 0xFFFFFFFFL,
    val isItalic: Boolean = false,
    val isUnderline: Boolean = false,
    val caseMode: TextCaseMode = TextCaseMode.TITLE,
    val alignment: TextAlignOption = TextAlignOption.CENTER,
    val lineSpacing: Float = 1.1f,
    val letterSpacing: Float = 0f
)

@Serializable
enum class ColorClipMode {
    AUTO, SOLID, GRADIENT
}

@Serializable
data class ColorClipSpec(
    val mode: ColorClipMode = ColorClipMode.SOLID,
    val primaryColorArgb: Long = 0xFFFF3B30L,
    val secondaryColorArgb: Long = 0xFF00C2FFL,
    val opacity: Float = 1f
)

@Serializable
data class TimelineClip(
    val id: String,
    val trackId: String,
    val type: ClipType,
    val label: String,
    val sourceUri: String? = null,
    val sourceMissing: Boolean = false,
    val startTimeUs: Long = 0L,
    val durationUs: Long = 4_500_000L,
    val sourceTrimStartUs: Long = 0L,
    val sourceTotalDurationUs: Long = 4_500_000L,
    val speed: Float = 1f,
    val useSpeedCurve: Boolean = false,
    val speedCurve: CubicBezierCurve = CubicBezierCurve(),
    val keepPitch: Boolean = true,
    val pitchSemitones: Float = 0f,
    val opacity: Float = 1f,
    val opacityEnabled: Boolean = true,
    val volume: Float = 1f,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val scale: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val rotationDeg: Float = 0f,
    val blendMode: BlendModeOption = BlendModeOption.NORMAL,
    val blendInvert: Boolean = false,
    val blendSilhouetteBg: Boolean = false,
    val blendSilhouetteColorArgb: Long = 0xFF00D1FFL,
    val crop: CropTransform = CropTransform(),
    val eraserMask: EraserMaskData = EraserMaskData(),
    val perspective: PerspectiveTransform = PerspectiveTransform(),
    val keyframes: List<KeyframePoint> = emptyList(),
    val textOverlay: TextOverlaySpec? = null,
    val colorClip: ColorClipSpec? = null,
    val equalizer: EqualizerSettings = EqualizerSettings(),
    val audioFx: AudioFxSettings = AudioFxSettings(),
    val waveformSamples: List<Float> = emptyList(),
    val groupId: String? = null,
    val transitionDurationUs: Long = 0L,
    val linkedToClipId: String? = null
) {
    val endTimeUs: Long get() = startTimeUs + durationUs
}

@Serializable
data class TimelineTrack(
    val id: String,
    val type: TrackType,
    val label: String,
    val isLocked: Boolean = false,
    val isMuted: Boolean = false,
    val orderIndex: Int = 0
)

@Serializable
data class LayerGroup(
    val id: String,
    val name: String,
    val clipIds: List<String>,
    val maskingEnabled: Boolean = false
)

@Serializable
data class VideoProject(
    val id: String,
    val name: String,
    val isPhotoProject: Boolean = false,
    val photoFormat: PhotoExportFormat = PhotoExportFormat.AUTO,
    val aspectRatio: AspectRatioOption = AspectRatioOption.RATIO_9_16,
    val resolution: ResolutionOption = ResolutionOption.FHD_1080P,
    val frameRate: Int = 60,
    val backgroundSpec: CanvasBackgroundSpec = CanvasBackgroundSpec(),
    val tracks: List<TimelineTrack> = defaultTracks(),
    val clips: List<TimelineClip> = emptyList(),
    val groups: List<LayerGroup> = emptyList(),
    val masterVolume: Float = 0.75f,
    val canvasZoom: Float = 1f,
    val snapEnabled: Boolean = true,
    val playheadUs: Long = 0L,
    val updatedAtMs: Long = 0L,
    val thumbnailUri: String? = null
) {
    val totalDurationUs: Long
        get() = clips.maxOfOrNull { it.endTimeUs }?.coerceAtLeast(1_000_000L) ?: 5_000_000L

    val estimatedSizeMb: Int
        get() {
            val seconds = (totalDurationUs / 1_000_000.0).coerceAtLeast(1.0)
            val mbps = when (resolution) {
                ResolutionOption.HD_720P -> 6.0
                ResolutionOption.FHD_1080P -> 17.28
                ResolutionOption.UHD_4K -> 42.0
            }
            return ((seconds * mbps) / 8.0).toInt().coerceAtLeast(1)
        }

    companion object {
        fun defaultTracks(): List<TimelineTrack> = listOf(
            TimelineTrack(id = "track_text", type = TrackType.TEXT, label = "Text", orderIndex = 0),
            TimelineTrack(id = "track_pip", type = TrackType.IMAGE_PIP, label = "Overlay", orderIndex = 1),
            TimelineTrack(id = "track_main", type = TrackType.VIDEO_MAIN, label = "Main", orderIndex = 2),
            TimelineTrack(id = "track_audio", type = TrackType.AUDIO, label = "Audio", orderIndex = 3)
        )
    }
}

@Serializable
data class EditorSettings(
    val allowUnlimitedVideoLayers: Boolean = false,
    val useSourceMediaFiles: Boolean = true,
    val defaultPhotoDurationSec: Float = 4.5f,
    val defaultTransitionDurationSec: Float = 1.5f,
    val linkElementsToFrame: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.DARK
)

@Serializable
data class LocalAudioTrack(
    val id: String,
    val title: String,
    val artist: String,
    val uri: String,
    val durationMs: Long,
    val dateAddedSec: Long,
    val sizeBytes: Long,
    val isFavorite: Boolean = false
)

@Serializable
data class DiscoveredAsset(
    val name: String,
    val assetPath: String,
    val sizeBytes: Long,
    val isValidBinary: Boolean
)

@Serializable
enum class ExportMode {
    VIDEO,
    AUDIO_ONLY,
    FRAME_PNG
}

@Serializable
data class ExportConfig(
    val projectId: String,
    val resolution: ResolutionOption = ResolutionOption.FHD_1080P,
    val frameRate: Int = 50,
    val qualityFraction: Float = 0.65f,
    val mode: ExportMode = ExportMode.VIDEO
) {
    val bitrateMbps: Float
        get() {
            val base = when (resolution) {
                ResolutionOption.HD_720P -> 4f..14f
                ResolutionOption.FHD_1080P -> 8f..26f
                ResolutionOption.UHD_4K -> 22f..65f
            }
            return base.start + (base.endInclusive - base.start) * qualityFraction.coerceIn(0f, 1f)
        }
}

enum class ExportPhase {
    IDLE,
    EXPORTING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELLED
}

data class ExportProgressState(
    val phase: ExportPhase = ExportPhase.IDLE,
    val progressPercent: Int = 0,
    val estimatedSecondsRemaining: Int = 0,
    val outputUri: String? = null,
    val outputDisplayName: String? = null,
    val outputSummary: String? = null,
    val errorMessage: String? = null,
    val pauseReason: String? = null
)
