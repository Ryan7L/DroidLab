package per.goweii.wanandroid.feature.reader.preview

import android.content.Context
import android.content.res.Configuration
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import androidx.core.graphics.toColorInt

/**
 * R04 代码预览轻量级语法着色器：
 * 配色与 web-core 中 WebThemeCss 的日/夜间语法色板保持一致，避免超大代码块卡顿。
 */
object CodeSyntaxHighlighter {
    
    /** 语法高亮色板定义。 */
    private data class SyntaxPalette(
        val keyword: Int,
        val string: Int,
        val comment: Int,
        val number: Int,
        val type: Int,
        val annotation: Int,
    )
    
    private val lightPalette = SyntaxPalette(
        keyword = "#A626A4".toColorInt(),
        string = "#50A14F".toColorInt(),
        comment = "#8A8F98".toColorInt(),
        number = "#986801".toColorInt(),
        type = "#2359B1".toColorInt(),
        annotation = "#4078F2".toColorInt(),
    )
    
    private val darkPalette = SyntaxPalette(
        keyword = "#C792EA".toColorInt(),
        string = "#C3E88D".toColorInt(),
        comment = "#8B97AB".toColorInt(),
        number = "#F78C6C".toColorInt(),
        type = "#AEC7FF".toColorInt(),
        annotation = "#82AAFF".toColorInt(),
    )
    
    private val KEYWORDS = setOf(
        "fun", "val", "var", "class", "object", "interface", "enum", "sealed", "data",
        "suspend", "inline", "override", "private", "public", "protected", "internal",
        "open", "abstract", "final", "companion", "constructor", "init", "this", "super",
        "if", "else", "when", "for", "while", "do", "try", "catch", "finally", "throw",
        "return", "break", "continue", "in", "is", "as", "by", "package", "import",
        "true", "false", "null", "void", "static", "new", "extends", "implements",
        "throws", "switch", "case", "default", "const", "let", "function", "async",
        "await", "export", "from", "def", "lambda", "with", "yield", "struct", "impl",
        "fn", "mut", "pub", "match", "use", "mod", "type", "lateinit", "reified",
    )
    
    // 使用数字捕获组索引替代命名分组，兼容 minSdk 24
    private const val GROUP_COMMENT = 1
    private const val GROUP_STRING = 2
    private const val GROUP_ANNOTATION = 3
    private const val GROUP_NUMBER = 4
    private const val GROUP_IDENTIFIER = 5
    
    // 匹配优先级：注释 -> 字符串 -> 注解 -> 数字 -> 标识符，防止注释或字面量内部误着色
    private val TOKEN_REGEX = Regex(
        pattern = """(//[^\n]*|/\*[\s\S]*?\*/|#[^\n]*)|""" +
                """"(?:\\.|[^"\\\n])*"|'(?:\\.|[^'\\\n])*'|`(?:\\.|[^`\\])*`|""" +
                """(@[A-Za-z_][A-Za-z0-9_]*)|""" +
                """(\b0x[0-9a-fA-F_]+\b|\b\d+(?:\.\d+)?[fFdDlL]?\b)|""" +
                """(\b[A-Za-z_][A-Za-z0-9_]*\b)""",
    )
    
    /** 超过该字符数的超大代码块直接返回原文，避免海量 Span 造成排版卡顿。 */
    private const val MAX_HIGHLIGHT_LENGTH = 80_000
    
    /** 按当前日/夜间模式为代码文本施加轻量语法着色。 */
    fun highlight(context: Context, code: String): CharSequence {
        if (code.isEmpty() || code.length > MAX_HIGHLIGHT_LENGTH) return code
        
        val isDark =
            (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                    Configuration.UI_MODE_NIGHT_YES
        
        val palette = if (isDark) darkPalette else lightPalette
        val builder = SpannableStringBuilder(code)
        
        for (match in TOKEN_REGEX.findAll(code)) {
            val start = match.range.first
            val end = match.range.last + 1
            
            fun setColor(color: Int) {
                builder.setSpan(
                    ForegroundColorSpan(color),
                    start,
                    end,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                )
            }
            
            when {
                match.groups[GROUP_COMMENT] != null -> {
                    setColor(palette.comment)
                    builder.setSpan(
                        StyleSpan(Typeface.ITALIC),
                        start,
                        end,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                    )
                }
                
                match.groups[GROUP_STRING] != null -> {
                    setColor(palette.string)
                }
                
                match.groups[GROUP_ANNOTATION] != null -> {
                    setColor(palette.annotation)
                }
                
                match.groups[GROUP_NUMBER] != null -> {
                    setColor(palette.number)
                }
                
                match.groups[GROUP_IDENTIFIER] != null -> {
                    val word = match.value
                    when {
                        word in KEYWORDS -> setColor(palette.keyword)
                        // PascalCase 标识符按类型名着色（排除全大写常量）
                        word.first().isUpperCase() && word.any { it.isLowerCase() } -> setColor(
                            palette.type
                        )
                    }
                }
            }
        }
        
        return builder
    }
}
