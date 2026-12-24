package per.goweii.wanandroid.domain.activation

/**
 * 本地持久化激活记录（用户 ID 与激活码成对绑定，防止换号沿用旧激活态）。
 */
data class ActivationRecord(
    val userId: String,
    val code: String,
)

/**
 * 激活记录本地存储契约。
 */
interface ActivationStore {
    /** 读取本地激活记录；若记录缺失或任一关键字段为空白，返回 `null`。 */
    fun load(): ActivationRecord?

    /** 覆盖写入新的激活记录。 */
    fun save(record: ActivationRecord)

    /** 清空本地保存的所有激活记录。 */
    fun clear()
}
