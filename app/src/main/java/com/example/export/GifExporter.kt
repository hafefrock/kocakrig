package com.example.export

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.audio.AudioEngine
import com.example.model.AnimPreset
import com.example.model.BackgroundPreset
import com.example.model.MouthShape
import com.example.model.ProjectData
import com.example.model.SceneState
import com.example.model.SceneTransition
import com.example.rig.CaptionTypefaceLoader
import com.example.rig.CharacterCanvasRenderer
import com.example.rig.KeyframeEvaluator
import com.example.rig.RigAnimator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.sin

/** Ekspor animasi GIF (tanpa suara): sisi pendek 360 px, 10 FPS. */
object GifExporter {
    private const val SHORT_EDGE = 360
    private const val FRAME_MS = 100L

    suspend fun exportProjectGif(
        context: Context,
        project: ProjectData,
        onProgress: (Float) -> Unit,
    ): Result<ExportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeName = project.name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "kocakrig" }
            val fileName = "${safeName}_${System.currentTimeMillis()}.gif"
            val outFile = File(exportDir, fileName)

            val ratio = project.aspectMode.widthRatio / project.aspectMode.heightRatio
            val width = if (ratio >= 1f) (SHORT_EDGE * ratio).toInt() else SHORT_EDGE
            val height = if (ratio >= 1f) SHORT_EDGE else (SHORT_EDGE / ratio).toInt()

            val audioEngine = AudioEngine(context)
            val titleTypeface = runCatching { ResourcesCompat.getFont(context, R.font.space_grotesk) }.getOrNull()
            val captionFonts = CaptionTypefaceLoader.loadAll(context)
            val bgBitmaps = project.scenes.associate { it.id to loadBg(context, it) }

            val totalDurationMs = project.scenes.sumOf { it.durationMs.coerceAtLeast(1000L) }
            val totalFrames = (totalDurationMs / FRAME_MS).toInt().coerceAtLeast(1)

            val frame = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(frame)
            val pixels = IntArray(width * height)
            var done = 0

            outFile.outputStream().buffered().use { out ->
                val gif = GifEncoder(out, width, height)
                for ((sceneIdx, scene) in project.scenes.withIndex()) {
                    val sceneDurMs = scene.durationMs.coerceAtLeast(1000L)
                    val envelope = scene.audioPath?.let { audioEngine.analyzeAudioFile(it) }

                    val prevRaw = project.scenes.getOrNull(sceneIdx - 1)
                    val newGroup = prevRaw != null && prevRaw.sceneGroupId != scene.sceneGroupId
                    val transition = if (newGroup) scene.transitionIn else SceneTransition.NONE
                    val transMs = scene.transitionDurationMs.coerceIn(150L, 1200L)
                    val prevEndMs = prevRaw?.durationMs?.coerceAtLeast(1000L) ?: 0L
                    val prevScene = if (transition != SceneTransition.NONE && prevRaw != null) {
                        KeyframeEvaluator.evaluateSceneAtTime(prevRaw, prevEndMs)
                    } else {
                        null
                    }

                    var localMs = 0L
                    while (localMs < sceneDurMs) {
                        ensureActive()
                        val timeSec = localMs / 1000f
                        val effective = KeyframeEvaluator.evaluateSceneAtTime(scene, localMs)

                        var mouth: MouthShape? = null
                        var nodY = 0f
                        if (envelope != null && envelope.rms.isNotEmpty()) {
                            val idx = ((localMs * 20L) / 1000L).toInt().coerceIn(0, envelope.rms.lastIndex)
                            val vol = (envelope.rms[idx] * scene.lipSensitivity).coerceIn(0f, 1f)
                            val anim = effective.characters.firstOrNull { it.lipSyncEnabled }?.anim
                                ?: effective.characters.firstOrNull()?.anim ?: AnimPreset.IDLE
                            mouth = com.example.rig.TextLipSync.refine(
                                RigAnimator.solveLipSyncMouth(vol, envelope.zcr[idx], anim),
                                scene.caption, envelope.rms, idx, scene.lipSensitivity, envelope.vowels,
                            )
                            nodY = if (scene.headNodOnTalk) vol * 6f * sin(timeSec * 9f) else 0f
                        }

                        val progress = if (transition != SceneTransition.NONE && localMs < transMs) {
                            (localMs.toFloat() / transMs.toFloat()).coerceIn(0f, 1f)
                        } else {
                            1f
                        }

                        frame.eraseColor(android.graphics.Color.BLACK)
                        CharacterCanvasRenderer.renderSceneWithTransition(
                            canvas = canvas,
                            stageW = width.toFloat(),
                            stageH = height.toFloat(),
                            scene = effective,
                            timeSec = timeSec,
                            bgBitmap = bgBitmaps[scene.id],
                            audioMouth = mouth,
                            audioNodY = nodY,
                            selectedCharId = null,
                            showHandles = false,
                            boilSeed = ((localMs / 160L).toInt() % 5) + 1,
                            isExport = true,
                            titleTypeface = titleTypeface,
                            transition = transition,
                            transitionProgress = progress,
                            prevScene = prevScene,
                            prevBgBitmap = prevRaw?.let { bgBitmaps[it.id] },
                            prevTimeSec = prevEndMs / 1000f,
                            captionFonts = captionFonts,
                            selectedCaption = false,
                            captionTimeSec = timeSec,
                            isPreviewingCaption = true,
                        )
                        frame.getPixels(pixels, 0, width, 0, 0, width, height)
                        gif.addFrame(pixels, (FRAME_MS / 10L).toInt())

                        localMs += FRAME_MS
                        done++
                        onProgress((done.toFloat() / totalFrames).coerceIn(0f, 0.98f))
                    }
                }
                gif.finish()
            }
            frame.recycle()
            bgBitmaps.values.forEach { it?.recycle() }

            val warnings = mutableListOf<String>()
            // Latar "Green Scr" di semua shot: hasilkan GIF transparan
            if (project.scenes.all { it.background == BackgroundPreset.CHECKER } &&
                !FfmpegPost.transparentGif(outFile)
            ) {
                warnings += "GIF transparan tidak tersedia di perangkat ini; latar hijau dipertahankan."
            }
            val galleryUri = saveToPictures(context, outFile, fileName)
            if (galleryUri == null) {
                warnings += if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q) {
                    "Android 7–9 belum otomatis menyalin GIF ke Galeri; gunakan tombol Bagikan."
                } else {
                    "GIF belum tersalin ke Galeri; gunakan tombol Bagikan."
                }
            }
            onProgress(1f)
            ExportResult(
                cacheFile = outFile,
                galleryUri = galleryUri,
                durationMs = totalDurationMs,
                warning = warnings.joinToString(" ").ifBlank { null },
            )
        }
    }

    private fun loadBg(context: Context, scene: SceneState): Bitmap? {
        val resId = CharacterCanvasRenderer.getBackgroundResId(scene.background)
        if (resId != null) {
            return runCatching { BitmapFactory.decodeResource(context.resources, resId) }.getOrNull()
        }
        val custom = scene.customBgUri
        if (scene.background != BackgroundPreset.GALLERY || custom.isNullOrBlank()) return null
        return runCatching {
            val file = File(custom)
            if (file.exists()) {
                BitmapFactory.decodeFile(file.absolutePath)
            } else {
                context.contentResolver.openInputStream(Uri.parse(custom))?.use { BitmapFactory.decodeStream(it) }
            }
        }.getOrNull()
    }

    private fun saveToPictures(context: Context, source: File, displayName: String): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/gif")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/KocakRig")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            context.contentResolver.openOutputStream(uri)?.use { out ->
                source.inputStream().use { it.copyTo(out) }
            }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            context.contentResolver.update(uri, values, null, null)
            uri
        }.getOrNull()
    }
}
