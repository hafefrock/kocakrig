package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.example.model.AspectMode
import com.example.model.BackgroundPreset
import com.example.model.ProjectData
import com.example.rig.CharacterCanvasRenderer
import com.example.ui.theme.StudioSurfaceHighest
import com.example.ui.theme.TextMuted
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Renders a real offscreen mini-stage preview of a project's first scene
 * (background, characters including Classic/Alien, accessories, props, stickers)
 * on a background thread using the thread-safe CharacterCanvasRenderer.
 */
@Composable
fun ProjectThumbnail(
    project: ProjectData,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val firstScene = project.scenes.firstOrNull()

    val bitmap by produceState<Bitmap?>(
        initialValue = null,
        key1 = project.id,
        key2 = project.updatedAt,
        key3 = project.aspectMode,
    ) {
        if (firstScene == null) {
            value = null
            return@produceState
        }
        value = withContext(Dispatchers.Default) {
            runCatching {
                val (tw, th) = when (project.aspectMode) {
                    AspectMode.PORTRAIT_9_16 -> 270 to 480
                    AspectMode.LANDSCAPE_16_9 -> 426 to 240
                    AspectMode.SQUARE_1_1 -> 300 to 300
                }
                val bgBmp = decodeSampledBg(context.resources, firstScene.background, firstScene.customBgUri)
                val out = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(out)
                CharacterCanvasRenderer.renderScene(
                    canvas = canvas,
                    stageW = tw.toFloat(),
                    stageH = th.toFloat(),
                    scene = firstScene,
                    timeSec = 0.25f,
                    bgBitmap = bgBmp,
                    audioMouth = null,
                    audioNodY = 0f,
                    selectedCharId = null,
                    showHandles = false,
                    boilSeed = 1,
                    isExport = true,
                )
                bgBmp?.let {
                    if (firstScene.background == BackgroundPreset.GALLERY) it.recycle()
                }
                out
            }.getOrNull()
        }
    }

    val isBlankScene = firstScene == null ||
        (firstScene.characters.isEmpty() && firstScene.stickers.isEmpty() && firstScene.background == BackgroundPreset.WHITE)

    Box(
        modifier = modifier.background(StudioSurfaceHighest),
        contentAlignment = Alignment.Center,
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = project.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (isBlankScene) {
                androidx.compose.foundation.layout.Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = TextMuted,
                    )
                    androidx.compose.material3.Text(
                        text = "Kosong",
                        style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                    )
                }
            }
        } else {
            Icon(
                imageVector = Icons.Rounded.Movie,
                contentDescription = null,
                tint = TextMuted,
            )
        }
    }
}

private fun decodeSampledBg(
    resources: android.content.res.Resources,
    preset: BackgroundPreset,
    customPath: String?,
): Bitmap? {
    val resId = CharacterCanvasRenderer.getBackgroundResId(preset)
    if (resId != null) {
        val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
        return runCatching { BitmapFactory.decodeResource(resources, resId, opts) }.getOrNull()
    }
    if (preset == BackgroundPreset.GALLERY && !customPath.isNullOrBlank()) {
        val file = File(customPath)
        if (file.exists()) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            var sample = 1
            while (maxDim / sample > 640) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            return runCatching { BitmapFactory.decodeFile(file.absolutePath, opts) }.getOrNull()
        }
    }
    return null
}
