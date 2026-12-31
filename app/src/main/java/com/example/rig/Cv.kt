package com.example.rig

import org.opencv.android.OpenCVLoader
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

/** Pemuat OpenCV dan konversi kecil yang dipakai bersama. */
object Cv {
    /** false kalau library native gagal dimuat. */
    val ready: Boolean by lazy { runCatching { OpenCVLoader.initLocal() }.getOrDefault(false) }

    fun gray(values: ByteArray, w: Int, h: Int): Mat = Mat(h, w, CvType.CV_8UC1).also { it.put(0, 0, values) }

    fun mat(mask: BooleanArray, w: Int, h: Int): Mat =
        gray(ByteArray(mask.size) { if (mask[it]) (-1).toByte() else 0 }, w, h)

    fun mask(mat: Mat): BooleanArray {
        val bytes = ByteArray((mat.total()).toInt())
        mat.get(0, 0, bytes)
        return BooleanArray(bytes.size) { bytes[it] != 0.toByte() }
    }

    fun ellipse(radius: Int): Mat =
        Imgproc.getStructuringElement(Imgproc.MORPH_ELLIPSE, Size(radius * 2.0 + 1, radius * 2.0 + 1))
}
