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
    ROUND("Bulat"),
    TALL("Tinggi"),
    SHORT("Cebol"),
    BOXHEAD("Kotak"),
    SPIKY("Jambul"),
    CURLY("Kribo"),
    BOB("Poni"),
    BUN("Sanggul"),
    BALD_TUFT("Botak"),
    CAT("Kucing"),
    BUNNY("Kelinci"),
    BEAR("Beruang"),
    FROG("Katak"),
    CHICKEN("Ayam"),
    EGG("Telur"),
    POTATO("Kentang"),
    TOFU("Tahu"),
    MUSHROOM("Jamur"),
    APPLE("Apel"),
    GHOST("Hantu"),
    POCONG("Pocong"),
    DEVIL("Iblis"),
    ANGEL("Malaikat"),
    ROBOT("Robot"),
    TVHEAD("TV"),
    CACTUS("Kaktus"),
    STAR("Bintang"),
    CLOUD("Awan");

    companion object {
        /** Pilihan bentuk dasar di UI. Bentuk lain tersedia sebagai tokoh bawaan di Karakter Kustom. */
        val selectable: List<BodyStyle> get() = listOf(CLASSIC)
    }
}

enum class AnimPreset(val label: String, val badge: String) {
    NONE("Manual", "MAN"),
    IDLE("Napas", "ZZZ"),
    TALK("Ngobrol", "BLB"),
    WAVE("Melambai", "HAI"),
    WALK("Jalan", "JLN"),
    RUN("Lari Panik", "LAR"),
    JUMP("Lompat", "HOP"),
    SNEAK("Mengendap", "ENP"),
    STOMP("Hentak", "HTK"),
    CLAP("Tepuk", "TPK"),
    NOD("Angguk", "AGK"),
    POINT("Tunjuk", "TNJ"),
    ANGRY("Ngegas", "GAS"),
    SHOCK("Kaget", "SYK"),
    SAD("Sedih", "SDH"),
    THINK("Mikir", "MKR"),
    LAUGH("Ngakak", "WKW"),
    DANCE("Joget", "JGT"),
    DIZZY("Pusing", "PSY"),
    CRY("Nangis", "NNG"),
    SHY("Malu", "MLU"),
    SHIVER("Gemetar", "GMT"),
    FACEPALM("Tepok Jidat", "FPJ"),
    SHRUG("Bodo Amat", "BDO"),
    SLEEPY("Ngantuk", "NTK"),
    DAB("Dab", "DAB"),
    FLEX("Pamer Otot", "FLX"),
    BOW("Hormat", "HRM"),
    PANIC("Panik", "PNK"),
    SLIP("Kepeleset", "KPL"),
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
    I("I"),
    U("U"),
    FV("F/V"),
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
    GLOW("Glow GPU", false, VfxCategory.FILTER),
    SOFT_SHADOW("Bayangan", false, VfxCategory.FILTER),
    MOTION_BLUR("Blur Gerak", false, VfxCategory.FILTER),
    LIGHT_2D("Cahaya 2D", false, VfxCategory.FILTER),
    MESH_WARP("Lentur Mesh", false, VfxCategory.FILTER),
    CAPE("Jubah Fisika", false, VfxCategory.FILTER),
    HEAD_PHYSICS("Topi Goyang", false, VfxCategory.FILTER),
    ROPE("Tali Fisika", false, VfxCategory.FILTER),
    PHYSICS_DROP("Benda Jatuh", false, VfxCategory.ACTION),
    GPU_RAIN("Hujan GPU", false, VfxCategory.WEATHER),
    GPU_SMOKE("Asap GPU", false, VfxCategory.WEATHER),
    GPU_FIRE("Api GPU", false, VfxCategory.WEATHER),
    GPU_DUST("Debu GPU", false, VfxCategory.WEATHER),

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

enum class PropCategory(val label: String) {
    ALL("Semua"),
    HOME("Rumah"),
    WARUNG("Warung"),
    OUTDOOR("Luar"),
    GALLERY("Galeri"),
}

enum class StagePropType(
    val label: String,
    val category: PropCategory,
    val defaultBehind: Boolean = false,
) {
    // Rumah & Furnitur
    TABLE("Meja", PropCategory.HOME, defaultBehind = false),
    CHAIR("Kursi", PropCategory.HOME, defaultBehind = true),
    PLASTIC_CHAIR("Bangku", PropCategory.HOME, defaultBehind = true),
    BED("Kasur", PropCategory.HOME, defaultBehind = true),
    DOOR("Pintu", PropCategory.HOME, defaultBehind = true),
    TV("TV Tabung", PropCategory.HOME, defaultBehind = false),

    // Warung & Barang
    BAKSO_BOWL("Bakso", PropCategory.WARUNG, defaultBehind = false),
    COFFEE_CUP("Kopi", PropCategory.WARUNG, defaultBehind = false),
    GALLON("Galon", PropCategory.WARUNG, defaultBehind = false),
    BUCKET("Ember", PropCategory.WARUNG, defaultBehind = false),
    TRASH_BIN("Sampah", PropCategory.WARUNG, defaultBehind = false),
    BOX("Kardus", PropCategory.WARUNG, defaultBehind = false),

    // Outdoor & Kendaraan
    SCOOTER("Motor", PropCategory.OUTDOOR, defaultBehind = false),
    BIKE("Sepeda", PropCategory.OUTDOOR, defaultBehind = false),
    TREE("Pohon", PropCategory.OUTDOOR, defaultBehind = true),
    LAMP_POST("Lampu", PropCategory.OUTDOOR, defaultBehind = true),

    // Custom Gallery Image
    CUSTOM_IMAGE("Foto", PropCategory.GALLERY, defaultBehind = false),
}

@JsonClass(generateAdapter = true)
data class StagePropItem(
    val id: String = UUID.randomUUID().toString(),
    val type: StagePropType = StagePropType.TABLE,
    val label: String = type.label,
    val posX: Float = 0.5f,
    val posY: Float = 0.68f,
    val scale: Float = 1.0f,
    val rotation: Float = 0f,
    val flipX: Boolean = false,
    val behindCharacters: Boolean = false,
    val opacity: Float = 1.0f,
    val customImagePath: String? = null,
)

@JsonClass(generateAdapter = true)
data class SavedPropItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val path: String,
    val createdAt: Long = System.currentTimeMillis(),
)

/** Pose sendi + ekspresi favorit yang bisa dipakai ulang di semua proyek. */
@JsonClass(generateAdapter = true)
data class SavedPose(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val pose: RigPose,
    val view: RigView = RigView.THREE_QUARTER_RIGHT,
    val bodyStyle: BodyStyle = BodyStyle.CLASSIC,
    val brow: BrowMode = BrowMode.NORMAL,
    val mouth: MouthShape = MouthShape.IDLE,
    val eyeScaleY: Float = 1f,
    val pupilX: Float = 0f,
    val pupilY: Float = 0f,
    val createdAt: Long = System.currentTimeMillis(),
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
    FHD_HEVC("1080p HEVC", 1080, 4_500_000),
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
    PROPS("Properti"),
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
    val name: String = "Tokoh 1",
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
    val meshStrength: Float = 1f,
    val withFeet: Boolean = false,
    val showShadow: Boolean = true,
    val roughness: Float = 3.2f,
    val lineBoil: Boolean = true,
    val lipSyncEnabled: Boolean = true,
    val animSpeed: Float = 1.0f,
    val headVfx: List<ComicVfx> = emptyList(),
    val pose: RigPose = RigPose(),
    val morph: BodyMorph = BodyMorph(),
    /** Hanya saat diputar (tidak disimpan): animasi berikutnya dan bobot perpindahannya. */
    @Transient val blendTo: AnimPreset? = null,
    @Transient val blendT: Float = 0f,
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
    GLITCH("Glitch"),
    WARP("Warp"),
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

/** Satu coretan bebas. Titik dinormalisasi 0..1 terhadap panggung; width = fraksi sisi terpendek. */
@JsonClass(generateAdapter = true)
data class DrawStroke(
    val id: String = UUID.randomUUID().toString(),
    val points: List<Vec2> = emptyList(),
    val colorHex: Long = 0xFF1A1A1A,
    val width: Float = 0.016f,
    val brush: String = "line",
    val layer: Int = 0,
    /** Alpha lock: hanya mewarnai piksel yang sudah terisi di lapisannya. */
    val lock: Boolean = false,
    /** Khusus brush "image": berkas gambar selebar kertas. */
    val image: String = "",
    /** Khusus brush "fill": jumlah titik tiap cincin kontur di dalam points. */
    val rings: List<Int> = emptyList(),
)

/** Lapisan gambar. blend = "normal", "multiply", "overlay", atau "screen". */
@JsonClass(generateAdapter = true)
data class DrawLayer(
    val id: Int = 0,
    val blend: String = "normal",
    /** Clipping mask ke lapisan non-klip terdekat di bawahnya. */
    val clip: Boolean = false,
    val hidden: Boolean = false,
)

data class BrushSettings(
    val colorHex: Long = 0xFF1A1A1A,
    val width: Float = 0.016f,
    val eraser: Boolean = false,
    val stabilizer: Float = 0f,
    val frontBuffer: Boolean = false,
    val brush: String = "line",
    val layer: Int = 0,
    val alphaLock: Boolean = false,
    /** Alat ember: ketuk untuk mengisi area. */
    val fill: Boolean = false,
    /** Alat dorong (warp) untuk garis dan isian. */
    val push: Boolean = false,
)

/** One voice dialog clip assigned to a specific character (or all lip-sync characters when characterId is null). */
@JsonClass(generateAdapter = true)
data class VoiceClip(
    val id: String = UUID.randomUUID().toString(),
    val characterId: String? = null,
    val path: String = "",
    val name: String = "Dialog",
    val startMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Float = 1.0f,
)

const val LEGACY_VOICE_CLIP_PREFIX = "legacy_"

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
    val camShake: Boolean = false,
    val camPunch: Boolean = false,
    val camBlur: Boolean = false,
    val camFollowId: String? = null,
    val activeVfx: List<ComicVfx> = emptyList(),
    val caption: String = "",
    @Transient val captionStartSec: Float = 0f,
    val captionStyle: CaptionStyle = CaptionStyle(),
    val characters: List<CharacterState> = listOf(CharacterState()),
    val props: List<StagePropItem> = emptyList(),
    val stickers: List<StickerOverlay> = emptyList(),
    val strokes: List<DrawStroke> = emptyList(),
    /** Urut dari bawah ke atas; kosong berarti satu lapisan biasa. */
    val layers: List<DrawLayer> = emptyList(),
    val cues: List<TimelineCue> = emptyList(),
    val audioPath: String? = null,
    val audioName: String? = null,
    val audioDurationMs: Long = 0L,
    val voiceClips: List<VoiceClip> = emptyList(),
    val animSpeed: Float = 1.0f,
    val lipSensitivity: Float = 1.2f,
    val headNodOnTalk: Boolean = true,
    val sfxEvents: List<SfxEvent> = emptyList(),
    val voiceVolume: Float = 1.0f,
    val sfxVolume: Float = 0.85f,
    val transitionIn: SceneTransition = SceneTransition.NONE,
    val transitionDurationMs: Long = 450L,
) {
    val drawLayers: List<DrawLayer>
        get() = layers.ifEmpty { listOf(DrawLayer()) }

    /** Lapisan yang dipakai kuas; jatuh ke lapisan teratas kalau pilihan tidak ada di shot ini. */
    fun activeLayer(selected: Int): DrawLayer =
        drawLayers.firstOrNull { it.id == selected } ?: drawLayers.last()

    /** True if this shot has at least one per-character voice clip or a legacy single-shot audio file. */
    val hasAnyVoiceAudio: Boolean
        get() = voiceClips.any { it.path.isNotBlank() } || !audioPath.isNullOrBlank()

    /**
     * Unified voice clips for playback, timeline rendering, lip-sync, and export.
     * Falls back seamlessly to a single synthetic clip when opening older projects that only set [audioPath].
     */
    fun effectiveVoiceClips(): List<VoiceClip> {
        val valid = voiceClips.filter { it.path.isNotBlank() }
        if (valid.isNotEmpty()) return valid
        val legacyPath = audioPath?.takeIf { it.isNotBlank() } ?: return emptyList()
        val singleSpeakerId = characters.singleOrNull { it.lipSyncEnabled }?.id
        return listOf(
            VoiceClip(
                id = "$LEGACY_VOICE_CLIP_PREFIX$id",
                characterId = singleSpeakerId,
                path = legacyPath,
                name = audioName?.takeIf { it.isNotBlank() } ?: "Dialog",
                startMs = 0L,
                durationMs = audioDurationMs.coerceAtLeast(1000L),
                volume = 1.0f,
            ),
        )
    }

    /** Promotes any legacy [audioPath] into [voiceClips] before mutating per-character clips. */
    fun materializeVoiceClips(): SceneState {
        if (voiceClips.isNotEmpty() || audioPath.isNullOrBlank()) return this
        val legacy = effectiveVoiceClips().map {
            it.copy(id = UUID.randomUUID().toString())
        }
        return copy(
            voiceClips = legacy,
            audioPath = null,
            audioName = null,
            audioDurationMs = 0L,
        )
    }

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

fun createBlankProject(
    id: String = UUID.randomUUID().toString(),
    name: String = "Proyek Baru",
    aspectMode: AspectMode = AspectMode.PORTRAIT_9_16,
): ProjectData = ProjectData(
    id = id,
    name = name,
    aspectMode = aspectMode,
    updatedAt = System.currentTimeMillis(),
    scenes = listOf(
        SceneState(
            id = UUID.randomUUID().toString(),
            sceneGroupId = "group_1",
            sceneGroupName = "Scene 1",
            title = "Shot 1",
            durationMs = 5000L,
            background = BackgroundPreset.WHITE,
            characters = emptyList(),
            props = emptyList(),
            stickers = emptyList(),
            caption = "",
        ),
    ),
)
