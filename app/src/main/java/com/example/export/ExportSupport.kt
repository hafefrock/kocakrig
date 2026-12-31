package com.example.export

import android.media.MediaCodec
import android.media.MediaFormat
import com.example.model.AspectMode
import com.example.model.ExportFps
import com.example.model.ExportResolution

/** 2K/4K hanya ditawarkan kalau encoder H.264 bawaan HP sanggup. */
fun isExportSupported(aspect: AspectMode, resolution: ExportResolution, fps: ExportFps): Boolean {
    if (resolution.shortEdge <= 1080) return true
    val (width, height) = aspect.exportDimensions(resolution)
    return runCatching {
        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        try {
            codec.codecInfo.getCapabilitiesForType(MediaFormat.MIMETYPE_VIDEO_AVC)
                .videoCapabilities?.areSizeAndRateSupported(width, height, fps.fps.toDouble()) == true
        } finally {
            codec.release()
        }
    }.getOrDefault(false)
}
