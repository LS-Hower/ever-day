package app.nanahower.everday.core

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 每日图片 v1：几何抽象画。
 *
 * 设计目标：
 * - 同一种子逐像素一致，不依赖时间、设备或运行环境；
 * - 相邻日期的图片明显不同（种子先过 splitmix64）；
 * - 看起来像一张“画”：有限色板、明确的形状边界，而不是一片模糊噪声。
 *
 * 返回 ARGB 像素数组，长度为 size * size。尺寸是算法的一部分：
 * 噪点按像素坐标计算，因此不同尺寸会得到不同结果——调用方必须固定尺寸。
 */
object ArtImageV1 {

    const val VERSION = 1
    const val DEFAULT_SIZE = 1024

    private const val EDGE_FEATHER = 0.0025 // 归一化坐标下的边缘柔化，避免锯齿
    private const val GRAIN_STRENGTH = 7.0

    fun render(seed: Long, size: Int = DEFAULT_SIZE): IntArray {
        require(size > 0) { "size must be positive" }

        val random = SplitMix64(Seed.hash(seed))

        val baseHue = random.nextDouble()
        val palette = Palette(
            background = hsv(baseHue, 0.10 + random.nextDouble() * 0.12, 0.96),
            ground = hsv(baseHue, 0.55 + random.nextDouble() * 0.35, 0.55 + random.nextDouble() * 0.25),
            accent = hsv((baseHue + 0.40 + random.nextDouble() * 0.20) % 1.0, 0.65 + random.nextDouble() * 0.30, 0.85 + random.nextDouble() * 0.12),
            deep = hsv((baseHue + 0.72 + random.nextDouble() * 0.16) % 1.0, 0.45 + random.nextDouble() * 0.30, 0.28 + random.nextDouble() * 0.18),
            second = hsv((baseHue + 0.18 + random.nextDouble() * 0.14) % 1.0, 0.70 + random.nextDouble() * 0.25, 0.72 + random.nextDouble() * 0.20),
        )

        val backgroundAngle = random.nextDouble() * Math.PI
        val shapes = buildShapes(random, palette)

        val pixels = IntArray(size * size)
        val inverse = if (size == 1) 0.0 else 1.0 / (size - 1)
        val dirX = cos(backgroundAngle)
        val dirY = sin(backgroundAngle)

        for (y in 0 until size) {
            val v = y * inverse
            for (x in 0 until size) {
                val u = x * inverse

                val projection = ((u - 0.5) * dirX + (v - 0.5) * dirY) + 0.5
                val color = mix(palette.background, palette.ground, projection.coerceIn(0.0, 1.0) * 0.85)

                val shaded = paintShapes(shapes, u, v, color)
                pixels[y * size + x] = applyGrain(shaded, seed, x, y)
            }
        }
        return pixels
    }

    private class Palette(
        val background: Rgb,
        val ground: Rgb,
        val accent: Rgb,
        val deep: Rgb,
        val second: Rgb,
    ) {
        fun color(index: Int): Rgb = when (index) {
            0 -> background
            1 -> accent
            2 -> deep
            else -> second
        }
    }

    private sealed class Shape(val color: Rgb, val alpha: Double) {
        abstract fun distance(u: Double, v: Double): Double

        class Circle(val cx: Double, val cy: Double, val radius: Double, color: Rgb, alpha: Double) :
            Shape(color, alpha) {
            override fun distance(u: Double, v: Double): Double {
                val dx = u - cx
                val dy = v - cy
                return sqrt(dx * dx + dy * dy) - radius
            }
        }

        class Ring(val cx: Double, val cy: Double, val radius: Double, val thickness: Double, color: Rgb, alpha: Double) :
            Shape(color, alpha) {
            override fun distance(u: Double, v: Double): Double {
                val dx = u - cx
                val dy = v - cy
                return abs(sqrt(dx * dx + dy * dy) - radius) - thickness
            }
        }

        class Box(
            val cx: Double,
            val cy: Double,
            val halfWidth: Double,
            val halfHeight: Double,
            val angle: Double,
            color: Rgb,
            alpha: Double,
        ) : Shape(color, alpha) {
            private val cosA = cos(-angle)
            private val sinA = sin(-angle)

            override fun distance(u: Double, v: Double): Double {
                val dx = u - cx
                val dy = v - cy
                val localX = dx * cosA - dy * sinA
                val localY = dx * sinA + dy * cosA
                val qx = abs(localX) - halfWidth
                val qy = abs(localY) - halfHeight
                return min(max(qx, qy), 0.0) + sqrt(max(qx, 0.0) * max(qx, 0.0) + max(qy, 0.0) * max(qy, 0.0))
            }
        }

        class Wedge(
            val cx: Double,
            val cy: Double,
            val angle: Double,
            val spread: Double,
            color: Rgb,
            alpha: Double,
        ) : Shape(color, alpha) {
            private val dirX = cos(-angle)
            private val dirY = sin(-angle)

            override fun distance(u: Double, v: Double): Double {
                val dx = u - cx
                val dy = v - cy
                val localX = dx * dirX - dy * dirY
                val localY = dx * dirY + dy * dirX
                // 用半平面近似一个楔形：位于中轴线一侧且足够远
                return max(-localY - 0.02, abs(localX) - spread)
            }
        }
    }

    private fun buildShapes(random: SplitMix64, palette: Palette): List<Shape> {
        val shapes = ArrayList<Shape>(5)

        val bigCircle = Shape.Circle(
            cx = 0.18 + random.nextDouble() * 0.64,
            cy = 0.18 + random.nextDouble() * 0.64,
            radius = 0.20 + random.nextDouble() * 0.22,
            color = palette.accent,
            alpha = 0.92,
        )
        shapes += bigCircle

        if (random.nextDouble() < 0.8) {
            shapes += Shape.Ring(
                cx = bigCircle.cx,
                cy = bigCircle.cy,
                radius = bigCircle.radius + 0.06 + random.nextDouble() * 0.10,
                thickness = 0.008 + random.nextDouble() * 0.012,
                color = palette.deep,
                alpha = 0.85,
            )
        }

        shapes += Shape.Box(
            cx = 0.20 + random.nextDouble() * 0.60,
            cy = 0.20 + random.nextDouble() * 0.60,
            halfWidth = 0.10 + random.nextDouble() * 0.22,
            halfHeight = 0.04 + random.nextDouble() * 0.16,
            angle = random.nextDouble() * Math.PI,
            color = palette.second,
            alpha = 0.85,
        )

        shapes += Shape.Wedge(
            cx = random.nextDouble(),
            cy = random.nextDouble(),
            angle = random.nextDouble() * Math.PI,
            spread = 0.28 + random.nextDouble() * 0.30,
            color = palette.deep,
            alpha = 0.55,
        )

        repeat(1 + random.nextInt(2)) {
            shapes += Shape.Circle(
                cx = random.nextDouble(),
                cy = random.nextDouble(),
                radius = 0.04 + random.nextDouble() * 0.10,
                color = palette.color(random.nextInt(4)),
                alpha = 0.90,
            )
        }

        return shapes
    }

    private fun paintShapes(shapes: List<Shape>, u: Double, v: Double, base: Rgb): Rgb {
        var color = base
        for (shape in shapes) {
            val distance = shape.distance(u, v)
            if (distance >= EDGE_FEATHER) continue
            val coverage = ((EDGE_FEATHER - distance) / EDGE_FEATHER).coerceIn(0.0, 1.0) * shape.alpha
            color = mix(color, shape.color, coverage)
        }
        return color
    }

    private fun applyGrain(color: Rgb, seed: Long, x: Int, y: Int): Int {
        val noise = (grain(seed, x, y) - 0.5) * GRAIN_STRENGTH
        return argb(color.r + noise, color.g + noise, color.b + noise)
    }

    private class Rgb(val r: Double, val g: Double, val b: Double)

    private fun mix(a: Rgb, b: Rgb, t: Double): Rgb {
        val clamped = t.coerceIn(0.0, 1.0)
        return Rgb(
            r = a.r + (b.r - a.r) * clamped,
            g = a.g + (b.g - a.g) * clamped,
            b = a.b + (b.b - a.b) * clamped,
        )
    }

    private fun hsv(h: Double, s: Double, v: Double): Rgb {
        val k = h * 6.0
        fun channel(offset: Int): Double {
            val t = (offset + k) % 6.0
            val f = max(0.0, min(1.0, min(t, 4.0 - t)))
            return 255.0 * v * (1.0 - s * f)
        }
        return Rgb(channel(5), channel(3), channel(1))
    }

    /** 与坐标相关的确定性噪声，取值 [0, 1)。 */
    private fun grain(seed: Long, x: Int, y: Int): Double {
        var z = seed xor (x.toLong() * 0x9E3779B97F4A7C15uL.toLong()) xor (y.toLong() * 0xBF58476D1CE4E5B9uL.toLong())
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
