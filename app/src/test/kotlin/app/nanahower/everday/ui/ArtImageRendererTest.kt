package app.nanahower.everday.ui

import androidx.compose.ui.graphics.asAndroidBitmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 图片渲染的集成测试：核心算法在 :core 已经测过，这里验证 Android 侧的尺寸与缓存行为。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ArtImageRendererTest {

    @Test
    fun `renders at the canonical size`() {
        val image = ArtImageRenderer.render(seed = -6L).asAndroidBitmap()

        assertEquals(ArtImageRenderer.CANONICAL_SIZE, image.width)
        assertEquals(ArtImageRenderer.CANONICAL_SIZE, image.height)
        assertEquals(1024, ArtImageRenderer.CANONICAL_SIZE)
    }

    @Test
    fun `different seeds produce different pixels`() {
        val first = ArtImageRenderer.render(seed = -6L).asAndroidBitmap()
        val second = ArtImageRenderer.render(seed = -5L).asAndroidBitmap()

        val firstPixels = IntArray(first.width)
        val secondPixels = IntArray(second.width)
        first.getPixels(firstPixels, 0, first.width, 0, 0, first.width, 1)
        second.getPixels(secondPixels, 0, second.width, 0, 0, second.width, 1)

        assertNotEquals(firstPixels.toList(), secondPixels.toList())
    }

    @Test
    fun `same seed is cached and reused`() {
        val first = ArtImageRenderer.render(seed = 42L).asAndroidBitmap()
        val second = ArtImageRenderer.render(seed = 42L).asAndroidBitmap()

        assertEquals(first, second)
    }
}
