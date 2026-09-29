package com.ryan.wanandroid.domain.model

/**
 * 远程主题配置的运行时持有者（不持久化）。
 *
 * ThemeModel 是服务端下发的节假日配置（皮肤 + 置灰 + 首页标题/背景等），
 * 由 MainViewModel 拉取后写入此处，供 UI 层读取。
 *
 * **不持久化**：`enableAtNow` 是实时根据日期段计算的，持久化会保存过期状态。
 * 冷启动后短暂使用 [DEFAULT]，等 `getConfig()` 返回后自动更新。
 *
 * 与 [com.ryan.dev.utils.ThemeManager]（用户偏好：皮肤+日夜）和
 * [com.ryan.dev.utils.GrayFilterManager]（置灰）职责不同，互不依赖。
 */
object ThemeConfig {

    /** 当前生效的远程配置。冷启动为 [ThemeConfigModel.DEFAULT]，网络返回后更新。 */
    @Volatile
    var current: ThemeConfigModel = ThemeConfigModel.DEFAULT
}
