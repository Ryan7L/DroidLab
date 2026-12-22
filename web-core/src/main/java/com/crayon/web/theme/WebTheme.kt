package com.crayon.web.theme

import android.content.Context
import androidx.annotation.ColorInt

/**
 * 宿主应用解析出的 Material 语义色快照。
 *
 * `web-core` 不依赖任何业务应用资源或 Material 库，仅消费这组纯色值 token。
 */
data class WebThemeColors(
    @get:ColorInt val surface: Int,
    @get:ColorInt val onSurface: Int,
    @get:ColorInt val surfaceContainerLow: Int,
    @get:ColorInt val surfaceContainer: Int,
    @get:ColorInt val onSurfaceVariant: Int,
    @get:ColorInt val primary: Int,
    @get:ColorInt val onPrimary: Int,
    @get:ColorInt val primaryContainer: Int,
    @get:ColorInt val onPrimaryContainer: Int,
    @get:ColorInt val outlineVariant: Int,
)

/**
 * Web 页面渲染主题快照（含日/夜间标识与语义色板）。
 */
data class WebTheme(
    val isDark: Boolean,
    val colors: WebThemeColors,
)

/**
 * 宿主主题适配入口。
 *
 * 实现应从当前页面带 `ThemeOverlay` 的 Activity Context 解析色值，而非 Application Context。
 */
fun interface WebThemeSource {
    fun resolve(context: Context): WebTheme
}
