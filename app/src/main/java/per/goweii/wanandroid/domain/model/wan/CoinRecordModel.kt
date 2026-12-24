package per.goweii.wanandroid.domain.model.wan

/**
 * 个人积分明细领域模型。
 */
data class CoinRecordModel(
    val id: Int,
    val coinCount: Int,
    val title: String,
    val time: String,
    val desc: String,
)
