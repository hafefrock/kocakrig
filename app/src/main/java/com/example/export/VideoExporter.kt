package com.example.export

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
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
                    val env = audioEnvelopes[scene.id]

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

                        // Audio lip-sync mouth from pre-decoded envelope
                        var lipMouth: MouthShape? = null
                        var nodY = 0f
                        if (env != null && env.rms.isNotEmpty()) {
                            val idx = ((localMs * 20L) / 1000L).toInt().coerceIn(0, env.rms.lastIndex)
                            val vol = (env.rms[idx] * scene.lipSensitivity).coerceIn(0f, 1f)
                            val zcr = env.zcr[idx]
                            val primaryAnim = effectiveScene.characters.firstOrNull { it.lipSyncEnabled }?.anim
                                ?: effectiveScene.characters.firstOrNull()?.anim ?: com.example.model.AnimPreset.IDLE
                            lipMouth = com.example.rig.TextLipSync.refine(
                                RigAnimator.solveLipSyncMouth(vol, zcr, primaryAnim),
                                scene.caption, env.rms, idx, scene.lipSensitivity, env.vowels,
                            )
                            nodY = if (scene.headNodOnTalk) vol * 6f * kotlin.math.sin(timeSec * 9f) else 0f
                        }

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
                                audioMouth = lipMouth,
                                audioNodY = nodY,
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
                encoder.stop()
                encoder.release()
                if (muxerStarted) {
                    runCatching { muxer.stop() }
                }
                muxer.release()
                bgBitmaps.values.forEach { it?.recycle() }
            }

            if (resolution == ExportResolution.FHD_HEVC) FfmpegPost.toHevc(outFile, bitrate)

            // Copy to MediaStore Movies/KocakRig on API 29+ (zero permission!)
            val galleryUri = saveToMediaStore(context, outFile, "${safeName}_${System.currentTimeMillis()}.mp4")
            onProgress(1f)
            ExportResult(outFile, galleryUri, totalDurationMs)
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
        val hasVoice = scenes.any { !it.audioPath.isNullOrBlank() && File(it.audioPath).exists() }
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
                    val voicePcm = if (voiceVol > 0.001f) {
                        scene.audioPath
                            ?.takeIf { File(it).exists() }
                            ?.let { runCatching { decodeAudioToMono44k(it, targetSamples) }.getOrNull() }
                    } else null

                    val mix = FloatArray(targetSamples)

                    // 1) Dialog voice
                    if (voicePcm != null) {
                        val n = min(targetSamples, voicePcm.size)
                        for (i in 0 until n) {
                            mix[i] += voicePcm[i] * voiceVol
                        }
                    }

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
                        val autoDuck = project.bgmAutoDuck && voicePcm != null && voiceVol > 0.01f
                        var duckFactor = 1.0f
                        val voiceLen = voicePcm?.size ?: 0
                        for (i in 0 until targetSamples) {
                            if (autoDuck && voicePcm != null) {
                                val sampleAbs = if (i < voiceLen) kotlin.math.abs(voicePcm[i].toFloat()) / 32768f * voiceVol else 0f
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

    private fun decodeWavMono(file: File): Pair<ShortArray, Int> {
        val bytes = file.readBytes()
        if (bytes.size <= 44) return ShortArray(0) to EXPORT_SAMPLE_RATE
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val channels = bb.getShort(22).toInt().coerceAtLeast(1)
        val sampleRate = bb.getInt(24).coerceAtLeast(8000)

        // Locate 'data' chunk safely
        var pos = 12
        var dataStart = 44
        var dataSize = bytes.size - 44
        while (pos + 8 <= bytes.size) {
            val id0 = bytes[pos].toInt().toChar()
            val id1 = bytes[pos + 1].toInt().toChar()
            val id2 = bytes[pos + 2].toInt().toChar()
            val id3 = bytes[pos + 3].toInt().toChar()
            val chunkSize = bb.getInt(pos + 4).coerceAtLeast(0)
            if (id0 == 'd' && id1 == 'a' && id2 == 't' && id3 == 'a') {
                dataStart = pos + 8
                dataSize = min(chunkSize, bytes.size - dataStart)
                break
            }
            pos += 8 + chunkSize
        }

        val frameCount = (dataSize / (2 * channels)).coerceAtLeast(0)
        val mono = ShortArray(frameCount)
        for (i in 0 until frameCount) {
            var sum = 0
            val base = dataStart + i * 2 * channels
            for (c in 0 until channels) {
                sum += bb.getShort(base + c * 2).toInt()
            }
            mono[i] = (sum / channels).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return mono to sampleRate
    }

    private fun decodeWithCodecMono(file: File): Pair<ShortArray, Int> {
        val extractor = MediaExtractor()
        extractor.setDataSource(file.absolutePath)
        var audioTrack = -1
        var format: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            val mime = f.getString(MediaFormat.KEY_MIME) ?: ""
            if (mime.startsWith("audio/")) {
                audioTrack = i
                format = f
                break
            }
        }
        if (audioTrack < 0 || format == null) {
            extractor.release()
            return ShortArray(0) to EXPORT_SAMPLE_RATE
        }
        extractor.selectTrack(audioTrack)
        val mime = format.getString(MediaFormat.KEY_MIME)!!
        val sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) format.getInteger(MediaFormat.KEY_SAMPLE_RATE) else EXPORT_SAMPLE_RATE
        val channels = (if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 1).coerceAtLeast(1)

        val decoder = MediaCodec.createDecoderByType(mime)
        decoder.configure(format, null, null, 0)
        decoder.start()

        val collected = ArrayList<Short>(sampleRate * 4)
        val info = MediaCodec.BufferInfo()
        var sawInputEos = false
        var sawOutputEos = false
        val maxSamples = sampleRate * 180 // cap 3 min per shot

        try {
            while (!sawOutputEos && collected.size < maxSamples) {
                if (!sawInputEos) {
                    val inIdx = decoder.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val buf = decoder.getInputBuffer(inIdx)
                        val sampleSize = if (buf != null) extractor.readSampleData(buf, 0) else -1
                        if (sampleSize < 0) {
                            decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            sawInputEos = true
                        } else {
                            decoder.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val outIdx = decoder.dequeueOutputBuffer(info, 10_000)
                if (outIdx >= 0) {
                    val outBuf = decoder.getOutputBuffer(outIdx)
                    if (outBuf != null && info.size > 0) {
                        outBuf.position(info.offset)
                        outBuf.limit(info.offset + info.size)
                        val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                        val frames = shortBuf.remaining() / channels
                        var f = 0
                        while (f < frames && collected.size < maxSamples) {
                            var sum = 0
                            for (c in 0 until channels) {
                                sum += shortBuf.get(f * channels + c).toInt()
                            }
                            collected.add((sum / channels).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
                            f++
                        }
                    }
                    decoder.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        sawOutputEos = true
                    }
                }
            }
        } finally {
            runCatching { decoder.stop() }
            decoder.release()
            extractor.release()
        }
        return collected.toShortArray() to sampleRate
    }
}
