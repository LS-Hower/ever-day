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

    /**
     * 把设置里保存的 id 列表解析成图源对象：过滤未知 id、去重，
     * 并保持注册表里的顺序；一个都不剩时退回默认图源。
     */
    fun resolveEnabled(ids: List<String>): List<DailyImageSource> {
        val wanted = ids.toSet()
        val resolved = all.filter { it.id in wanted }
        return resolved.ifEmpty { listOf(default) }
    }
}
