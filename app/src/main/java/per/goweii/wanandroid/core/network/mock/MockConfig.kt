package per.goweii.wanandroid.core.network.mock

/**
 * 本地接口 Mock 全局运行时开关（仅在 Debug 模式下配合 [MockInterceptor] 使用）。
 */
object MockConfig {

    /** 是否启用本地 Mock 拦截（默认关闭）。 */
    @Volatile
    var enabled: Boolean = false

    /** 命中 Mock 规则时模拟的网络延迟（毫秒），<= 0 表示无延迟。 */
    @Volatile
    var delayMillis: Long = 500L
}
