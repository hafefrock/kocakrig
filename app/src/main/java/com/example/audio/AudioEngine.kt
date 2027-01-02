package com.example.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.sqrt

data class AudioEnvelope(
    val rms: FloatArray, // normalized 0..1 at 20Hz (50ms per step)
    val zcr: FloatArray, // zero crossing rate per step
    val durationMs: Long,
    val waveformBars: List<Float>, // ~48 bars for compact UI waveform
    val vowels: Array<com.example.model.MouthShape?>? = null, // bentuk mulut dari bunyi, per 50 ms
)

class AudioEngine(private val context: Context) {
    private var mediaPlayer: MediaPlayer? = null
    private var bgmPlayer: MediaPlayer? = null
    private var bgmCurrentPath: String? = null
    private var voiceVolume: Float = 1.0f
    private var bgmVolume: Float = 0.45f
    private val sfxPlayers = mutableListOf<MediaPlayer>()
    private val voicePlayers = mutableMapOf<String, Pair<MediaPlayer, Float>>()
    private var audioRecord: AudioRecord? = null
    @Volatile
    private var isRecordingFlag = false
    private var recordThread: Thread? = null
    private var recordingFile: File? = null

    private val recordingsDir: File by lazy {
        File(context.filesDir, "recordings").apply { mkdirs() }
    }

    private val bgmDir: File by lazy {
        File(context.filesDir, "bgm").apply { mkdirs() }
    }

    private val sfxDir: File by lazy {
        File(context.filesDir, "custom_sfx").apply { mkdirs() }
    }

    suspend fun copyAudioUriToInternal(uri: Uri, sceneId: String): Pair<File, String>? =
        copyUriToDir(uri, recordingsDir, "scene_${sceneId}")

    suspend fun copyBgmUriToInternal(uri: Uri): Pair<File, String>? =
        copyUriToDir(uri, bgmDir, "bgm")

    suspend fun copySfxUriToInternal(uri: Uri): Pair<File, String>? =
        copyUriToDir(uri, sfxDir, "sfx")

    private suspend fun copyUriToDir(uri: Uri, targetDir: File, prefix: String): Pair<File, String>? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            var displayName = "audio_${System.currentTimeMillis()}"
            resolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) displayName = c.getString(idx) ?: displayName
                }
            }
            val ext = displayName.substringAfterLast('.', "m4a").lowercase()
            val outFile = File(targetDir, "${prefix}_${System.currentTimeMillis()}.$ext")
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output -> input.copyTo(output) }
            } ?: return@runCatching null
            outFile to displayName
        }.getOrNull()
    }

    suspend fun analyzeAudioFile(path: String): AudioEnvelope = withContext(Dispatchers.IO) {
        val file = File(path)
        if (!file.exists()) return@withContext emptyEnvelope(0L)

        // Fast path for WAV files (recorded directly by AudioEngine)
        if (file.extension.equals("wav", ignoreCase = true)) {
            val wavEnv = runCatching { decodeWavEnvelope(file) }.getOrNull()
            if (wavEnv != null) return@withContext wavEnv
        }

        // General path: MediaExtractor + MediaCodec PCM decoding (MP3, M4A, OGG, AAC)
        runCatching { decodeWithMediaCodec(file) }
            .getOrElse {
                val dur = probeDurationMs(file)
                emptyEnvelope(dur)
            }
    }

    /** Returns a cached 16 kHz mono WAV suitable for [VoiceCleanup], converting imported MP3/M4A/WAV if needed. */
    fun resolveVoiceSource(path: String?): File? {
        val direct = VoiceCleanup.sourceOf(path)
        if (direct != null) return direct
        val src = File(path ?: return null)
        if (!src.exists()) return null
        return runCatching { AudioPcmDecoder.decodeToWav16kMono(src, recordingsDir) }.getOrNull()
    }

    suspend fun getAudioDurationMs(file: File): Long = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext 0L
        runCatching { probeDurationMs(file) }.getOrDefault(0L)
    }

    private fun probeDurationMs(file: File): Long {
        val mp = MediaPlayer()
        return try {
            mp.setDataSource(file.absolutePath)
            mp.prepare()
            mp.duration.toLong().coerceAtLeast(1000L)
        } catch (_: Exception) {
            3000L
        } finally {
            mp.release()
        }
    }

    private fun decodeWavEnvelope(file: File): AudioEnvelope? {
        val (mono, sampleRate) = AudioPcmDecoder.decodeWavMono(file, AudioPcmDecoder.VOICE_SAMPLE_RATE)
        if (mono.isEmpty()) return null
        val totalSamples = mono.size
        val hop = max(1, sampleRate / 20)
        val frames = max(1, (totalSamples + hop - 1) / hop)
        val rmsRaw = FloatArray(frames)
        val zcr = FloatArray(frames)

        // Tebak vokal dari audio yang di-downmix sampai laju maksimal 16 kHz
        val dec = max(1, (sampleRate + 15999) / 16000)
        val vowels = arrayOfNulls<com.example.model.MouthShape>(frames)
        val speech = ArrayList<FloatArray>(frames)
        var maxRms = 0.03f
        for (f in 0 until frames) {
            val startSample = f * hop
            val endSample = (startSample + hop).coerceAtMost(totalSamples)
            var sumSq = 0.0
            var zc = 0
            var prev = 0f
            val n = max(1, endSample - startSample)
            val frameBuf = FloatArray((n + dec - 1) / dec)
            var frameLen = 0
            var decSum = 0f
            var decCount = 0
            for (s in startSample until endSample) {
                val v = mono[s] / 32768f
                sumSq += (v * v).toDouble()
                if (s > startSample && ((v >= 0f && prev < 0f) || (v < 0f && prev >= 0f))) zc++
                prev = v
                decSum += v
                if (++decCount == dec) {
                    if (frameLen < frameBuf.size) frameBuf[frameLen++] = decSum / dec
                    decSum = 0f
                    decCount = 0
                }
            }
            val effFrame = if (frameLen == frameBuf.size) frameBuf else frameBuf.copyOf(frameLen)
            vowels[f] = VowelDetector.shapeOf(effFrame, sampleRate / dec)
            speech.add(effFrame)
            val r = sqrt(sumSq / n).toFloat()
            rmsRaw[f] = r
            zcr[f] = zc.toFloat() / n
            if (r > maxRms) maxRms = r
        }

        val rms = FloatArray(frames) { (rmsRaw[it] / maxRms).coerceIn(0f, 1f) }
        val durationMs = (totalSamples.toLong() * 1000L) / sampleRate
        NativePhones.mark(context, speech, sampleRate / dec, vowels)
        return AudioEnvelope(rms, zcr, durationMs.coerceAtLeast(500L), downsampleBars(rms, 48), vowels)
    }

    private fun decodeWithMediaCodec(file: File): AudioEnvelope {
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
            return emptyEnvelope(probeDurationMs(file))
        }
        extractor.selectTrack(audioTrack)
        val mime = format.getString(MediaFormat.KEY_MIME)!!
        var sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
            format.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
        } else {
            44100
        }
        var channels = (if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
            format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        } else {
            1
        }).coerceAtLeast(1)
        var isFloat = format.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
            format.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
        val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) else 0L

        val codec = MediaCodec.createDecoderByType(mime)
        codec.configure(format, null, null, 0)
        codec.start()

        var hop = max(1, sampleRate / 20)
        val rmsList = ArrayList<Float>(256)
        val zcrList = ArrayList<Float>(256)

        var sumSq = 0.0
        var zc = 0
        var prev = 0f
        var count = 0
        var sampleIdx = 0

        var dec = max(1, (sampleRate + 15999) / 16000)
        var vowelFrame = FloatArray(hop / dec + 2)
        var vowelLen = 0
        var decSum = 0f
        var decCount = 0
        val vowelList = ArrayList<com.example.model.MouthShape?>(256)
        val speech = ArrayList<FloatArray>()

        val info = MediaCodec.BufferInfo()
        var sawInputEos = false
        var sawOutputEos = false
        var idle = 0
        val maxFrames = 60 * 20 * 3 // cap at 3 minutes envelope for speed

        fun pushSample(s: Float) {
            sumSq += (s * s).toDouble()
            if (count > 0 && ((s >= 0f && prev < 0f) || (s < 0f && prev >= 0f))) zc++
            prev = s
            count++
            sampleIdx++
            decSum += s
            if (++decCount == dec) {
                if (vowelLen < vowelFrame.size) vowelFrame[vowelLen++] = decSum / dec
                decSum = 0f
                decCount = 0
            }
            if (count >= hop) {
                rmsList.add(sqrt(sumSq / count).toFloat())
                zcrList.add(zc.toFloat() / count)
                val part = vowelFrame.copyOf(vowelLen)
                speech.add(part)
                vowelList.add(VowelDetector.shapeOf(part, sampleRate / dec))
                vowelLen = 0
                sumSq = 0.0
                zc = 0
                count = 0
            }
        }

        try {
            while (!sawOutputEos && idle < 300 && rmsList.size < maxFrames) {
                if (!sawInputEos) {
                    val inIdx = codec.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val buf = codec.getInputBuffer(inIdx)
                        val sampleSize = if (buf != null) extractor.readSampleData(buf, 0) else -1
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            sawInputEos = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(info, 10_000)
                if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val out = codec.outputFormat
                    if (out.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        sampleRate = out.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
                        hop = max(1, sampleRate / 20)
                        dec = max(1, (sampleRate + 15999) / 16000)
                        vowelFrame = FloatArray(hop / dec + 2)
                        vowelLen = 0
                        decSum = 0f
                        decCount = 0
                    }
                    if (out.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        channels = out.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                    }
                    isFloat = out.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                        out.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                    idle = 0
                } else if (outIdx >= 0) {
                    idle = 0
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && info.size > 0) {
                        outBuf.position(info.offset)
                        outBuf.limit(info.offset + info.size)
                        val ordered = outBuf.order(ByteOrder.LITTLE_ENDIAN)
                        val step = channels.coerceAtLeast(1)
                        if (isFloat) {
                            val floatBuf = ordered.asFloatBuffer()
                            var i = 0
                            while (i < floatBuf.remaining()) {
                                pushSample(floatBuf.get(i).coerceIn(-1f, 1f))
                                i += step
                            }
                        } else {
                            val shortBuf = ordered.asShortBuffer()
                            var i = 0
                            while (i < shortBuf.remaining()) {
                                pushSample(shortBuf.get(i) / 32768f)
                                i += step
                            }
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        sawOutputEos = true
                    }
                } else {
                    idle++
                }
            }
        } finally {
            runCatching { codec.stop() }
            runCatching { codec.release() }
            runCatching { extractor.release() }
        }
        if (count > 0) {
            rmsList.add(sqrt(sumSq / count).toFloat())
            zcrList.add(zc.toFloat() / count)
            val part = vowelFrame.copyOf(vowelLen)
            speech.add(part)
            vowelList.add(VowelDetector.shapeOf(part, sampleRate / dec))
        }

        val maxRms = max(0.03f, rmsList.maxOrNull() ?: 0.03f)
        val rms = FloatArray(rmsList.size) { (rmsList[it] / maxRms).coerceIn(0f, 1f) }
        val zcr = FloatArray(zcrList.size) { zcrList[it] }
        val durationMs = if (durationUs > 0L) durationUs / 1000L else (sampleIdx.toLong() * 1000L) / sampleRate
        val shapes = vowelList.toTypedArray()
        NativePhones.mark(context, speech, sampleRate / dec, shapes)
        return AudioEnvelope(rms, zcr, durationMs.coerceAtLeast(500L), downsampleBars(rms, 48), shapes)
    }

    private fun downsampleBars(rms: FloatArray, targetCount: Int): List<Float> {
        if (rms.isEmpty()) return List(targetCount) { 0.1f }
        return List(targetCount) { i ->
            val start = (i * rms.size) / targetCount
            val end = max(start + 1, ((i + 1) * rms.size) / targetCount).coerceAtMost(rms.size)
            var peak = 0f
            for (j in start until end) if (rms[j] > peak) peak = rms[j]
            peak.coerceIn(0.08f, 1f)
        }
    }

    private fun emptyEnvelope(durationMs: Long): AudioEnvelope {
        val count = max(20, (durationMs / 50L).toInt())
        return AudioEnvelope(
            rms = FloatArray(count) { 0f },
            zcr = FloatArray(count) { 0f },
            durationMs = durationMs.coerceAtLeast(1000L),
            waveformBars = List(48) { 0.12f },
        )
    }

    // ---- Playback (Dialog voice + looping BGM + concurrent SFX) ----

    fun setVoiceVolume(volume: Float) {
        voiceVolume = volume.coerceIn(0f, 1f)
        runCatching { mediaPlayer?.setVolume(voiceVolume, voiceVolume) }
        val snapshot = synchronized(voicePlayers) { voicePlayers.values.toList() }
        snapshot.forEach { (mp, clipVol) ->
            val eff = (voiceVolume * clipVol).coerceIn(0f, 1f)
            runCatching { mp.setVolume(eff, eff) }
        }
    }

    /** Starts a specific VoiceClip at [offsetMs] relative to the start of that audio file. */
    fun startVoiceClip(
        clipId: String,
        path: String,
        offsetMs: Long = 0L,
        clipVolume: Float = 1.0f,
        masterVolume: Float = voiceVolume,
    ) {
        stopVoiceClip(clipId)
        voiceVolume = masterVolume.coerceIn(0f, 1f)
        val cVol = clipVolume.coerceIn(0f, 1f)
        val effVol = (voiceVolume * cVol).coerceIn(0f, 1f)
        runCatching {
            val mp = MediaPlayer()
            mp.setDataSource(path)
            mp.prepare()
            val dur = mp.duration.toLong()
            if (dur > 0L && offsetMs >= dur) {
                mp.release()
                return
            }
            mp.setVolume(effVol, effVol)
            if (offsetMs > 0L && offsetMs < dur) mp.seekTo(offsetMs.toInt())
            mp.setOnCompletionListener { finished ->
                synchronized(voicePlayers) {
                    if (voicePlayers[clipId]?.first === finished) {
                        voicePlayers.remove(clipId)
                    }
                }
                runCatching { finished.release() }
            }
            mp.setOnErrorListener { failed, _, _ ->
                synchronized(voicePlayers) {
                    if (voicePlayers[clipId]?.first === failed) {
                        voicePlayers.remove(clipId)
                    }
                }
                runCatching { failed.release() }
                true
            }
            synchronized(voicePlayers) { voicePlayers[clipId] = mp to cVol }
            mp.start()
        }
    }

    fun stopVoiceClip(clipId: String) {
        val removed = synchronized(voicePlayers) { voicePlayers.remove(clipId)?.first }
        if (removed != null) {
            runCatching {
                removed.stop()
                removed.release()
            }
        }
    }

    fun stopVoiceClips() {
        val copy = synchronized(voicePlayers) {
            val list = voicePlayers.values.map { it.first }
            voicePlayers.clear()
            list
        }
        copy.forEach { mp ->
            runCatching {
                mp.stop()
                mp.release()
            }
        }
    }

    fun playFile(path: String, startMs: Long = 0L, volume: Float = voiceVolume, onCompletion: () -> Unit = {}) {
        stopPlayback()
        voiceVolume = volume.coerceIn(0f, 1f)
        runCatching {
            val mp = MediaPlayer()
            mp.setDataSource(path)
            mp.prepare()
            mp.setVolume(voiceVolume, voiceVolume)
            if (startMs > 0L && startMs < mp.duration) mp.seekTo(startMs.toInt())
            mp.setOnCompletionListener { onCompletion() }
            mp.start()
            mediaPlayer = mp
        }
    }

    fun getCurrentPositionMs(): Long {
        return runCatching { mediaPlayer?.currentPosition?.toLong() ?: 0L }.getOrDefault(0L)
    }

    fun isPlaying(): Boolean = runCatching { mediaPlayer?.isPlaying == true }.getOrDefault(false)

    fun pausePlayback() {
        runCatching { mediaPlayer?.pause() }
        stopVoiceClips()
    }

    fun stopPlayback() {
        stopVoiceClips()
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }

    fun setBgmVolume(volume: Float) {
        bgmVolume = volume.coerceIn(0f, 1f)
        runCatching { bgmPlayer?.setVolume(bgmVolume, bgmVolume) }
    }

    fun playBgm(path: String, startMs: Long = 0L, volume: Float = bgmVolume, loop: Boolean = true) {
        bgmVolume = volume.coerceIn(0f, 1f)
        val existing = bgmPlayer
        if (existing != null && bgmCurrentPath == path) {
            runCatching {
                existing.setVolume(bgmVolume, bgmVolume)
                existing.isLooping = loop
                val dur = existing.duration.coerceAtLeast(1)
                val target = if (loop) (startMs % dur).toInt() else startMs.coerceIn(0L, dur.toLong()).toInt()
                existing.seekTo(target)
                if (!existing.isPlaying) existing.start()
            }
            return
        }
        stopBgm()
        runCatching {
            val mp = MediaPlayer()
            mp.setDataSource(path)
            mp.prepare()
            mp.isLooping = loop
            mp.setVolume(bgmVolume, bgmVolume)
            val dur = mp.duration.coerceAtLeast(1)
            if (startMs > 0L) {
                val target = if (loop) (startMs % dur).toInt() else startMs.coerceIn(0L, dur.toLong()).toInt()
                mp.seekTo(target)
            }
            mp.start()
            bgmPlayer = mp
            bgmCurrentPath = path
        }
    }

    fun isBgmPlaying(): Boolean = runCatching { bgmPlayer?.isPlaying == true }.getOrDefault(false)

    fun pauseBgm() {
        runCatching { bgmPlayer?.pause() }
    }

    fun stopBgm() {
        runCatching {
            bgmPlayer?.stop()
            bgmPlayer?.release()
        }
        bgmPlayer = null
        bgmCurrentPath = null
    }

    fun playSfx(path: String, volume: Float = 0.85f) {
        val v = volume.coerceIn(0f, 1f)
        if (v <= 0.001f) return
        runCatching {
            if (sfxPlayers.size >= 6) {
                val oldest = sfxPlayers.removeAt(0)
                runCatching {
                    oldest.stop()
                    oldest.release()
                }
            }
            val mp = MediaPlayer()
            mp.setDataSource(path)
            mp.prepare()
            mp.setVolume(v, v)
            mp.setOnCompletionListener { finished ->
                synchronized(sfxPlayers) { sfxPlayers.remove(finished) }
                runCatching { finished.release() }
            }
            mp.setOnErrorListener { failed, _, _ ->
                synchronized(sfxPlayers) { sfxPlayers.remove(failed) }
                runCatching { failed.release() }
                true
            }
            synchronized(sfxPlayers) { sfxPlayers.add(mp) }
            mp.start()
        }
    }

    fun stopAllSfx() {
        val copy = synchronized(sfxPlayers) {
            val list = sfxPlayers.toList()
            sfxPlayers.clear()
            list
        }
        copy.forEach { mp ->
            runCatching {
                mp.stop()
                mp.release()
            }
        }
    }

    // ---- Live Mic Recording (WAV PCM 16kHz mono + real-time RMS/ZCR) ----

    @SuppressLint("MissingPermission")
    fun startRecording(
        sceneId: String,
        onLiveLevel: (rms: Float, zcr: Float) -> Unit,
    ): Boolean {
        stopRecording()
        val sampleRate = 16000
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBuf <= 0) return false

        return runCatching {
            val outFile = File(recordingsDir, "dub_${sceneId}_${System.currentTimeMillis()}.wav")
            recordingFile = outFile
            // Oboe lebih dulu; AudioRecord sebagai cadangan
            val oboe = runCatching { OboeInput.open(sampleRate) }.getOrDefault(false)
            val rec = if (oboe) null else AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2,
            )
            if (rec != null && rec.state != AudioRecord.STATE_INITIALIZED) {
                rec.release()
                return@runCatching false
            }
            audioRecord = rec
            isRecordingFlag = true
            rec?.startRecording()

            recordThread = Thread {
                val pcmOut = FileOutputStream(outFile)
                // Reserve 44-byte WAV header
                pcmOut.write(ByteArray(44))
                val buffer = ShortArray(minBuf / 2)
                var totalBytes = 0L
                val bb = ByteArray(buffer.size * 2)

                while (isRecordingFlag) {
                    val read = rec?.read(buffer, 0, buffer.size) ?: OboeInput.read(buffer)
                    if (read > 0) {
                        var sumSq = 0.0
                        var zc = 0
                        var prev = 0f
                        for (i in 0 until read) {
                            val s = buffer[i]
                            val f = s / 32768f
                            sumSq += (f * f).toDouble()
                            if (i > 0 && ((f >= 0f && prev < 0f) || (f < 0f && prev >= 0f))) zc++
                            prev = f
                            bb[i * 2] = (s.toInt() and 0xFF).toByte()
                            bb[i * 2 + 1] = ((s.toInt() shr 8) and 0xFF).toByte()
                        }
                        pcmOut.write(bb, 0, read * 2)
                        totalBytes += read * 2
                        val rms = (sqrt(sumSq / read).toFloat() * 5.2f).coerceIn(0f, 1f)
                        val zcr = zc.toFloat() / read
                        onLiveLevel(rms, zcr)
                    }
                }
                if (oboe) OboeInput.close()
                pcmOut.flush()
                pcmOut.close()
                writeWavHeader(outFile, totalBytes, sampleRate, 1, 16)
            }.also { it.start() }
            true
        }.getOrDefault(false)
    }

    fun stopRecording(): File? {
        if (!isRecordingFlag) return null
        isRecordingFlag = false
        runCatching { recordThread?.join(1200) }
        runCatching {
            audioRecord?.stop()
            audioRecord?.release()
        }
        audioRecord = null
        val finished = recordThread?.isAlive != true
        recordThread = null
        val result = recordingFile?.takeIf { it.exists() && it.length() > 44 }
        if (finished && result != null) runCatching { VoiceCleanup.clean(result, 16000) }
        return result
    }

    private fun writeWavHeader(file: File, totalAudioLen: Long, sampleRate: Int, channels: Int, bitsPerSample: Int) {
        val totalDataLen = totalAudioLen + 36
        val byteRate = (sampleRate * channels * bitsPerSample / 8).toLong()
        val header = ByteArray(44)
        header[0] = 'R'.code.toByte(); header[1] = 'I'.code.toByte(); header[2] = 'F'.code.toByte(); header[3] = 'F'.code.toByte()
        header[4] = (totalDataLen and 0xff).toByte()
        header[5] = ((totalDataLen shr 8) and 0xff).toByte()
        header[6] = ((totalDataLen shr 16) and 0xff).toByte()
        header[7] = ((totalDataLen shr 24) and 0xff).toByte()
        header[8] = 'W'.code.toByte(); header[9] = 'A'.code.toByte(); header[10] = 'V'.code.toByte(); header[11] = 'E'.code.toByte()
        header[12] = 'f'.code.toByte(); header[13] = 'm'.code.toByte(); header[14] = 't'.code.toByte(); header[15] = ' '.code.toByte()
        header[16] = 16; header[17] = 0; header[18] = 0; header[19] = 0
        header[20] = 1; header[21] = 0
        header[22] = channels.toByte(); header[23] = 0
        header[24] = (sampleRate and 0xff).toByte()
        header[25] = ((sampleRate shr 8) and 0xff).toByte()
        header[26] = ((sampleRate shr 16) and 0xff).toByte()
        header[27] = ((sampleRate shr 24) and 0xff).toByte()
        header[28] = (byteRate and 0xff).toByte()
        header[29] = ((byteRate shr 8) and 0xff).toByte()
        header[30] = ((byteRate shr 16) and 0xff).toByte()
        header[31] = ((byteRate shr 24) and 0xff).toByte()
        header[32] = (channels * bitsPerSample / 8).toByte(); header[33] = 0
        header[34] = bitsPerSample.toByte(); header[35] = 0
        header[36] = 'd'.code.toByte(); header[37] = 'a'.code.toByte(); header[38] = 't'.code.toByte(); header[39] = 'a'.code.toByte()
        header[40] = (totalAudioLen and 0xff).toByte()
        header[41] = ((totalAudioLen shr 8) and 0xff).toByte()
        header[42] = ((totalAudioLen shr 16) and 0xff).toByte()
        header[43] = ((totalAudioLen shr 24) and 0xff).toByte()

        RandomAccessFile(file, "rw").use { raf ->
            raf.seek(0)
            raf.write(header)
        }
    }

    fun release() {
        stopPlayback()
        stopBgm()
        stopAllSfx()
        stopRecording()
    }
}
