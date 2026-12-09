package app.nanahower.everday.image

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import app.nanahower.everday.core.Seed
import app.nanahower.everday.ui.ArtImageRenderer
import java.time.LocalDate

/**
 * 每日图片的来源。
 *
 * 多套并行、各有描述性名字（“抽象图形 v1”“必应每日一图”……），
 * 废弃的来源不删除，只是标注“已停用”并保留在列表里。
 */
interface DailyImageSource {

    /** 稳定 id，会写进设置，因此永远不要改。 */
    val id: String

    /** 界面显示的名字。 */
    val displayName: String

    /** 是否需要联网。 */
    val requiresNetwork: Boolean

    /** 是否已废弃：仍保留，但界面上会标注。 */
    val deprecated: Boolean get() = false

    /**
     * 只读本地（内存或磁盘缓存），绝不联网。
     *
     * 用于历史页：翻页时先看有没有缓存，没有就等用户点“加载”。
     */
    fun cached(date: LocalDate): ImageBitmap?

    /**
     * 取某一天的图片，可能联网；取不到时返回 null。必须在 IO 线程调用。
     */
    suspend fun load(date: LocalDate): ImageBitmap?

    /**
     * 图片出处（作者/版权），用于分享图标注；本机生成的图源返回 null。
     *
     * 只读缓存，绝不联网：出处与图片一起保存，加载过一次之后离线也可用。
     */
    fun credit(date: LocalDate): String? = null
}

/** 本地生成的几何抽象画（离线、确定性）。 */
object AbstractImageSource : DailyImageSource {

    override val id: String = "abstract-v1"
    override val displayName: String = "抽象图形 v1"
    override val requiresNetwork: Boolean = false

    override fun cached(date: LocalDate): ImageBitmap = render(date)

    override suspend fun load(date: LocalDate): ImageBitmap = render(date)

    private fun render(date: LocalDate): ImageBitmap =
        ArtImageRenderer.render(Seed.relativeDay(date))
}

/** 把缓存里的一张图变成 [ImageBitmap]，顺便回收临时 Bitmap。 */
internal fun DailyImageCache.bitmapOrNull(date: LocalDate): ImageBitmap? =
    readBitmap(date)?.asImageBitmap()
