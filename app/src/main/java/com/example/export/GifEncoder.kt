package com.example.export

import java.io.OutputStream

/**
 * Encoder GIF89a animasi (Kotlin murni). Tiap frame punya palet 256 warna sendiri
 * (median cut), lalu dikompresi LZW. Frame ditulis bertahap agar hemat memori.
 */
class GifEncoder(
    private val out: OutputStream,
    private val width: Int,
    private val height: Int,
) {
    private val block = ByteArray(255)
    private var blockLen = 0
    private var bitBuffer = 0
    private var bitCount = 0

    init {
        require(width in 1..65535 && height in 1..65535)
        "GIF89a".forEach { out.write(it.code) }
        writeShort(width)
        writeShort(height)
        out.write(0x70) // tanpa palet global
        out.write(0)
        out.write(0)
        // Ekstensi NETSCAPE: putar tanpa henti
        out.write(0x21)
        out.write(0xFF)
        out.write(11)
        "NETSCAPE2.0".forEach { out.write(it.code) }
        out.write(3)
        out.write(1)
        writeShort(0)
        out.write(0)
    }

    /** [pixels] berformat ARGB, berukuran width * height. [delayCs] dalam 1/100 detik. */
    fun addFrame(pixels: IntArray, delayCs: Int) {
        require(pixels.size == width * height)
        val palette = ByteArray(256 * 3)
        val indices = quantize(pixels, palette)

        out.write(0x21)
        out.write(0xF9)
        out.write(4)
        out.write(0x04) // disposal: biarkan
        writeShort(delayCs)
        out.write(0)
        out.write(0)

        out.write(0x2C)
        writeShort(0)
        writeShort(0)
        writeShort(width)
        writeShort(height)
        out.write(0x87) // palet lokal 256 warna
        out.write(palette)
        writeLzw(indices)
    }

    fun finish() {
        out.write(0x3B)
        out.flush()
    }

    private fun writeShort(v: Int) {
        out.write(v and 0xFF)
        out.write((v shr 8) and 0xFF)
    }

    private class Box(val bins: IntArray, val weight: Long, val channel: Int, val range: Int)

    private fun channelOf(bin: Int, channel: Int) = (bin shr (10 - channel * 5)) and 31

    private fun makeBox(bins: IntArray, counts: IntArray): Box {
        var weight = 0L
        var channel = 0
        var range = -1
        for (bin in bins) weight += counts[bin]
        for (c in 0..2) {
            var lo = 31
            var hi = 0
            for (bin in bins) {
                val v = channelOf(bin, c)
                if (v < lo) lo = v
                if (v > hi) hi = v
            }
            if (hi - lo > range) {
                range = hi - lo
                channel = c
            }
        }
        return Box(bins, weight, channel, range)
    }

    private fun quantize(pixels: IntArray, palette: ByteArray): ByteArray {
        val counts = IntArray(32768)
        val sumR = LongArray(32768)
        val sumG = LongArray(32768)
        val sumB = LongArray(32768)
        for (p in pixels) {
            val bin = binOf(p)
            counts[bin]++
            sumR[bin] += ((p shr 16) and 0xFF).toLong()
            sumG[bin] += ((p shr 8) and 0xFF).toLong()
            sumB[bin] += (p and 0xFF).toLong()
        }

        val boxes = ArrayList<Box>(256)
        boxes.add(makeBox((0 until 32768).filter { counts[it] > 0 }.toIntArray(), counts))
        while (boxes.size < 256) {
            var best = -1
            var bestScore = 0L
            for (i in boxes.indices) {
                val b = boxes[i]
                if (b.bins.size < 2) continue
                val score = b.weight * b.range
                if (score > bestScore) {
                    bestScore = score
                    best = i
                }
            }
            if (best < 0) break
            val box = boxes[best]
            val sorted = box.bins.sortedBy { channelOf(it, box.channel) }.toIntArray()
            var acc = 0L
            var cut = 0
            while (cut < sorted.size - 1 && acc < box.weight / 2) {
                acc += counts[sorted[cut]]
                cut++
            }
            cut = cut.coerceIn(1, sorted.size - 1)
            boxes[best] = makeBox(sorted.copyOfRange(0, cut), counts)
            boxes.add(makeBox(sorted.copyOfRange(cut, sorted.size), counts))
        }

        val lookup = ByteArray(32768)
        boxes.forEachIndexed { index, box ->
            var r = 0L
            var g = 0L
            var b = 0L
            for (bin in box.bins) {
                r += sumR[bin]
                g += sumG[bin]
                b += sumB[bin]
                lookup[bin] = index.toByte()
            }
            val n = box.weight.coerceAtLeast(1L)
            palette[index * 3] = (r / n).toInt().toByte()
            palette[index * 3 + 1] = (g / n).toInt().toByte()
            palette[index * 3 + 2] = (b / n).toInt().toByte()
        }
        return ByteArray(pixels.size) { lookup[binOf(pixels[it])] }
    }

    private fun binOf(p: Int): Int =
        ((p shr 9) and 0x7C00) or ((p shr 6) and 0x03E0) or ((p shr 3) and 0x001F)

    private fun writeLzw(indices: ByteArray) {
        val clearCode = 256
        val endCode = 257
        val dict = HashMap<Int, Int>(8192)
        var codeSize = 9
        var nextCode = 258
        out.write(8) // ukuran kode minimum
        writeCode(clearCode, codeSize)
        var prefix = indices[0].toInt() and 0xFF
        for (i in 1 until indices.size) {
            val k = indices[i].toInt() and 0xFF
            val key = (prefix shl 8) or k
            val found = dict[key]
            if (found != null) {
                prefix = found
                continue
            }
            writeCode(prefix, codeSize)
            if (nextCode < 4096) {
                dict[key] = nextCode++
                if (nextCode > (1 shl codeSize) && codeSize < 12) codeSize++
            } else {
                writeCode(clearCode, codeSize)
                dict.clear()
                codeSize = 9
                nextCode = 258
            }
            prefix = k
        }
        writeCode(prefix, codeSize)
        // Decoder menambah satu entri setelah kode terakhir, jadi lebar kode bisa naik
        if (nextCode == (1 shl codeSize) && codeSize < 12) codeSize++
        writeCode(endCode, codeSize)
        if (bitCount > 0) writeByte(bitBuffer)
        bitBuffer = 0
        bitCount = 0
        flushBlock()
        out.write(0)
    }

    private fun writeCode(code: Int, size: Int) {
        bitBuffer = bitBuffer or (code shl bitCount)
        bitCount += size
        while (bitCount >= 8) {
            writeByte(bitBuffer)
            bitBuffer = bitBuffer ushr 8
            bitCount -= 8
        }
    }

    private fun writeByte(v: Int) {
        block[blockLen++] = v.toByte()
        if (blockLen == block.size) flushBlock()
    }

    private fun flushBlock() {
        if (blockLen == 0) return
        out.write(blockLen)
        out.write(block, 0, blockLen)
        blockLen = 0
    }
}
