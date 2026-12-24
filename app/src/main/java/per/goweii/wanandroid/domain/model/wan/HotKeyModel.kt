package per.goweii.wanandroid.domain.model.wan

/**
 * 搜索热词领域模型。
 */
data class HotKeyModel(
    val id: Int,
    val name: String,
    val link: String = "",
)
