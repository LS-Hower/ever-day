package app.nanahower.everday.ui

import androidx.compose.ui.graphics.ImageBitmap

/**
 * 首页上的一张图：某个图源在某一天的加载结果。
 */
data class SourceImage(
    val sourceId: String,
    val name: String,
    val requiresNetwork: Boolean,
    val state: ImageLoadState = ImageLoadState.Idle,
    val image: ImageBitmap? = null,
    val credit: String? = null,
)
