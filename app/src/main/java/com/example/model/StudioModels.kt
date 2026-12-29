package com.example.model

import com.squareup.moshi.JsonClass
import java.util.UUID

enum class RigView(val label: String) {
    FRONT("Depan"),
    THREE_QUARTER_RIGHT("3/4 Kanan"),
    THREE_QUARTER_LEFT("3/4 Kiri");

    val is34: Boolean get() = this != FRONT
    val isFlipped: Boolean get() = this == THREE_QUARTER_LEFT
}

enum class BodyStyle(val label: String) {
    CLASSIC("Klasik"),
    ALIEN("Alien"),
}

enum class AnimPreset(val label: String, val badge: String) {
    NONE("Manual", "MAN"),
    IDLE("Napas", "ZZZ"),
    TALK("Ngobrol", "BLB"),
    WAVE("Melambai", "HAI"),
    WALK("Jalan", "JLN"),
    RUN("Lari Panik", "LAR"),
    JUMP("Lompat", "HOP"),
    ANGRY("Ngegas", "GAS"),
    SHOCK("Kaget", "SYK"),
    SAD("Sedih", "SDH"),
    THINK("Mikir", "MKR"),
    LAUGH("Ngakak", "WKW"),
    DANCE("Joget", "JGT"),
    DIZZY("Pusing", "PSY"),
}

enum class BrowMode(val label: String) {
    NORMAL("Normal"),
    ANGRY("Marah"),
    SHOCK("Kaget"),
    SAD("Sedih"),
    SUSPECT("Curiga"),
}

enum class MouthShape(val label: String) {
    IDLE("Diam"),
    A("A"),
    O("O"),
    E("E"),
    SAD("Sedih"),
    SMIRK("Smirk"),
    SCREAM("Teriak"),
}

enum class AccessoryType(val label: String, val isHeadSlot: Boolean = true) {
    NONE("Polos", isHeadSlot = true),
    CAP("Topi", isHeadSlot = true),
    PECI("Peci", isHeadSlot = true),
    HAIR("Jambul", isHeadSlot = true),
    BEANIE("Kupluk", isHeadSlot = true),
    HEADBAND("Ikat", isHeadSlot = true),
    CROWN("Mahkota", isHeadSlot = true),
    HELMET("Helm", isHeadSlot = true),
    BUCKET_HAT("Bucket", isHeadSlot = true),
    COWBOY("Koboi", isHeadSlot = true),
    HEADPHONES("Headset", isHeadSlot = true),
    GLASSES("Kacamata", isHeadSlot = false),
    SUNGLASSES("Hitam", isHeadSlot = false),
    MUSTACHE("Kumis", isHeadSlot = false),
    EYEPATCH("Bajak", isHeadSlot = false),
    MASK("Masker", isHeadSlot = false),
    BLUSH("Blush", isHeadSlot = false),
    BANDAGE("Plester", isHeadSlot = false),
}

enum class HandPropType(val label: String) {
    NONE("Polos"),
    MIC("Mic"),
    PHONE("HP"),
    COFFEE("Kopi"),
    MONEY("Uang"),
    FAN("Kipas"),
    PAN("Wajan"),
    SANDAL("Sandal"),
    HEART_BALLOON("Balon"),
    LOLLIPOP("Permen"),
    BOOK("Buku"),
}

data class CameraTransform(
    val zoom: Float = 1.0f,
    val x: Float = 0.0f,
    val y: Float = 0.0f,
    val tilt: Float = 0.0f,
)

enum class CameraPreset(val label: String, val zoom: Float, val focusY: Float, val tiltDeg: Float) {
    NORMAL("Normal", 1.0f, 0.50f, 0f),
    ZOOM_ACTIVE("Zoom Aktif", 1.65f, 0.30f, 0f),
    CLOSE_LEFT("Zoom Kiri", 1.80f, 0.30f, -2.5f),
    CLOSE_RIGHT("Zoom Kanan", 1.80f, 0.30f, 2.5f),
    DRAMATIC("Dramatis", 2.05f, 0.27f, -5.5f);

    fun toTransform(): CameraTransform = when (this) {
        NORMAL -> CameraTransform(zoom = 1.0f, x = 0.0f, y = 0.0f, tilt = 0f)
        ZOOM_ACTIVE -> CameraTransform(zoom = 1.65f, x = 0.0f, y = -0.18f, tilt = 0f)
        CLOSE_LEFT -> CameraTransform(zoom = 1.80f, x = -0.18f, y = -0.18f, tilt = -2.5f)
        CLOSE_RIGHT -> CameraTransform(zoom = 1.80f, x = 0.18f, y = -0.18f, tilt = 2.5f)
        DRAMATIC -> CameraTransform(zoom = 2.05f, x = 0.0f, y = -0.22f, tilt = -5.5f)
    }
}

enum class VfxCategory(val label: String) {
    ACTION("Aksi"),
    WEATHER("Cuaca"),
    FILTER("Filter"),
    HEAD("Kepala"),
}

enum class ComicVfx(
    val label: String,
    val isHeadVfx: Boolean,
    val category: VfxCategory = if (isHeadVfx) VfxCategory.HEAD else VfxCategory.ACTION,
) {
    // Existing 8 screen VFX (preserved for saved project compatibility)
    SPEEDLINES("Speedlines", false, VfxCategory.ACTION),
    SHAKE("Getar Layar", false, VfxCategory.ACTION),
    AWKWARD("Hening ...", false, VfxCategory.ACTION),
    VIGNETTE("Vignette", false, VfxCategory.FILTER),
    RAIN("Hujan", false, VfxCategory.WEATHER),
    SNOW("Salju", false, VfxCategory.WEATHER),
    SPARKLE_FX("Kilau", false, VfxCategory.WEATHER),
    CONFETTI("Konfeti", false, VfxCategory.WEATHER),

    // New 12 screen VFX
    FLASH("Kilat Putih", false, VfxCategory.ACTION),
    LIGHTNING("Petir", false, VfxCategory.ACTION),
    FIRE("Api Membara", false, VfxCategory.ACTION),
    FOCUS_YELLOW("Sorot Kaget", false, VfxCategory.ACTION),
    LEAVES("Daun Gugur", false, VfxCategory.WEATHER),
    FOG("Kabut", false, VfxCategory.WEATHER),
    HEARTS("Hati Melayang", false, VfxCategory.WEATHER),
    BUBBLES("Gelembung", false, VfxCategory.WEATHER),
    BW("Hitam Putih", false, VfxCategory.FILTER),
    SEPIA("Jadul", false, VfxCategory.FILTER),
    VHS("VHS Glitch", false, VfxCategory.FILTER),
    SPOTLIGHT("Lampu Sorot", false, VfxCategory.FILTER),

    // Head VFX
    ANGER_VEIN("Urat Marah", true, VfxCategory.HEAD),
    SWEAT("Keringat", true, VfxCategory.HEAD),
    EXCLAMATION("Tanda !", true, VfxCategory.HEAD),
    QUESTION("Tanda ?", true, VfxCategory.HEAD),
}

enum class StickerType(val label: String) {
    ANGER_VEIN("Marah"),
    SWEAT("Keringat"),
    EXCLAMATION("Tanda !"),
    QUESTION("Tanda ?"),
    EXCL_QUEST("!?"),
    SPARKLE("Kilau"),
    HEART("Hati"),
    IDEA("Ide"),
    CUSTOM_IMAGE("Foto"),
}

@JsonClass(generateAdapter = true)
data class StickerOverlay(
    val id: String = UUID.randomUUID().toString(),
    val type: StickerType = StickerType.ANGER_VEIN,
    val posX: Float = 0.5f,
    val posY: Float = 0.30f,
    val scale: Float = 1.0f,
    val rotation: Float = 0f,
    val customImagePath: String? = null,
)

enum class BackgroundPreset(val label: String) {
    CHECKER("Green Scr"),
    PINK("Pink"),
    WHITE("Putih"),
    KAMAR("Kamar"),
    WARUNG("Warung"),
    JALAN("Jalan"),
    GALLERY("Galeri"),
}

enum class ExportResolution(val label: String, val shortEdge: Int, val baseBitrate: Int) {
    HD_720P("720p HD", 720, 3_500_000),
    FHD_1080P("1080p FHD", 1080, 6_500_000),
}

enum class ExportFps(val label: String, val fps: Int, val bitrateMultiplier: Float) {
    FPS_24("24 FPS", 24, 1.0f),
    FPS_30("30 FPS", 30, 1.15f),
    FPS_60("60 FPS", 60, 1.45f),
}

enum class AspectMode(val label: String, val widthRatio: Float, val heightRatio: Float, val exportW: Int, val exportH: Int) {
    PORTRAIT_9_16("9:16", 9f, 16f, 720, 1280),
    LANDSCAPE_16_9("16:9", 16f, 9f, 1280, 720),
    SQUARE_1_1("1:1", 1f, 1f, 720, 720);

    fun exportDimensions(resolution: ExportResolution): Pair<Int, Int> {
        val s = resolution.shortEdge
        val longEdge = ((s * 16) / 9).let { if (it % 2 == 0) it else it + 1 }
        return when (this) {
            PORTRAIT_9_16 -> s to longEdge
            LANDSCAPE_16_9 -> longEdge to s
            SQUARE_1_1 -> s to s
        }
    }
}

enum class StudioTab(val label: String) {
    ANIM("Animasi"),
    CHAR("Tokoh"),
    ACCESSORIES("Aksesoris"),
    BG("Latar"),
    CAMERA("Kamera"),
    FX("Efek"),
    STICKER("Stiker"),
    DIALOG("Dialog"),
    AUDIO("Audio"),
}

enum class AudioLibraryKind {
    SFX,
    BGM,
}

@JsonClass(generateAdapter = true)
data class SavedAudioItem(
    val id: String = UUID.randomUUID().toString(),
    val kind: AudioLibraryKind = AudioLibraryKind.SFX,
    val name: String,
    val path: String,
    val durationMs: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
)

enum class SfxPreset(val label: String, val tag: String) {
    CUSTOM("File", "sfx_custom"),
}

enum class BgmPreset(val label: String, val mood: String) {
    NONE("Tanpa Musik", "Sunyi"),
    CUSTOM("File Musik", "MP3 / WAV / M4A"),
}

@JsonClass(generateAdapter = true)
data class SfxEvent(
    val id: String = UUID.randomUUID().toString(),
    val preset: SfxPreset = SfxPreset.CUSTOM,
    val label: String = preset.label,
    val timeMs: Long = 0L,
    val customPath: String? = null,
    val volume: Float = 1.0f,
)

@JsonClass(generateAdapter = true)
data class Vec2(val x: Float = 0f, val y: Float = 0f)

@JsonClass(generateAdapter = true)
data class RigPose(
    val lean: Float = 0f,
    val squash: Float = 0f,
    val bodyX: Float = 0f,
    val bodyY: Float = 0f,
    val armL: Vec2 = Vec2(168f, 294f),
    val armR: Vec2 = Vec2(484f, 256f),
    val legL: Vec2 = Vec2(274f, 550f),
    val legR: Vec2 = Vec2(340f, 532f),
)

@JsonClass(generateAdapter = true)
data class CharacterState(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Budi",
    val bodyColorHex: Long = 0xFFFFFE22,
    val lineColorHex: Long = 0xFF1A1A1A,
    val view: RigView = RigView.THREE_QUARTER_RIGHT,
    val bodyStyle: BodyStyle = BodyStyle.CLASSIC,
    val anim: AnimPreset = AnimPreset.IDLE,
    val brow: BrowMode = BrowMode.NORMAL,
    val mouth: MouthShape = MouthShape.IDLE,
    val pupilX: Float = 0f,
    val pupilY: Float = 0f,
    val pupilScale: Float = 1f,
    val eyeScaleY: Float = 1f,
    val accessory: AccessoryType = AccessoryType.NONE,
    val extraAccessories: List<AccessoryType> = emptyList(),
    val handProp: HandPropType = HandPropType.NONE,
    val propOnLeftHand: Boolean = false,
    val posX: Float = 0.5f,       // normalized 0..1 of stage width
    val posY: Float = 0.62f,      // normalized 0..1 of stage height (feet anchor)
    val scale: Float = 1.0f,
    val outlineEnabled: Boolean = true,
    val outlineWidth: Float = 6.5f,
    val withFeet: Boolean = false,
    val showShadow: Boolean = true,
    val roughness: Float = 3.2f,
    val lineBoil: Boolean = true,
    val lipSyncEnabled: Boolean = true,
    val animSpeed: Float = 1.0f,
    val headVfx: List<ComicVfx> = emptyList(),
    val pose: RigPose = RigPose(),
) {
    val activeAccessories: List<AccessoryType>
        get() = buildList {
            if (accessory != AccessoryType.NONE) add(accessory)
            extraAccessories.forEach { if (it != AccessoryType.NONE && !contains(it)) add(it) }
        }

    fun hasAccessory(acc: AccessoryType): Boolean =
        if (acc == AccessoryType.NONE) activeAccessories.isEmpty()
        else accessory == acc || extraAccessories.contains(acc)
}

enum class KeyframeEasing(val label: String) {
    EASE_IN_OUT("Halus"),
    EASE_IN("Cepat"),
    EASE_OUT("Lambat"),
    OVERSHOOT("Pegas"),
    BOUNCE("Mantul"),
    LINEAR("Lurus"),
    SNAP("Patah"),
}

@JsonClass(generateAdapter = true)
data class TimelineCue(
    val id: String = UUID.randomUUID().toString(),
    val timeMs: Long = 0L,
    val characterId: String? = null,
    val anim: AnimPreset? = null,
    val brow: BrowMode? = null,
    val mouth: MouthShape? = null,
    val camera: CameraPreset? = null,
    val vfx: List<ComicVfx>? = null,
    val caption: String? = null,
    // Full Alight Motion-style transform, camera & manual rig pose keyframe fields
    val posX: Float? = null,
    val posY: Float? = null,
    val scale: Float? = null,
    val pose: RigPose? = null,
    val camZoom: Float? = null,
    val camX: Float? = null,
    val camY: Float? = null,
    val camTilt: Float? = null,
    val eyeScaleY: Float? = null,
    val pupilX: Float? = null,
    val pupilY: Float? = null,
    val easing: KeyframeEasing = KeyframeEasing.EASE_IN_OUT,
)

enum class SceneTransition(val label: String) {
    NONE("Cut"),
    FADE("Fade"),
    FLASH("Flash"),
    SLIDE_LEFT("Geser"),
    WIPE("Wipe"),
    IRIS("Iris"),
}

data class SceneGroupSummary(
    val id: String,
    val name: String,
    val firstShotIndex: Int,
    val shotCount: Int,
    val totalDurationMs: Long,
    val transitionIn: SceneTransition = SceneTransition.NONE,
    val transitionDurationMs: Long = 450L,
)

enum class CaptionAnim(val label: String) {
    STATIC("Diam"),
    POP_IN("Pop-In"),
    TYPEWRITER("Ketik"),
    BOUNCE("Mantul"),
}

enum class CaptionShape(val label: String) {
    COMIC_BUBBLE("Balon"),
    SUBTITLE("Subtitle"),
    PILL("Label"),
}

enum class CaptionFont(val label: String) {
    SPACE("Tegas"),
    JAKARTA("Halus"),
    MONO("Ketik"),
    SERIF("Klasik"),
}

@JsonClass(generateAdapter = true)
data class CaptionStyle(
    val anim: CaptionAnim = CaptionAnim.POP_IN,
    val shape: CaptionShape = CaptionShape.COMIC_BUBBLE,
    val font: CaptionFont = CaptionFont.SPACE,
    val textColorHex: Long = 0xFF1A1A1A,
    val bgColorHex: Long = 0xFFFFFFFF,
    val posX: Float = 0.5f,
    val posY: Float = 0.87f,
    val scale: Float = 1.0f,
    val showTail: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class SceneState(
    val id: String = UUID.randomUUID().toString(),
    val sceneGroupId: String = "group_1",
    val sceneGroupName: String = "Scene 1",
    val title: String = "Shot 1",
    val durationMs: Long = 5000L,
    val background: BackgroundPreset = BackgroundPreset.WARUNG,
    val customBgUri: String? = null,
    val camera: CameraPreset = CameraPreset.NORMAL,
    val camZoom: Float = 1.0f,
    val camX: Float = 0.0f,
    val camY: Float = 0.0f,
    val camTilt: Float = 0.0f,
    val activeVfx: List<ComicVfx> = emptyList(),
    val caption: String = "",
    val captionStyle: CaptionStyle = CaptionStyle(),
    val characters: List<CharacterState> = listOf(CharacterState()),
    val stickers: List<StickerOverlay> = emptyList(),
    val cues: List<TimelineCue> = emptyList(),
    val audioPath: String? = null,
    val audioName: String? = null,
    val audioDurationMs: Long = 0L,
    val animSpeed: Float = 1.0f,
    val lipSensitivity: Float = 1.2f,
    val headNodOnTalk: Boolean = true,
    val sfxEvents: List<SfxEvent> = emptyList(),
    val voiceVolume: Float = 1.0f,
    val sfxVolume: Float = 0.85f,
    val transitionIn: SceneTransition = SceneTransition.NONE,
    val transitionDurationMs: Long = 450L,
) {
    val isCameraDefault: Boolean
        get() = kotlin.math.abs(camZoom - 1.0f) < 0.02f &&
            kotlin.math.abs(camX) < 0.01f &&
            kotlin.math.abs(camY) < 0.01f &&
            kotlin.math.abs(camTilt) < 0.5f
}

@JsonClass(generateAdapter = true)
data class ProjectData(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Episode Baru",
    val aspectMode: AspectMode = AspectMode.PORTRAIT_9_16,
    val scenes: List<SceneState> = listOf(SceneState()),
    val updatedAt: Long = System.currentTimeMillis(),
    val bgmPreset: BgmPreset = BgmPreset.NONE,
    val bgmPath: String? = null,
    val bgmName: String? = null,
    val bgmVolume: Float = 0.45f,
    val bgmAutoDuck: Boolean = true,
)

@JsonClass(generateAdapter = true)
data class CustomCharacterTemplate(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Karakter Kustom",
    val character: CharacterState = CharacterState(name = "Karakter Kustom"),
    val createdAt: Long = System.currentTimeMillis(),
)

fun createStarterProject(): ProjectData {
    val budi = CharacterState(
        id = "char_budi",
        name = "Budi",
        bodyColorHex = 0xFFFFFE22,
        view = RigView.THREE_QUARTER_RIGHT,
        anim = AnimPreset.TALK,
        accessory = AccessoryType.CAP,
        handProp = HandPropType.COFFEE,
        posX = 0.30f,
        posY = 0.85f,
        scale = 0.92f,
        lipSyncEnabled = true,
        pose = RigPose(
            armL = Vec2(168f, 294f),
            armR = Vec2(484f, 256f),
            legL = Vec2(274f, 550f),
            legR = Vec2(340f, 532f),
        ),
    )
    val asep = CharacterState(
        id = "char_asep",
        name = "Asep",
        bodyColorHex = 0xFF38BDF8,
        view = RigView.THREE_QUARTER_LEFT,
        anim = AnimPreset.IDLE,
        accessory = AccessoryType.GLASSES,
        handProp = HandPropType.PHONE,
        posX = 0.72f,
        posY = 0.85f,
        scale = 0.90f,
        lipSyncEnabled = false,
        pose = RigPose(
            armL = Vec2(168f, 294f),
            armR = Vec2(484f, 256f),
            legL = Vec2(274f, 550f),
            legR = Vec2(340f, 532f),
        ),
    )
    val s1Shot1 = SceneState(
        id = "s1_shot_1",
        sceneGroupId = "group_warung",
        sceneGroupName = "Di Warung",
        title = "Wide Warung",
        durationMs = 2200L,
        background = BackgroundPreset.WARUNG,
        camera = CameraPreset.NORMAL,
        camZoom = 1.0f,
        camX = 0.0f,
        camY = 0.0f,
        camTilt = 0.0f,
        caption = "Bro, kok saldo gue tinggal goceng ya?",
        characters = listOf(budi, asep),
    )
    val s1Shot2 = SceneState(
        id = "s1_shot_2",
        sceneGroupId = "group_warung",
        sceneGroupName = "Di Warung",
        title = "Close Budi",
        durationMs = 1800L,
        background = BackgroundPreset.WARUNG,
        camera = CameraPreset.CLOSE_LEFT,
        camZoom = 1.78f,
        camX = -0.19f,
        camY = -0.16f,
        camTilt = -2.0f,
        caption = "Padahal baru gajian kemarin...",
        characters = listOf(
            budi.copy(
                anim = AnimPreset.SAD,
                brow = BrowMode.SAD,
                handProp = HandPropType.COFFEE,
            ),
            asep.copy(anim = AnimPreset.IDLE),
        ),
        stickers = listOf(
            StickerOverlay(id = "stk_s1_2", type = StickerType.SWEAT, posX = 0.40f, posY = 0.32f, scale = 0.95f),
        ),
    )
    val s1Shot3 = SceneState(
        id = "s1_shot_3",
        sceneGroupId = "group_warung",
        sceneGroupName = "Di Warung",
        title = "Close Asep",
        durationMs = 2000L,
        background = BackgroundPreset.WARUNG,
        camera = CameraPreset.CLOSE_RIGHT,
        camZoom = 1.80f,
        camX = 0.20f,
        camY = -0.16f,
        camTilt = 2.5f,
        caption = "Ya lo kan tiap hari beli es kopi susu...",
        characters = listOf(
            budi.copy(anim = AnimPreset.IDLE, lipSyncEnabled = false),
            asep.copy(
                anim = AnimPreset.THINK,
                brow = BrowMode.SUSPECT,
                lipSyncEnabled = true,
            ),
        ),
        stickers = listOf(
            StickerOverlay(id = "stk_s1_3", type = StickerType.QUESTION, posX = 0.80f, posY = 0.25f, scale = 1.0f),
        ),
    )
    val s2Shot1 = SceneState(
        id = "s2_shot_1",
        sceneGroupId = "group_punchline",
        sceneGroupName = "Punchline!",
        title = "Budi Ngegas",
        durationMs = 1900L,
        background = BackgroundPreset.PINK,
        camera = CameraPreset.DRAMATIC,
        camZoom = 1.85f,
        camX = 0.0f,
        camY = -0.18f,
        camTilt = -4.5f,
        activeVfx = listOf(ComicVfx.SPEEDLINES, ComicVfx.SHAKE),
        transitionIn = SceneTransition.FLASH,
        transitionDurationMs = 400L,
        caption = "HEH! ITU KEBUTUHAN POKOK!!",
        characters = listOf(
            budi.copy(
                posX = 0.50f,
                posY = 0.90f,
                scale = 1.08f,
                anim = AnimPreset.ANGRY,
                brow = BrowMode.ANGRY,
                mouth = MouthShape.SCREAM,
                handProp = HandPropType.NONE,
                lipSyncEnabled = true,
            ),
        ),
        stickers = listOf(
            StickerOverlay(id = "stk_s2_1", type = StickerType.ANGER_VEIN, posX = 0.41f, posY = 0.26f, scale = 1.05f),
            StickerOverlay(id = "stk_s2_1b", type = StickerType.EXCL_QUEST, posX = 0.67f, posY = 0.22f, scale = 1.0f, rotation = 10f),
        ),
    )
    val s2Shot2 = SceneState(
        id = "s2_shot_2",
        sceneGroupId = "group_punchline",
        sceneGroupName = "Punchline!",
        title = "Asep Hening",
        durationMs = 1600L,
        background = BackgroundPreset.WARUNG,
        camera = CameraPreset.CLOSE_RIGHT,
        camZoom = 1.90f,
        camX = 0.22f,
        camY = -0.18f,
        camTilt = 0f,
        activeVfx = listOf(ComicVfx.AWKWARD),
        caption = "...",
        characters = listOf(
            asep.copy(
                posX = 0.72f,
                posY = 0.85f,
                anim = AnimPreset.NONE,
                brow = BrowMode.SUSPECT,
                mouth = MouthShape.IDLE,
                pupilX = 4f,
                lipSyncEnabled = false,
            ),
        ),
        stickers = listOf(
            StickerOverlay(id = "stk_s2_2", type = StickerType.SWEAT, posX = 0.81f, posY = 0.30f, scale = 0.95f),
        ),
    )
    return ProjectData(
        id = "proj_starter_v3",
        name = "Nongkrong Warung",
        aspectMode = AspectMode.PORTRAIT_9_16,
        scenes = listOf(s1Shot1, s1Shot2, s1Shot3, s2Shot1, s2Shot2),
    )
}
