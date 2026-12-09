package app.nanahower.everday.image

import androidx.compose.ui.graphics.ImageBitmap
import app.nanahower.everday.ui.ArtImageRenderer
import java.time.LocalDate

/**
 * 每日图片的来源。
 *
 * 与旧版的区别：不再是“版本号递增”的单一算法，而是**多套并行的算法**，
 * 各自有描述性名字（例如“抽象图形 v1”“必应每日一图”）。
 * 废弃的来源不会删除，只是用户不再选它。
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
     * 取某一天的图片；取不到时返回 null。
     *
     * 实现里可能联网，因此必须在 IO 线程调用。
     */
    suspend fun load(date: LocalDate, seed: Long): ImageBitmap?
}

/** 本地生成的几何抽象画（离线、确定性）。 */
object AbstractImageSource : DailyImageSource {
    override val id: String = "abstract-v1"
    override val displayName: String = "抽象图形 v1"
    override val requiresNetwork: Boolean = false

    override suspend fun load(date: LocalDate, seed: Long): ImageBitmap = ArtImageRenderer.render(seed)
}

object DailyImageSources {

    /** 全部来源，含已废弃的。顺序即设置页的显示顺序。 */
    val all: List<DailyImageSource> = listOf(AbstractImageSource)

    val default: DailyImageSource = AbstractImageSource

    fun byId(id: String?): DailyImageSource = all.firstOrNull { it.id == id } ?: default
}
