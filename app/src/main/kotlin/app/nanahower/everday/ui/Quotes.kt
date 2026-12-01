package app.nanahower.everday.ui

/**
 * 占位文案库。
 *
 * 真正的每日一句话库在实现 quote v2 之前先放在这里；按需求 §5.4，文案库内容一变
 * 就意味着新的算法版本，届时需要按版本冻结。
 */
internal object PlaceholderQuotes {
    val all: List<String> = listOf(
        "把今天过成值得记住的一天。",
        "慢一点也没关系。",
        "连续不是天赋，是选择。",
        "今天也在这里。",
        "小事做久了，就成了自己的形状。",
    )
}
