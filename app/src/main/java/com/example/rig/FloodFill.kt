package com.example.rig

import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Scalar
import org.opencv.imgproc.Imgproc
import org.opencv.core.Point as CvPoint

/** Flood fill OpenCV pada raster garis; hasilnya kontur vektor supaya tajam di resolusi berapa pun. */
object FloodFill {
    class Point(val x: Int, val y: Int)

    /**
     * wall[y * w + x] = true untuk piksel garis. Celah garis sampai 2 * gap piksel ditutup.
     * Hasil: daftar cincin kontur (luar dan lubang), diisi dengan aturan even-odd.
     * Kosong kalau titik ketuk berada di atas garis atau OpenCV tidak tersedia.
     */
    fun rings(wall: BooleanArray, w: Int, h: Int, seedX: Int, seedY: Int, gap: Int = 2): List<List<Point>> {
        if (!Cv.ready || seedX !in 0 until w || seedY !in 0 until h) return emptyList()
        if (wall[seedY * w + seedX]) return emptyList()
        val walls = Cv.mat(wall, w, h)
        val closed = Mat()
        Imgproc.dilate(walls, closed, Cv.ellipse(gap))
        // Area yang sangat sempit tertutup oleh penebalan: isi tanpa menutup celah
        val narrow = closed.get(seedY, seedX)[0] > 0
        val image = if (narrow) walls.clone() else closed
        Imgproc.floodFill(image, Mat(), CvPoint(seedX.toDouble(), seedY.toDouble()), Scalar(128.0))
        val region = Mat()
        Core.compare(image, Scalar(128.0), region, Core.CMP_EQ)
        // Kembalikan tebal yang hilang, ditambah 1 px masuk ke bawah garis
        Imgproc.dilate(region, region, Cv.ellipse((if (narrow) 0 else gap) + 1))

        val contours = ArrayList<MatOfPoint>()
        Imgproc.findContours(region, contours, Mat(), Imgproc.RETR_LIST, Imgproc.CHAIN_APPROX_SIMPLE)
        return contours.mapNotNull { contour ->
            val simple = MatOfPoint2f()
            Imgproc.approxPolyDP(MatOfPoint2f(*contour.toArray()), simple, 1.0, true)
            val points = simple.toArray().map { Point(it.x.toInt(), it.y.toInt()) }
            points.takeIf { it.size >= 3 }
        }
    }
}
