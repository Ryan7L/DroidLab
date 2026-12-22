package com.crayon.web.theme

import androidx.annotation.ColorInt
import java.util.Locale

/**
 * 主题语义到 CSS 的通用映射。
 *
 * 仅用于本地阅读页模板；浏览器模式加载的原网页不注入任何主题 CSS。
 */
object WebThemeCss {

    /** 将 Android ARGB [ColorInt] 转换为 `#RRGGBB` 十六进制 CSS 色值（丢弃 alpha 通道）。 */
    fun toCssHex(@ColorInt color: Int): String =
        String.format(Locale.US, "#%06X", 0xFFFFFF and color)

    /** 生成阅读页完整内联 CSS（含 Material 语义变量、语法高亮色板与排版样式）。 */
    fun readerDocumentCss(theme: WebTheme, typography: ReaderTypography): String {
        val colors = theme.colors
        val scheme = if (theme.isDark) "dark" else "light"
        val syntax = if (theme.isDark) DARK_SYNTAX else LIGHT_SYNTAX
        return """
            :root {
              color-scheme: $scheme;
              --web-surface: ${toCssHex(colors.surface)};
              --web-on-surface: ${toCssHex(colors.onSurface)};
              --web-surface-container-low: ${toCssHex(colors.surfaceContainerLow)};
              --web-surface-container: ${toCssHex(colors.surfaceContainer)};
              --web-on-surface-variant: ${toCssHex(colors.onSurfaceVariant)};
              --web-primary: ${toCssHex(colors.primary)};
              --web-on-primary: ${toCssHex(colors.onPrimary)};
              --web-primary-container: ${toCssHex(colors.primaryContainer)};
              --web-on-primary-container: ${toCssHex(colors.onPrimaryContainer)};
              --web-outline-variant: ${toCssHex(colors.outlineVariant)};
              --reader-body-size: ${typography.bodySizePx}px;
              --reader-code-size: ${typography.codeSizePx}px;
              --reader-gutter: ${typography.gutterPx}px;
              ${syntax.toCssVariables()}
            }
            * { box-sizing: border-box; }
            html {
              margin: 0;
              padding: 0;
              background-color: var(--web-surface);
              color-scheme: $scheme;
              -webkit-text-size-adjust: 100%;
              text-size-adjust: 100%;
            }
            body {
              margin: 0;
              padding: 0;
              background-color: var(--web-surface);
              color: var(--web-on-surface);
              font-family: "Noto Sans SC", "Noto Sans CJK SC", Roboto, sans-serif;
              font-size: var(--reader-body-size);
              line-height: ${ReaderTypography.DEFAULT_BODY_LINE_HEIGHT};
              word-break: break-word;
              overflow-wrap: anywhere;
              -webkit-tap-highlight-color: transparent;
            }
            .reader-shell {
              width: 100%;
              max-width: 720px;
              margin: 0 auto;
              padding: 24px var(--reader-gutter) 112px;
            }
            .reader-header {
              margin: 0 0 24px;
              padding: 0 0 16px;
              border-bottom: 1px solid var(--web-outline-variant);
            }
            .reader-title {
              margin: 0 0 12px;
              color: var(--web-on-surface);
              font-size: 1.62em;
              line-height: 1.32;
              font-weight: 600;
              letter-spacing: -0.01em;
            }
            .reader-meta {
              margin: 0;
              color: var(--web-on-surface-variant);
              font-size: 0.76em;
              line-height: 1.5;
              font-weight: 400;
            }
            .reader-meta span + span::before { content: " · "; }
            .reader-content > :first-child { margin-top: 0; }
            .reader-content > :last-child { margin-bottom: 0; }
            .reader-content p { margin: 0 0 1.1em; }
            .reader-content h1, .reader-content h2, .reader-content h3,
            .reader-content h4, .reader-content h5, .reader-content h6 {
              margin: 1.45em 0 0.65em;
              color: var(--web-on-surface);
              font-weight: 600;
              line-height: 1.35;
              letter-spacing: -0.005em;
              scroll-margin-top: 16px;
            }
            .reader-content h1 { font-size: 1.45em; }
            .reader-content h2 { font-size: 1.3em; }
            .reader-content h3 { font-size: 1.16em; }
            .reader-content h4, .reader-content h5, .reader-content h6 { font-size: 1.02em; }
            .reader-content a {
              color: var(--web-primary);
              text-decoration: underline;
              text-decoration-thickness: 1px;
              text-underline-offset: 2px;
            }
            .reader-content strong, .reader-content b { font-weight: 600; }
            .reader-content ul, .reader-content ol {
              margin: 0 0 1.15em;
              padding-left: 1.5em;
            }
            .reader-content li { margin: 0.32em 0; }
            .reader-content blockquote {
              margin: 1.35em 0;
              padding: 10px 14px;
              border-left: 3px solid var(--web-primary);
              border-radius: 0 8px 8px 0;
              background-color: var(--web-surface-container-low);
              color: var(--web-on-surface-variant);
            }
            .reader-content blockquote > :last-child { margin-bottom: 0; }
            .reader-content hr {
              margin: 24px 0;
              border: 0;
              border-top: 1px solid var(--web-outline-variant);
            }
            .reader-content img {
              display: block;
              max-width: 100%;
              height: auto;
              margin: 12px auto;
              border-radius: 8px;
              background-color: var(--web-surface-container-low);
            }
            .reader-content figure { margin: 16px 0; }
            .reader-content figcaption {
              margin-top: 6px;
              color: var(--web-on-surface-variant);
              font-size: 0.78em;
              text-align: center;
            }
            .reader-content table {
              display: block;
              width: max-content;
              max-width: 100%;
              margin: 16px 0;
              border-collapse: collapse;
              overflow-x: auto;
              color: var(--web-on-surface);
              font-size: 0.9em;
            }
            .reader-content th, .reader-content td {
              min-width: 72px;
              padding: 8px 10px;
              border: 1px solid var(--web-outline-variant);
              text-align: left;
              vertical-align: top;
            }
            .reader-content th {
              background-color: var(--web-surface-container);
              font-weight: 600;
            }
            .reader-content pre {
              margin: 16px 0;
              padding: 14px 16px;
              overflow-x: auto;
              border: 1px solid var(--web-outline-variant);
              border-radius: 12px;
              background-color: var(--web-surface-container);
              color: var(--web-on-surface);
              font-family: "JetBrains Mono", ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
              font-size: var(--reader-code-size);
              line-height: ${ReaderTypography.DEFAULT_CODE_LINE_HEIGHT};
              tab-size: 4;
            }
            .reader-content pre code {
              display: block;
              min-width: max-content;
              padding: 0;
              border: 0;
              border-radius: 0;
              background: transparent;
              color: inherit;
              font: inherit;
              white-space: pre;
            }
            .reader-content :not(pre) > code {
              padding: 2px 6px;
              border-radius: 6px;
              background-color: var(--web-primary-container);
              color: var(--web-on-primary-container);
              font-family: "JetBrains Mono", ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
              font-size: 0.88em;
            }
            .reader-code-block { margin: 16px 0; }
            .reader-code-block pre { margin: 0; border-radius: 0 0 12px 12px; border-top: 0; }
            .reader-code-head {
              display: flex;
              align-items: center;
              justify-content: space-between;
              min-height: 32px;
              padding: 4px 8px 4px 14px;
              border: 1px solid var(--web-outline-variant);
              border-radius: 12px 12px 0 0;
              background-color: var(--web-surface-container);
              color: var(--web-on-surface-variant);
              font-size: 12px;
              line-height: 1.4;
            }
            .reader-code-actions {
              display: inline-flex;
              align-items: center;
              gap: 4px;
            }
            .reader-code-action,
            .reader-copy-button {
              min-height: 28px;
              padding: 0 8px;
              border: 0;
              border-radius: 8px;
              background: transparent;
              font: inherit;
              font-weight: 500;
              cursor: pointer;
            }
            .reader-code-action {
              color: var(--web-on-surface-variant);
            }
            .reader-copy-button {
              color: var(--web-primary);
            }
            .reader-code-action:active,
            .reader-copy-button:active { background-color: var(--web-primary-container); }
            ::selection {
              background-color: var(--web-primary-container);
              color: var(--web-on-primary-container);
            }
        """.trimIndent()
    }

    private data class SyntaxColors(
        val keyword: String,
        val string: String,
        val comment: String,
        val number: String,
        val title: String,
        val variable: String,
        val meta: String,
    ) {
        fun toCssVariables(): String = """
            --reader-code-keyword: $keyword;
            --reader-code-string: $string;
            --reader-code-comment: $comment;
            --reader-code-number: $number;
            --reader-code-title: $title;
            --reader-code-variable: $variable;
            --reader-code-meta: $meta;
        """.trimIndent()
    }

    private val LIGHT_SYNTAX = SyntaxColors(
        keyword = "#A626A4",
        string = "#50A14F",
        comment = "#8A8F98",
        number = "#986801",
        title = "#2359B1",
        variable = "#C18401",
        meta = "#4078F2",
    )

    private val DARK_SYNTAX = SyntaxColors(
        keyword = "#C792EA",
        string = "#C3E88D",
        comment = "#8B97AB",
        number = "#F78C6C",
        title = "#AEC7FF",
        variable = "#FFCB6B",
        meta = "#82AAFF",
    )
}
