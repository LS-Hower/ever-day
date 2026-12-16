package app.nanahower.everday.core

import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/**
 * 把若干个种子的渲染结果导出成 PNG，便于人工检查“抽象画”是否成立。
 *
 * 不是断言型测试，产物写到 build/samples/，不进入版本库。
 */
class ArtImageSampleTest {

    @Test
    fun `dump sample images for eyeballing`() {
        val dir = File("build/samples").apply { mkdirs() }
        val size = 384

        listOf(-6L, -1L, 0L, 1L, 6L, 30L).forEach { seed ->
            writePng(ArtImageV1.render(seed, size), size, File(dir, "art-seed-$seed.png"))
        }

        // 文档用的缩小版：2026-12-12 / 12-16 / 12-20 对应种子 -4 / 0 / 4
        listOf(-4L, 0L, 4L).forEach { seed ->
            writePng(ArtImageV1.render(seed, 256), 256, File(dir, "readme-seed-$seed.png"))
        }
    }

    private fun writePng(pixels: IntArray, size: Int, file: File) {
        val image = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
        image.setRGB(0, 0, size, size, pixels, 0, size)
        ImageIO.write(image, "png", file)
        assertTrue(file.exists())
        println("wrote ${file.absolutePath}")
    }
}
