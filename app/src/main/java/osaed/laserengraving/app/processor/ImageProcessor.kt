package osaed.laserengraving.app.processor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import osaed.laserengraving.app.BayerMatrixSize
import androidx.core.graphics.set
import androidx.core.graphics.get
import androidx.core.graphics.createBitmap
import osaed.laserengraving.app.imagRStyleDither
import osaed.laserengraving.app.utils.ImageProcessor.adjustBitmap
import osaed.laserengraving.app.utils.applyJarvis
import osaed.laserengraving.app.utils.applyStucki

object ImageProcessor {
    fun addWhitePaddingToMakeSquare(bitmap: Bitmap, extraPaddingPx: Int = 0): Bitmap {
        val originalWidth = bitmap.width
        val originalHeight = bitmap.height

        val maxSize = maxOf(originalWidth, originalHeight) + extraPaddingPx * 2

        val offsetX = (maxSize - originalWidth) / 2
        val offsetY = (maxSize - originalHeight) / 2

        val outputBitmap = createBitmap(maxSize, maxSize)
        val canvas = Canvas(outputBitmap)
        canvas.drawColor(Color.WHITE) // Fill background with white

        // Draw original bitmap centered
        canvas.drawBitmap(bitmap, offsetX.toFloat(), offsetY.toFloat(), null)

        return outputBitmap
    }


    fun convertToGrayscale(original: Bitmap): Bitmap {
        val width = original.width
        val height = original.height
        val gray = createBitmap(width, height)

        for (x in 0 until width) {
            for (y in 0 until height) {
                val pixel = original[x, y]
                val r = Color.red(pixel)
                val g = Color.green(pixel)
                val b = Color.blue(pixel)
                val grayValue = (0.3 * r + 0.59 * g + 0.11 * b).toInt()
                val newColor = Color.rgb(grayValue, grayValue, grayValue)
                gray[x, y] = newColor
            }
        }
        return gray
    }

    fun applyFloydSteinbergDithering(bitmap: Bitmap, threshold: Int = 128): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        val result = bitmap.copy(Bitmap.Config.ARGB_8888, true)

        // Extract grayscale intensity of each pixel
        val pixels = Array(height) { y ->
            IntArray(width) { x ->
                // Convert pixel to grayscale (simple average or luminosity)
                val color = result[x, y]
                ((0.3 * Color.red(color)) + (0.59 * Color.green(color)) + (0.11 * Color.blue(color))).toInt()
            }
        }

        for (y in 0 until height) {
            for (x in 0 until width) {
                val oldPixel = pixels[y][x].coerceIn(0, 255)
                val newPixel = if (oldPixel > threshold) 255 else 0
                val error = oldPixel - newPixel
                pixels[y][x] = newPixel

                // Distribute error to neighbors (careful with bounds)
                if (x + 1 < width) pixels[y][x + 1] = (pixels[y][x + 1] + error * 7 / 16).coerceIn(0, 255)
                if (x - 1 >= 0 && y + 1 < height) pixels[y + 1][x - 1] = (pixels[y + 1][x - 1] + error * 3 / 16).coerceIn(0, 255)
                if (y + 1 < height) pixels[y + 1][x] = (pixels[y + 1][x] + error * 5 / 16).coerceIn(0, 255)
                if (x + 1 < width && y + 1 < height) pixels[y + 1][x + 1] = (pixels[y + 1][x + 1] + error * 1 / 16).coerceIn(0, 255)
            }
        }

        // Write back binary black or white pixels
        for (y in 0 until height) {
            for (x in 0 until width) {
                val v = pixels[y][x]
                val color = if (v > threshold) Color.WHITE else Color.BLACK
                result[x, y] = color
            }
        }

        return result
    }

    fun applyThreshold(bitmap: Bitmap, threshold: Int = 128): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        val result = bitmap.copy(Bitmap.Config.ARGB_8888, true)

        for (y in 0 until height) {
            for (x in 0 until width) {
                val color = bitmap[x, y]
                val gray = ((0.3 * Color.red(color)) + (0.59 * Color.green(color)) + (0.11 * Color.blue(color))).toInt()
                val bw = if (gray > threshold) Color.WHITE else Color.BLACK
                result[x, y] = bw
            }
        }

        return result
    }

    fun applyOrderedDithering(bitmap: Bitmap, matrixSize: BayerMatrixSize): Bitmap {
        val matrix = getBayerMatrix(matrixSize.size)
        val size = matrix.size

        val width = bitmap.width
        val height = bitmap.height
        val result = bitmap.copy(Bitmap.Config.ARGB_8888, true)

        for (y in 0 until height) {
            for (x in 0 until width) {
                val gray = ((0.3 * Color.red(bitmap[x, y])) +
                        (0.59 * Color.green(bitmap[x, y])) +
                        (0.11 * Color.blue(bitmap[x, y]))).toInt()

                val threshold = matrix[y % size][x % size]
                val color = if (gray > threshold) Color.WHITE else Color.BLACK
                result[x, y] = color
            }
        }

        return result
    }

    fun getBayerMatrix(size: Int): Array<IntArray> {
        return when (size) {
            2 -> arrayOf(
                intArrayOf(0, 2),
                intArrayOf(3, 1)
            ).scaleMatrix(64)

            4 -> arrayOf(
                intArrayOf(0, 8, 2, 10),
                intArrayOf(12, 4, 14, 6),
                intArrayOf(3, 11, 1, 9),
                intArrayOf(15, 7, 13, 5)
            ).scaleMatrix(16)

            8 -> arrayOf(
                intArrayOf(0, 48, 12, 60, 3, 51, 15, 63),
                intArrayOf(32, 16, 44, 28, 35, 19, 47, 31),
                intArrayOf(8, 56, 4, 52, 11, 59, 7, 55),
                intArrayOf(40, 24, 36, 20, 43, 27, 39, 23),
                intArrayOf(2, 50, 14, 62, 1, 49, 13, 61),
                intArrayOf(34, 18, 46, 30, 33, 17, 45, 29),
                intArrayOf(10, 58, 6, 54, 9, 57, 5, 53),
                intArrayOf(42, 26, 38, 22, 41, 25, 37, 21)
            ).scaleMatrix(64)

            16 -> generateBayerMatrix(16)

            else -> throw IllegalArgumentException("Unsupported matrix size: $size")
        }
    }

    fun applyAtkinsonDithering(bitmap: Bitmap): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        val result = bitmap.copy(Bitmap.Config.ARGB_8888, true)

        val pixels = Array(height) { y ->
            IntArray(width) { x ->
                val c = result[x, y]
                ((0.3 * Color.red(c)) + (0.59 * Color.green(c)) + (0.11 * Color.blue(c))).toInt()
            }
        }

        for (y in 0 until height) {
            for (x in 0 until width) {
                val old = pixels[y][x].coerceIn(0, 255)
                val new = if (old > 128) 255 else 0
                val err = (old - new) / 8
                pixels[y][x] = new

                if (x + 1 < width) pixels[y][x + 1] += err
                if (x + 2 < width) pixels[y][x + 2] += err
                if (y + 1 < height) {
                    if (x - 1 >= 0) pixels[y + 1][x - 1] += err
                    pixels[y + 1][x] += err
                    if (x + 1 < width) pixels[y + 1][x + 1] += err
                }
                if (y + 2 < height) {
                    pixels[y + 2][x] += err
                }
            }
        }

        for (y in 0 until height) {
            for (x in 0 until width) {
                val v = pixels[y][x].coerceIn(0, 255)
                result[x, y] = if (v > 128) Color.WHITE else Color.BLACK
            }
        }

        return result
    }
    fun generateBayerMatrix(n: Int): Array<IntArray> {
        if (n == 2) {
            return arrayOf(
                intArrayOf(0, 2),
                intArrayOf(3, 1)
            )
        }

        val prev = generateBayerMatrix(n / 2)
        val result = Array(n) { IntArray(n) }

        for (y in 0 until n / 2) {
            for (x in 0 until n / 2) {
                val base = prev[y][x] * 4
                result[y][x] = base
                result[y][x + n / 2] = base + 2
                result[y + n / 2][x] = base + 3
                result[y + n / 2][x + n / 2] = base + 1
            }
        }

        return result.scaleMatrix(n * n)
    }

    fun Array<IntArray>.scaleMatrix(maxValue: Int): Array<IntArray> {
        val factor = 255f / (maxValue - 1)
        return this.map { row ->
            row.map { (it * factor).toInt() }.toIntArray()
        }.toTypedArray()
    }
    fun adjustBrightness(bitmap: Bitmap, brightness: Int): Bitmap {
        val result = createBitmap(bitmap.width, bitmap.height, bitmap.config!!)

        for (x in 0 until bitmap.width) {
            for (y in 0 until bitmap.height) {
                val pixel = bitmap[x, y]
                val r = (Color.red(pixel) + brightness).coerceIn(0, 255)
                val g = (Color.green(pixel) + brightness).coerceIn(0, 255)
                val b = (Color.blue(pixel) + brightness).coerceIn(0, 255)
                result[x, y] = Color.rgb(r, g, b)
            }
        }

        return result
    }

    fun sharpenImageBlended(bitmap: Bitmap, strength: Int, blendRatio: Float = 0.6f): Bitmap {
        // Constrain blend ratio
        val ratio = blendRatio.coerceIn(0f, 1f)

        // Define sharpening kernel
        val kernel = arrayOf(
            floatArrayOf(0f, -1f, 0f),
            floatArrayOf(-1f, 5f + strength / 40f, -1f),
            floatArrayOf(0f, -1f, 0f)
        )

        val width = bitmap.width
        val height = bitmap.height
        val sharpened = createBitmap(width, height, bitmap.config!!)

        for (x in 1 until width - 1) {
            for (y in 1 until height - 1) {
                var r = 0f
                var g = 0f
                var b = 0f

                for (i in -1..1) {
                    for (j in -1..1) {
                        val pixel = bitmap[x + i, y + j]
                        val weight = kernel[i + 1][j + 1]
                        r += Color.red(pixel) * weight
                        g += Color.green(pixel) * weight
                        b += Color.blue(pixel) * weight
                    }
                }

                val sr = r.toInt().coerceIn(0, 255)
                val sg = g.toInt().coerceIn(0, 255)
                val sb = b.toInt().coerceIn(0, 255)

                sharpened[x, y] = Color.rgb(sr, sg, sb)
            }
        }

        val result = createBitmap(width, height, bitmap.config!!)
        for (x in 0 until width) {
            for (y in 0 until height) {
                val origPixel = bitmap[x, y]
                val sharpPixel = sharpened[x, y]

                val r = (Color.red(origPixel) * (1 - ratio) + Color.red(sharpPixel) * ratio).toInt().coerceIn(
                    0,
                    255
                )
                val g = (Color.green(origPixel) * (1 - ratio) + Color.green(sharpPixel) * ratio).toInt().coerceIn(0, 255)
                val b = (Color.blue(origPixel) * (1 - ratio) + Color.blue(sharpPixel) * ratio).toInt().coerceIn(0, 255)

                result[x, y] = Color.rgb(r, g, b)
            }
        }

        return result
    }
}