package com.crayon.web.theme

/**
 * 阅读页排版字号快照。
 *
 * 所有尺寸单位为 CSS px，由宿主按“用户设置阅读字号（sp）× 系统 fontScale”换算并限幅后传入。
 */
data class ReaderTypography(
    val bodySizePx: Float,
    val codeSizePx: Float,
    val gutterPx: Float = 16f,
) {
    init {
        require(bodySizePx > 0f) { "bodySizePx must be positive" }
        require(codeSizePx > 0f) { "codeSizePx must be positive" }
        require(gutterPx >= 0f) { "gutterPx must be non-negative" }
    }

    companion object {
        const val BASE_BODY_SIZE_SP = 17
        const val BASE_CODE_SIZE_SP = 13
        const val DEFAULT_BODY_LINE_HEIGHT = 1.7f
        const val DEFAULT_CODE_LINE_HEIGHT = 1.55f

        /**
         * 根据用户基础字号与系统字体缩放生成安全限幅后的排版参数。
         *
         * @param readerFontSizeSp 用户设置的基础阅读字号（sp，默认 17，限幅 `12..32`）。
         * @param systemFontScale Android `Configuration.fontScale`（限幅 `0.8f..2f`）。
         */
        fun from(readerFontSizeSp: Int, systemFontScale: Float): ReaderTypography {
            val clampedSizeSp = readerFontSizeSp.coerceIn(12, 32)
            val clampedFontScale = systemFontScale.coerceIn(0.8f, 2f)
            val bodyPx = (clampedSizeSp * clampedFontScale).coerceIn(13f, 36f)
            val codePx = (BASE_CODE_SIZE_SP * clampedSizeSp / BASE_BODY_SIZE_SP * clampedFontScale)
                .coerceIn(11f, 28f)
            return ReaderTypography(
                bodySizePx = bodyPx,
                codeSizePx = codePx,
            )
        }
    }
}
