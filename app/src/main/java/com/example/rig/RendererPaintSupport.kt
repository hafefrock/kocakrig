package com.example.rig

import android.graphics.Color
import android.graphics.DiscretePathEffect
import android.graphics.Paint
import android.graphics.PathEffect
import android.graphics.Typeface

internal data class ArmCurve(
    val sx: Float,
    val sy: Float,
    val cx: Float,
    val cy: Float,
    val hx: Float,
    val hy: Float,
)

internal data class QuadEval(
    val x: Float,
    val y: Float,
    val tx: Float,
    val ty: Float,
    val nx: Float,
    val ny: Float,
)

/**
 * Pre-parsed hot-path colors and shared typeface for canvas rendering.
 */
internal object RendererPalette {
    val INK = Color.parseColor("#1A1A1A")
    val YELLOW = Color.parseColor("#FFFE22")
    val SKY = Color.parseColor("#38BDF8")
    val SKY_LIGHT = Color.parseColor("#E0F2FE")
    val RED = Color.parseColor("#EF4444")
    val GOLD = Color.parseColor("#FFE433")
    val AMBER = Color.parseColor("#FACC15")
    val ORANGE = Color.parseColor("#FB923C")
    val HEART = Color.parseColor("#FF5C72")
    val HEART_SHINE = Color.parseColor("#FFD1D9")
    val SLATE = Color.parseColor("#94A3B8")
    val PHOTO_FALLBACK_BG = Color.parseColor("#141722")
    val PINK_BG = Color.parseColor("#FF79B9")
    val WHITE_BG = Color.parseColor("#F8FAFC")
    val CHECKER_DARK = Color.parseColor("#232734")
    val CHECKER_LIGHT = Color.parseColor("#2E3344")
    val MOUTH_CAVITY = Color.parseColor("#3B1D1B")
    val TONGUE = Color.parseColor("#FF6B81")
    val CAP_RED = Color.parseColor("#EF4444")
    val CAP_BRIM = Color.parseColor("#B91C1C")
    val PECI = Color.parseColor("#18181B")
    val HAIR = Color.parseColor("#27272A")
    val PHONE_BODY = Color.parseColor("#1E293B")
    val COFFEE_CUP = Color.parseColor("#FDE68A")
    val COFFEE_SLEEVE = Color.parseColor("#78350F")
    val PREVIEW_LINE_DEFAULT = Color.parseColor("#F4F6FA")
    val PREVIEW_NONE_STROKE = Color.argb(120, 158, 167, 190)
    val SHADOW = Color.argb(60, 0, 0, 0)
    val GLASSES_TINT = Color.argb(65, 56, 189, 248)
    val HANDLE_OUTER = Color.argb(130, 14, 16, 22)
    val HANDLE_FILL = Color.argb(180, 56, 189, 248)
    val SPEED_WHITE = Color.argb(190, 255, 255, 255)
    val SPEED_DARK = Color.argb(140, 26, 26, 26)
    val BOLD_TYPEFACE: Typeface by lazy { Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
}

/**
 * Thread-local reusable Paint pool so UI-thread preview rendering and
 * background-thread MP4 export never contend or allocate Paints per frame.
 */
internal class PaintCache {
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val fillAlt = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    val strokeAlt = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    val fillAndStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL_AND_STROKE }
    val bitmap = Paint(Paint.FILTER_BITMAP_FLAG)
    val plainFill = Paint().apply { style = Paint.Style.FILL }
    val text = Paint(Paint.ANTI_ALIAS_FLAG)

    fun resetFill(color: Int, effect: DiscretePathEffect? = null): Paint = fill.apply {
        this.color = color
        style = Paint.Style.FILL
        pathEffect = effect
    }

    fun resetFillAlt(color: Int, effect: DiscretePathEffect? = null): Paint = fillAlt.apply {
        this.color = color
        style = Paint.Style.FILL
        pathEffect = effect
    }

    fun resetStroke(
        color: Int,
        width: Float,
        cap: Paint.Cap = Paint.Cap.BUTT,
        join: Paint.Join = Paint.Join.MITER,
        effect: PathEffect? = null,
    ): Paint = stroke.apply {
        this.color = color
        style = Paint.Style.STROKE
        strokeWidth = width
        strokeCap = cap
        strokeJoin = join
        pathEffect = effect
    }

    fun resetStrokeAlt(
        color: Int,
        width: Float,
        cap: Paint.Cap = Paint.Cap.BUTT,
        join: Paint.Join = Paint.Join.MITER,
        effect: PathEffect? = null,
    ): Paint = strokeAlt.apply {
        this.color = color
        style = Paint.Style.STROKE
        strokeWidth = width
        strokeCap = cap
        strokeJoin = join
        pathEffect = effect
    }
}

private val paintCacheTL = object : ThreadLocal<PaintCache>() {
    override fun initialValue(): PaintCache = PaintCache()
}

internal fun rendererPaints(): PaintCache = paintCacheTL.get()!!
