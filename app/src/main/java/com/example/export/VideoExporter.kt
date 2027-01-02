package com.example.export

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.audio.AudioEnvelope
import com.example.model.AspectMode
import com.example.model.BackgroundPreset
import com.example.model.BgmPreset
import com.example.model.ExportFps
import com.example.model.ExportResolution
import com.example.model.MouthShape
import com.example.model.ProjectData
import com.example.model.SceneState
import com.example.model.SceneTransition
import com.example.model.SfxPreset
import com.example.rig.CaptionTypefaceLoader
import com.example.rig.CharacterCanvasRenderer
import com.example.rig.RigAnimator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min

data class ExportResult(
    val cacheFile: File,
    val galleryUri: Uri?,
    val durationMs: Long,
    val warning: String? = null,
)

object VideoExporter {

    suspend fun exportProjectMp4(
        context: Context,
        project: ProjectData,
        audioEnvelopes: Map<String, AudioEnvelope>,
        resolution: ExportResolution = ExportResolution.HD_720P,
        fpsOption: ExportFps = ExportFps.FPS_24,
        onProgress: (Float) -> Unit,
    ): Result<ExportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeName = project.name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "kocakrig" }
            val outFile = File(exportDir, "${safeName}_${System.currentTimeMillis()}.mp4")

            val (width, height) = project.aspectMode.exportDimensions(resolution)
            val fps = fpsOption.fps
            val bitrate = (resolution.baseBitrate * fpsOption.bitrateMultiplier).toInt()

            val totalDurationMs = project.scenes.sumOf { it.durationMs.coerceAtLeast(1000L) }
            val totalFrames = ((totalDurationMs * fps) / 1000L).toInt().coerceAtLeast(1)

            // Preload background bitmaps per scene
            val bgBitmaps = mutableMapOf<String, Bitmap?>()
            for (scene in project.scenes) {
                bgBitmaps[scene.id] = loadSceneBgBitmap(context, scene)
            }
            val titleTypeface: Typeface? = runCatching {
                ResourcesCompat.getFont(context, R.font.space_grotesk)
            }.getOrNull()
            val captionFonts = CaptionTypefaceLoader.loadAll(context)

            // Configure H.264 encoder with Surface input
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val inputSurface = encoder.createInputSurface()
            encoder.start()

            // Pre-encode mixed dialog + SFX + looping BGM audio track to AAC packets
            val encodedAudio = encodeProjectAudioTrack(context, project)

            val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var videoTrackIndex = -1
            var audioTrackIndex = -1
            var muxerStarted = false
            val bufferInfo = MediaCodec.BufferInfo()

            fun drainEncoder(endOfStream: Boolean) {
                if (endOfStream) encoder.signalEndOfInputStream()
                while (true) {
                    val outIdx = encoder.dequeueOutputBuffer(bufferInfo, if (endOfStream) 10_000 else 0)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream) break
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (!muxerStarted) {
                                videoTrackIndex = muxer.addTrack(encoder.outputFormat)
                                if (encodedAudio != null) {
                                    audioTrackIndex = muxer.addTrack(encodedAudio.format)
                                }
                                muxer.start()
                                muxerStarted = true
                            }
                        }
                        outIdx >= 0 -> {
                            val data = encoder.getOutputBuffer(outIdx)
                            if (data != null && bufferInfo.size > 0 && muxerStarted) {
                                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                                    data.position(bufferInfo.offset)
                                    data.limit(bufferInfo.offset + bufferInfo.size)
                                    muxer.writeSampleData(videoTrackIndex, data, bufferInfo)
                                }
                            }
                            encoder.releaseOutputBuffer(outIdx, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                    }
                }
            }

            try {
                var globalFrame = 0
                for ((sceneIdx, scene) in project.scenes.withIndex()) {
                    val sceneDurMs = scene.durationMs.coerceAtLeast(1000L)
                    val sceneFrames = ((sceneDurMs * fps) / 1000L).toInt().coerceAtLeast(1)
                    val bgBmp = bgBitmaps[scene.id]
                    val exportAudioEngine = if (scene.effectiveVoiceClips().any { it.id !in audioEnvelopes }) {
                        com.example.audio.AudioEngine(context)
                    } else null
                    val sceneEnvelopes = buildMap<String, AudioEnvelope> {
                        putAll(audioEnvelopes)
                        for (clip in scene.effectiveVoiceClips()) {
                            if (clip.id !in this && File(clip.path).exists() && exportAudioEngine != null) {
                                runCatching { exportAudioEngine.analyzeAudioFile(clip.path) }
                                    .getOrNull()?.let { put(clip.id, it) }
                            }
                        }
                    }

                    // Scene-to-Scene transition ONLY when crossing a sceneGroupId boundary
                    val prevSceneRaw = project.scenes.getOrNull(sceneIdx - 1)
                    val isNewSceneGroup = prevSceneRaw != null && prevSceneRaw.sceneGroupId != scene.sceneGroupId
                    val activeTransition = if (isNewSceneGroup) scene.transitionIn else SceneTransition.NONE
                    val transDurMs = scene.transitionDurationMs.coerceIn(150L, 1200L)
                    val prevEffectiveScene = if (activeTransition != SceneTransition.NONE && prevSceneRaw != null) {
                        applyCuesAtTime(prevSceneRaw, prevSceneRaw.durationMs.coerceAtLeast(1000L))
                    } else null
                    val prevBgBmp = if (prevSceneRaw != null) bgBitmaps[prevSceneRaw.id] else null
                    val prevEndSec = prevSceneRaw?.durationMs?.coerceAtLeast(1000L)?.div(1000f) ?: 0f

                    for (f in 0 until sceneFrames) {
                        val localMs = (f * 1000L) / fps
                        val timeSec = localMs / 1000f
                        val boilSeed = ((localMs / 160L).toInt() % 5) + 1

                        // Apply active cues up to localMs
                        val effectiveScene = applyCuesAtTime(scene, localMs)

                        // Per-character audio lip-sync from all VoiceClips active at localMs
                        val lipFrame = com.example.rig.VoiceClipLipSync.evaluateAtTime(
                            scene = scene,
                            effectiveScene = effectiveScene,
                            localMs = localMs,
                            envelopes = sceneEnvelopes,
                        )

                        val transProgress = if (activeTransition != SceneTransition.NONE && localMs < transDurMs) {
                            (localMs.toFloat() / transDurMs.toFloat()).coerceIn(0f, 1f)
                        } else 1f

                        val canvas: Canvas = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            inputSurface.lockHardwareCanvas()
                        } else {
                            inputSurface.lockCanvas(null)
                        }
                        val blurMs = if (effectiveScene.activeVfx.contains(com.example.model.ComicVfx.MOTION_BLUR)) 1000L / fps else 0L
                        try {
                            com.example.rig.MotionBlur.draw(canvas, width.toFloat(), height.toFloat(), localMs, blurMs) { sampleMs ->
                            CharacterCanvasRenderer.renderSceneWithTransition(
                                canvas = canvas,
                                stageW = width.toFloat(),
                                stageH = height.toFloat(),
                                scene = if (sampleMs == localMs) effectiveScene else applyCuesAtTime(scene, sampleMs),
                                timeSec = sampleMs / 1000f,
                                bgBitmap = bgBmp,
                                audioMouth = null,
                                audioNodY = 0f,
                                selectedCharId = null,
                                showHandles = false,
                                boilSeed = boilSeed,
                                isExport = true,
                                titleTypeface = titleTypeface,
                                transition = activeTransition,
                                transitionProgress = transProgress,
                                prevScene = prevEffectiveScene,
                                prevBgBitmap = prevBgBmp,
                                prevTimeSec = prevEndSec,
                                captionFonts = captionFonts,
                                selectedCaption = false,
                                captionTimeSec = timeSec,
                                isPreviewingCaption = true,
                                characterMouths = lipFrame.mouths,
                                characterNodYs = lipFrame.nodYs,
                            )
                            }
                        } finally {
                            inputSurface.unlockCanvasAndPost(canvas)
                        }

                        drainEncoder(false)
                        globalFrame++
                        if (globalFrame % 3 == 0 || globalFrame == totalFrames) {
                            onProgress((globalFrame.toFloat() / totalFrames.toFloat()).coerceIn(0f, 0.96f))
                        }
                    }
                }
                drainEncoder(true)
                if (muxerStarted && audioTrackIndex >= 0 && encodedAudio != null) {
                    val audioInfo = MediaCodec.BufferInfo()
                    for (pkt in encodedAudio.packets) {
                        val buf = ByteBuffer.wrap(pkt.data)
                        audioInfo.set(0, pkt.data.size, pkt.ptsUs, pkt.flags)
                        muxer.writeSampleData(audioTrackIndex, buf, audioInfo)
                    }
                }
            } finally {
                runCatching { encoder.stop() }
                runCatching { encoder.release() }
                if (muxerStarted) {
                    runCatching { muxer.stop() }
                }
                runCatching { muxer.release() }
                bgBitmaps.values.forEach { it?.recycle() }
            }

            val warnings = mutableListOf<String>()
            if (resolution == ExportResolution.FHD_HEVC && !FfmpegPost.toHevc(outFile, bitrate)) {
                warnings += "HEVC tidak tersedia di perangkat ini; video disimpan sebagai H.264."
            }

            // Copy to MediaStore Movies/KocakRig on API 29+ (zero permission!)
            val galleryUri = saveToMediaStore(context, outFile, "${safeName}_${System.currentTimeMillis()}.mp4")
            if (galleryUri == null) {
                warnings += if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    "Android 7–9 belum otomatis menyalin ke Galeri; gunakan tombol Bagikan."
                } else {
                    "Video belum tersalin ke Galeri; gunakan tombol Bagikan."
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

    private fun applyCuesAtTime(scene: SceneState, localMs: Long): SceneState {
        return com.example.rig.KeyframeEvaluator.evaluateSceneAtTime(scene, localMs)
    }

    private fun loadSceneBgBitmap(context: Context, scene: SceneState): Bitmap? {
        val resId = CharacterCanvasRenderer.getBackgroundResId(scene.background)
        if (resId != null) {
            return runCatching { BitmapFactory.decodeResource(context.resources, resId) }.getOrNull()
        }
        if (scene.background == BackgroundPreset.GALLERY && !scene.customBgUri.isNullOrBlank()) {
            return runCatching {
                val file = File(scene.customBgUri)
                if (file.exists()) {
                    BitmapFactory.decodeFile(file.absolutePath)
                } else {
                    context.contentResolver.openInputStream(Uri.parse(scene.customBgUri))?.use {
                        BitmapFactory.decodeStream(it)
                    }
                }
            }.getOrNull()
        }
        return null
    }

    private fun saveToMediaStore(context: Context, source: File, displayName: String): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/KocakRig")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            context.contentResolver.openOutputStream(uri)?.use { out ->
                FileInputStream(source).use { inp -> inp.copyTo(out) }
            }
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            context.contentResolver.update(uri, values, null, null)
            uri
        }.getOrNull()
    }

    private class EncodedAudioPacket(val data: ByteArray, val ptsUs: Long, val flags: Int)
    private class EncodedAudioTrack(val format: MediaFormat, val packets: List<EncodedAudioPacket>)

    private const val EXPORT_SAMPLE_RATE = 44_100
    private const val EXPORT_AUDIO_BITRATE = 96_000

    private suspend fun encodeProjectAudioTrack(context: Context, project: ProjectData): EncodedAudioTrack? {
        val scenes = project.scenes
        val hasVoice = scenes.any { sc -> sc.effectiveVoiceClips().any { File(it.path).exists() } }
        val hasSfx = scenes.any { it.sfxEvents.isNotEmpty() && it.sfxVolume > 0.001f }
        val hasBgm = project.bgmPreset == BgmPreset.CUSTOM &&
            !project.bgmPath.isNullOrBlank() &&
            File(project.bgmPath).exists() &&
            project.bgmVolume > 0.001f
        if (!hasVoice && !hasSfx && !hasBgm) return null

        // Resolve looping BGM PCM once for the whole project
        val bgmFile: File? = if (hasBgm) {
            project.bgmPath?.let(::File)?.takeIf { it.exists() }
        } else null
        val bgmPcm: ShortArray? = if (bgmFile != null) {
            runCatching { decodeFullAudioToMono44k(bgmFile.absolutePath) }.getOrNull()?.takeIf { it.isNotEmpty() }
        } else null

        // Pre-resolve all used custom SFX PCM arrays
        val sfxPcmCache = mutableMapOf<String, ShortArray>()
        if (hasSfx) {
            for (scene in scenes) {
                for (ev in scene.sfxEvents) {
                    val key = ev.customPath?.takeIf { it.isNotBlank() } ?: continue
                    if (key in sfxPcmCache) continue
                    val f = File(key).takeIf { it.exists() } ?: continue
                    val decoded = runCatching { decodeFullAudioToMono44k(f.absolutePath) }.getOrNull()
                    if (decoded != null && decoded.isNotEmpty()) {
                        sfxPcmCache[key] = decoded
                    }
                }
            }
        }

        if (!hasVoice && bgmPcm == null && sfxPcmCache.isEmpty()) return null

        return runCatching {
            val format = MediaFormat.createAudioFormat(
                MediaFormat.MIMETYPE_AUDIO_AAC,
                EXPORT_SAMPLE_RATE,
                1,
            ).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, EXPORT_AUDIO_BITRATE)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
            }

            val aacEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            aacEncoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            aacEncoder.start()

            val packets = ArrayList<EncodedAudioPacket>()
            var outputFormat: MediaFormat? = null
            val info = MediaCodec.BufferInfo()
            var totalSamplesFed = 0L
            var bgmCursor = 0

            fun drainAudio(eos: Boolean) {
                while (true) {
                    val outIdx = aacEncoder.dequeueOutputBuffer(info, if (eos) 10_000 else 0)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!eos) break
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            outputFormat = aacEncoder.outputFormat
                        }
                        outIdx >= 0 -> {
                            val outBuf = aacEncoder.getOutputBuffer(outIdx)
                            if (outBuf != null && info.size > 0 && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                                outBuf.position(info.offset)
                                outBuf.limit(info.offset + info.size)
                                val copy = ByteArray(info.size)
                                outBuf.get(copy)
                                packets.add(EncodedAudioPacket(copy, info.presentationTimeUs, info.flags))
                            }
                            aacEncoder.releaseOutputBuffer(outIdx, false)
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                    }
                }
            }

            try {
                for (scene in scenes) {
                    val sceneDurMs = scene.durationMs.coerceAtLeast(1000L)
                    val targetSamples = ((sceneDurMs * EXPORT_SAMPLE_RATE) / 1000L).toInt().coerceAtLeast(1)
                    val voiceVol = scene.voiceVolume.coerceIn(0f, 1f)
                    val voiceMix = FloatArray(targetSamples)
                    var hasSceneVoicePcm = false

                    // 1) All per-character dialog VoiceClips placed at their startMs offsets
                    if (voiceVol > 0.001f) {
                        for (clip in scene.effectiveVoiceClips()) {
                            val clipFile = File(clip.path)
                            if (!clipFile.exists()) continue
                            val startIdx = ((clip.startMs.coerceAtLeast(0L) * EXPORT_SAMPLE_RATE) / 1000L).toInt()
                            if (startIdx >= targetSamples) continue
                            val maxSamples = targetSamples - startIdx
                            val clipPcm = runCatching { decodeAudioToMono44k(clip.path, maxSamples) }.getOrNull()
                                ?: continue
                            val gain = (clip.volume * voiceVol).coerceIn(0f, 1f)
                            val count = min(clipPcm.size, maxSamples)
                            for (j in 0 until count) {
                                voiceMix[startIdx + j] += clipPcm[j] * gain
                            }
                            if (count > 0) hasSceneVoicePcm = true
                        }
                    }

                    val mix = FloatArray(targetSamples) { i -> voiceMix[i] }

                    // 2) Timed SFX events on this shot
                    val sceneSfxVol = scene.sfxVolume.coerceIn(0f, 1f)
                    if (sceneSfxVol > 0.001f) {
                        for (ev in scene.sfxEvents) {
                            val key = ev.customPath?.takeIf { it.isNotBlank() } ?: continue
                            val sfxPcm = sfxPcmCache[key] ?: continue
                            val startIdx = ((ev.timeMs.coerceAtLeast(0L) * EXPORT_SAMPLE_RATE) / 1000L).toInt()
                            if (startIdx >= targetSamples) continue
                            val gain = (ev.volume * sceneSfxVol).coerceIn(0f, 1f)
                            val count = min(sfxPcm.size, targetSamples - startIdx)
                            for (j in 0 until count) {
                                mix[startIdx + j] += sfxPcm[j] * gain
                            }
                        }
                    }

                    // 3) Looping project BGM seamlessly across scene boundaries (with optional Auto-Ducking!)
                    if (bgmPcm != null && bgmPcm.isNotEmpty()) {
                        val bVol = project.bgmVolume.coerceIn(0f, 1f)
                        val autoDuck = project.bgmAutoDuck && hasSceneVoicePcm
                        var duckFactor = 1.0f
                        for (i in 0 until targetSamples) {
                            if (autoDuck) {
                                val sampleAbs = kotlin.math.abs(voiceMix[i]) / 32768f
                                val targetDuck = if (sampleAbs > 0.045f) 0.25f else 1.0f
                                val coeff = if (targetDuck < duckFactor) 0.008f else 0.00025f
                                duckFactor += (targetDuck - duckFactor) * coeff
                            }
                            mix[i] += bgmPcm[bgmCursor] * (bVol * duckFactor)
                            bgmCursor++
                            if (bgmCursor >= bgmPcm.size) bgmCursor = 0
                        }
                    }

                    // Clamp safely to signed 16-bit PCM
                    val pcm = ShortArray(targetSamples) { i ->
                        mix[i].toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    }

                    var offset = 0
                    val chunkSamples = 1024
                    while (offset < pcm.size) {
                        val inIdx = aacEncoder.dequeueInputBuffer(10_000)
                        if (inIdx >= 0) {
                            val inBuf = aacEncoder.getInputBuffer(inIdx) ?: break
                            inBuf.clear()
                            val count = min(min(chunkSamples, pcm.size - offset), inBuf.remaining() / 2)
                            inBuf.order(ByteOrder.LITTLE_ENDIAN)
                            val sb = inBuf.asShortBuffer()
                            sb.put(pcm, offset, count)
                            val ptsUs = (totalSamplesFed * 1_000_000L) / EXPORT_SAMPLE_RATE
                            aacEncoder.queueInputBuffer(inIdx, 0, count * 2, ptsUs, 0)
                            offset += count
                            totalSamplesFed += count
                        }
                        drainAudio(false)
                    }
                }

                // Signal end of stream
                var queuedEos = false
                while (!queuedEos) {
                    val inIdx = aacEncoder.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val ptsUs = (totalSamplesFed * 1_000_000L) / EXPORT_SAMPLE_RATE
                        aacEncoder.queueInputBuffer(inIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        queuedEos = true
                    } else {
                        drainAudio(false)
                    }
                }
                drainAudio(true)
            } finally {
                runCatching { aacEncoder.stop() }
                aacEncoder.release()
            }

            val finalFmt = outputFormat ?: return@runCatching null
            if (packets.isEmpty()) return@runCatching null
            EncodedAudioTrack(finalFmt, packets)
        }.getOrNull()
    }

    private fun decodeFullAudioToMono44k(path: String): ShortArray {
        val file = File(path)
        val (monoSrc, srcRate) = if (file.extension.equals("wav", ignoreCase = true)) {
            decodeWavMono(file)
        } else {
            decodeWithCodecMono(file)
        }
        if (monoSrc.isEmpty() || srcRate <= 0) return ShortArray(0)
        if (srcRate == EXPORT_SAMPLE_RATE) return monoSrc
        val targetSamples = ((monoSrc.size.toLong() * EXPORT_SAMPLE_RATE) / srcRate).toInt().coerceAtLeast(1)
        val out = ShortArray(targetSamples)
        val ratio = srcRate.toDouble() / EXPORT_SAMPLE_RATE.toDouble()
        for (i in 0 until targetSamples) {
            val srcPos = i * ratio
            val idx0 = srcPos.toInt()
            if (idx0 >= monoSrc.size) break
            val idx1 = min(idx0 + 1, monoSrc.lastIndex)
            val frac = (srcPos - idx0).toFloat()
            val sample = monoSrc[idx0] * (1f - frac) + monoSrc[idx1] * frac
            out[i] = sample.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun decodeAudioToMono44k(path: String, targetSamples: Int): ShortArray {
        val file = File(path)
        val (monoSrc, srcRate) = if (file.extension.equals("wav", ignoreCase = true)) {
            decodeWavMono(file)
        } else {
            decodeWithCodecMono(file)
        }
        if (monoSrc.isEmpty() || srcRate <= 0) return ShortArray(targetSamples)

        val out = ShortArray(targetSamples)
        val ratio = srcRate.toDouble() / EXPORT_SAMPLE_RATE.toDouble()
        for (i in 0 until targetSamples) {
            val srcPos = i * ratio
            val idx0 = srcPos.toInt()
            if (idx0 >= monoSrc.size) break
            val idx1 = min(idx0 + 1, monoSrc.lastIndex)
            val frac = (srcPos - idx0).toFloat()
            val sample = monoSrc[idx0] * (1f - frac) + monoSrc[idx1] * frac
            out[i] = sample.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun decodeWavMono(file: File): Pair<ShortArray, Int> =
        com.example.audio.AudioPcmDecoder.decodeWavMono(file, EXPORT_SAMPLE_RATE)

    private fun decodeWithCodecMono(file: File): Pair<ShortArray, Int> =
        com.example.audio.AudioPcmDecoder.decodeWithCodecMono(file, EXPORT_SAMPLE_RATE)
}
