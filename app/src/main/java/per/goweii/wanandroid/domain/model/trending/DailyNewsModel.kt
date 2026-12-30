package per.goweii.wanandroid.domain.model.trending

/**
 * 每日热榜资讯领域模型。
 */
data class DailyNewsModel(
    val title: String,
    val url: String,
    val content: String = "",
    val source: String = "",
    val publishTime: String = "",
    val rank: Int? = null,
    val score: String = "",
)
