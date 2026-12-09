package app.nanahower.everday.image

import android.content.Context

/**
 * 图片源注册表。
 *
 * 顺序即设置页的展示顺序；`id` 会写进设置，因此永远不要改。
 * 新增来源只需在这里加一项；废弃来源保留在列表里并标 `deprecated`。
 */
class DailyImageSources(
    context: Context,
    fetcher: HttpFetcher = HttpUrlFetcher(),
) {

    val all: List<DailyImageSource> = listOf(
        AbstractImageSource,
        BingImageSource(DailyImageCache(context, "bing-daily"), fetcher),
        WikimediaImageSource(DailyImageCache(context, "wikimedia-daily"), fetcher),
    )

    val default: DailyImageSource = all.first()

    fun byId(id: String?): DailyImageSource = all.firstOrNull { it.id == id } ?: default
}
