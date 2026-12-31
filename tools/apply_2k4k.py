import pathlib

def sub(path, old, new):
    p = pathlib.Path(path)
    s = p.read_text(encoding='utf-8')
    assert s.count(old) == 1, (path, old, s.count(old))
    p.write_text(s.replace(old, new), encoding='utf-8')

J = 'app/src/main/java/com/example/'
sub(J + 'model/StudioModels.kt', '    FHD_HEVC("1080p HEVC", 1080, 4_500_000),\n', '''    FHD_HEVC("1080p HEVC", 1080, 4_500_000),
    QHD_2K("2K", 1440, 12_000_000),
    UHD_4K("4K", 2160, 28_000_000),
''')

pathlib.Path(J + 'export/ExportSupport.kt').write_text('''package com.example.export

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
                .videoCapabilities.areSizeAndRateSupported(width, height, fps.fps.toDouble())
        } finally {
            codec.release()
        }
    }.getOrDefault(false)
}
''', encoding='utf-8')

u = J + 'ui/components/ProjectsAndExportSheets.kt'
sub(u, '    val (outW, outH) = aspectMode.exportDimensions(resolution)\n', '''    val (outW, outH) = aspectMode.exportDimensions(resolution)
    val supported = androidx.compose.runtime.remember(aspectMode, fpsOption) {
        ExportResolution.entries.filter { com.example.export.isExportSupported(aspectMode, it, fpsOption) }
    }
    // Pilihan 2K/4K bisa jadi tidak didukung setelah rasio atau FPS diganti
    androidx.compose.runtime.LaunchedEffect(supported, resolution) {
        if (resolution !in supported) onSelectResolution(ExportResolution.FHD_1080P)
    }
''')
sub(u, '    val speedHint = when {\n', '''    val speedHint = when {
        resolution.shortEdge > 1080 ->
            "Sangat tajam (${outW}×${outH}), render lebih lama dan file besar."
''')
sub(u, '''                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ExportResolution.entries.forEach { res ->''', '''                    supported.chunked(3).forEach { line ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        line.forEach { res ->''')
s = pathlib.Path(u).read_text(encoding='utf-8')
mark = '\n\n                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {\n                    Text("Frame Rate (FPS)"'
i = s.index(mark)
head = s[:i]
# tambahkan satu penutup kurung kurawal untuk loop baris
tail_old = '                    }\n                }'
assert head.endswith(tail_old)
head = head[:-len(tail_old)] + '                    }\n                    }\n                }'
pathlib.Path(u).write_text(head + s[i:], encoding='utf-8')

sub('ROADMAP.md', '  - [ ] Ekspor 2K/4K, dan petak untuk lapisan cat air/smudge\n', '  - [x] Ekspor MP4 2K/4K (hanya tampil kalau encoder HP mendukung)\n  - [ ] Petak untuk lapisan cat air/smudge\n')
p = pathlib.Path('PENGUJIAN.md')
p.write_text(p.read_text(encoding='utf-8').rstrip('\n') + "\n- [ ] Ekspor 2K/4K: tombol muncul hanya kalau didukung; hasil MP4 bisa diputar, ukurannya benar, dan aplikasi tidak macet. Coba tiap rasio.\n", encoding='utf-8')
pathlib.Path(__file__).unlink()
