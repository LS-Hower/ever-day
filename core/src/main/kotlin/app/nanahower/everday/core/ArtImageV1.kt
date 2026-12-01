package app.nanahower.everday.core

import kotlin.math.min
import kotlin.math.sqrt

/**
 * 每日图片 v1：抽象画。
 *
 * 只依赖种子，不依赖时间、设备或运行环境；同一 (版本, 种子) 必须逐像素一致。
 * 返回 ARGB 像素数组，长度为 size * size。Android 侧把它解码为 Bitmap。
 */
object ArtImageV1 {

    const val VERSION = 1
    const val DEFAULT_SIZE = 1024

    private class Blob(
        val cx: Double,
        val cy: Double,
        val radius: Double,
        val red: Double,
        val green: Double,
        val blue: Double,
        val strength: Double,
    )

    fun render(seed: Long, size: Int = DEFAULT_SIZE): IntArray {
        require(size > 0) { "size must be positive" }

        val random = SplitMix64(Seed.hash(seed))

        val hueA = random.nextDouble()
        val hueB = (hueA + 0.15 + random.nextDouble() * 0.7) % 1.0
        val top = Hsv(hueA, 0.30 + random.nextDouble() * 0.25, 0.88)
        val bottom = Hsv(hueB, 0.45 + random.nextDouble() * 0.30, 0.52)

        val blobCount = 3 + random.nextInt(4)
        val blobs = ArrayList<Blob>(blobCount)
        repeat(blobCount) {
            val hue = random.nextDouble()
            val color = Hsv(hue, 0.55 + random.nextDouble() * 0.45, 0.70 + random.nextDouble() * 0.30)
            blobs += Blob(
                cx = random.nextDouble(),
                cy = random.nextDouble(),
                radius = 0.10 + random.nextDouble() * 0.40,
                red = color.red(),
                green = color.green(),
                blue = color.blue(),
                strength = 0.35 + random.nextDouble() * 0.45,
            )
        }

        val grainSeed = random.nextLong()
        val pixels = IntArray(size * size)
        val inverse = if (size == 1) 0.0 else 1.0 / (size - 1)

        for (y in 0 until size) {
            val v = y * inverse
            val baseR = top.red() + (bottom.red() - top.red()) * v
            val baseG = top.green() + (bottom.green() - top.green()) * v
            val baseB = top.blue() + (bottom.blue() - top.blue()) * v

            for (x in 0 until size) {
                val u = x * inverse
                var r = baseR
                var g = baseG
                var b = baseB

                for (blob in blobs) {
                    val dx = u - blob.cx
                    val dy = v - blob.cy
                    val distance = sqrt(dx * dx + dy * dy)
                    val falloff = 1.0 - min(1.0, distance / blob.radius)
                    if (falloff > 0.0) {
                        val weight = falloff * falloff * blob.strength
                        r += (blob.red - r) * weight
                        g += (blob.green - g) * weight
                        b += (blob.blue - b) * weight
                    }
                }

                val grain = (grain(grainSeed, x, y) - 0.5) * 14.0
                r += grain
                g += grain
                b += grain

                pixels[y * size + x] = argb(r, g, b)
            }
        }
        return pixels
    }

    private class Hsv(val h: Double, val s: Double, val v: Double) {
        fun red(): Double = channel(5)
        fun green(): Double = channel(3)
        fun blue(): Double = channel(1)

        private fun channel(offset: Int): Double {
            val k = (offset + h * 6.0) % 6.0
            val f = kotlin.math.max(0.0, kotlin.math.min(1.0, kotlin.math.min(k, 4.0 - k)))
            return 255.0 * v * (1.0 - s * f)
        }
    }

    /** 与坐标相关的确定性噪声，取值 [0, 1)。 */
    private fun grain(grainSeed: Long, x: Int, y: Int): Double {
        var z = grainSeed xor (x.toLong() * 0x9E3779B97F4A7C15uL.toLong()) xor (y.toLong() * 0xBF58476D1CE4E5B9uL.toLong())
        z = (z xor (z ushr 33)) * 0xC2B2AE3D27D4EB4FuL.toLong()
        z = (z xor (z ushr 29)) * 0x165667B19E3779F9uL.toLong()
        z = z xor (z ushr 32)
        return (z ushr 11) * (1.0 / (1L shl 53))
    }

    private fun argb(r: Double, g: Double, b: Double): Int {
        val red = r.coerceIn(0.0, 255.0).toInt()
        val green = g.coerceIn(0.0, 255.0).toInt()
        val blue = b.coerceIn(0.0, 255.0).toInt()
        return (0xFF shl 24) or (red shl 16) or (green shl 8) or blue
    }
}
