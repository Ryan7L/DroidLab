package per.goweii.wanandroid.feature.reader.preview

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.DrawableCompat
import androidx.core.view.MenuItemCompat
import androidx.core.view.WindowCompat
import androidx.core.view.doOnPreDraw
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import per.goweii.refactory.base.BaseBindingActivity
import per.goweii.refactory.ext.applySystemBarsPadding
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.core.ui.toast.ToastMaker
import per.goweii.wanandroid.databinding.ActivityCodePreviewBinding
import kotlin.math.roundToInt

/**
 * 代码全屏预览页：
 * 支持左侧行号、轻量语法着色、横向滚动/自动换行切换、字号步进（11~22sp）与一键复制。
 */
class CodePreviewActivity : BaseBindingActivity<ActivityCodePreviewBinding>(ActivityCodePreviewBinding::inflate) {

    override val enableEdgeToEdgeByDefault: Boolean = true
    override val applyDefaultBottomSystemBarInset: Boolean = false

    private var payloadKey: Long = INVALID_KEY
    private var rawCode: String = ""
    private var lineCount: Int = 1
    private var isWordWrap: Boolean = false
    private var fontSizeSp: Int = DEFAULT_FONT_SIZE_SP

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val surfaceBg = themeColor(com.google.android.material.R.attr.colorSurface)
        val isLightSurface = ColorUtils.calculateLuminance(surfaceBg) > 0.5
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = isLightSurface
            isAppearanceLightNavigationBars = isLightSurface
        }
    }

    override fun applyInsets() {
        binding.appBar.applySystemBarsPadding(left = true, top = true, right = true)
        binding.llCodeBody.applySystemBarsPadding(left = true, right = true)
        binding.llBottomDock.applySystemBarsPadding(left = true, right = true, bottom = true)
    }

    override fun initView(savedInstanceState: Bundle?) {
        payloadKey = intent.getLongExtra(EXTRA_PAYLOAD_KEY, INVALID_KEY)
        val payload = ReaderPreviewPayloadStore.getCode(payloadKey)
            ?: intent.getStringExtra(EXTRA_CODE_FALLBACK)?.let { fallbackCode ->
                ReaderPreviewPayloadStore.CodePayload(
                    code = fallbackCode,
                    language = intent.getStringExtra(EXTRA_LANGUAGE_FALLBACK),
                    sectionTitle = intent.getStringExtra(EXTRA_SECTION_FALLBACK),
                    articleTitle = intent.getStringExtra(EXTRA_ARTICLE_TITLE_FALLBACK),
                )
            }

        if (payload == null || payload.code.isBlank()) {
            finish()
            return
        }

        rawCode = normalizeLineEndings(payload.code)
        lineCount = rawCode.count { it == '\n' } + 1

        setupHeader(payload)
        setupToolbar()
        setupBottomDock()
        setupBackHandling()
        applyFontSize()
        renderCode()
        applyWrapMode()
    }

    override fun onDestroy() {
        if (isFinishing && payloadKey != INVALID_KEY) {
            ReaderPreviewPayloadStore.removeCode(payloadKey)
        }
        super.onDestroy()
    }

    private fun setupHeader(payload: ReaderPreviewPayloadStore.CodePayload) {
        val displayLanguage = formatLanguageName(payload.language)
        val fileTitle = inferFileTitle(payload.language, payload.sectionTitle)
        binding.tvCodeFilename.text = fileTitle

        val sectionHint = payload.sectionTitle?.takeIf { it.isNotBlank() && it != fileTitle }
        binding.tvCodeMeta.text = if (sectionHint != null) {
            getString(R.string.code_preview_meta_with_hint_format, displayLanguage, lineCount, sectionHint)
        } else {
            getString(R.string.code_preview_meta_format, displayLanguage, lineCount)
        }

        val articleTitle = payload.articleTitle?.trim().orEmpty()
        if (articleTitle.isNotEmpty()) {
            binding.tvArticleSource.isVisible = true
            binding.tvArticleSource.text = getString(R.string.code_preview_source_format, articleTitle)
        } else {
            binding.tvArticleSource.text = fileTitle
        }
    }

    private fun setupToolbar() {
        binding.toolbar.navigationIcon?.mutate()?.let { icon ->
            DrawableCompat.setTint(icon, themeColor(R.attr.colorIconPrimary))
            binding.toolbar.navigationIcon = icon
        }
        binding.toolbar.inflateMenu(R.menu.menu_code_preview)
        binding.toolbar.menu.findItem(R.id.action_copy_code)?.let { copyItem ->
            MenuItemCompat.setIconTintList(
                copyItem,
                ColorStateList.valueOf(themeColor(R.attr.colorIconPrimary)),
            )
        }
        binding.toolbar.setNavigationOnClickListener { closeWithTransition() }
        binding.toolbar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_toggle_wrap -> {
                    toggleWrapMode()
                    true
                }

                R.id.action_copy_code -> {
                    copyCodeToClipboard()
                    true
                }

                else -> false
            }
        }
        binding.tvWrapModeBadge.setOnClickListener { toggleWrapMode() }
    }

    private fun setupBottomDock() {
        binding.btnFontDecrease.setOnClickListener {
            if (fontSizeSp > MIN_FONT_SIZE_SP) {
                fontSizeSp--
                applyFontSize()
                syncLineNumbersAfterLayout()
            }
        }
        binding.btnFontIncrease.setOnClickListener {
            if (fontSizeSp < MAX_FONT_SIZE_SP) {
                fontSizeSp++
                applyFontSize()
                syncLineNumbersAfterLayout()
            }
        }
        binding.btnCopyAll.setOnClickListener { copyCodeToClipboard() }
    }

    private fun setupBackHandling() {
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    closeWithTransition()
                }
            },
        )
    }

    private fun renderCode() {
        // 先展示基础行号与纯文本，避免大代码块首帧白屏；异步完成后替换为语法着色 Spannable
        binding.tvLineNumbers.text = buildSimpleLineNumbers(lineCount)
        if (rawCode.length <= SYNC_HIGHLIGHT_THRESHOLD) {
            binding.tvCodeContent.text = CodeSyntaxHighlighter.highlight(this, rawCode)
            syncLineNumbersAfterLayout()
            return
        }
        binding.tvCodeContent.text = rawCode
        lifecycleScope.launch {
            val highlighted = withContext(Dispatchers.Default) {
                CodeSyntaxHighlighter.highlight(this@CodePreviewActivity, rawCode)
            }
            binding.tvCodeContent.text = highlighted
            syncLineNumbersAfterLayout()
        }
    }

    private fun toggleWrapMode() {
        isWordWrap = !isWordWrap
        applyWrapMode()
    }

    /** 切换横向滚动与自动换行布局，并在视口测量完成后同步左侧行号对齐。 */
    private fun applyWrapMode() {
        binding.tvWrapModeBadge.setText(
            if (isWordWrap) R.string.code_preview_mode_wrap else R.string.code_preview_mode_scroll,
        )
        val wrapMenuItem = binding.toolbar.menu.findItem(R.id.action_toggle_wrap)
        if (wrapMenuItem != null) {
            val tintColor = if (isWordWrap) {
                themeColor(R.attr.colorIconBrand)
            } else {
                themeColor(R.attr.colorIconSecondary)
            }
            MenuItemCompat.setIconTintList(wrapMenuItem, ColorStateList.valueOf(tintColor))
        }

        binding.scrollCodeHorizontal.doOnPreDraw {
            val viewportWidth = binding.scrollCodeHorizontal.width
            if (isWordWrap && viewportWidth > 0) {
                binding.scrollCodeHorizontal.scrollTo(0, 0)
                binding.llCodeRow.updateLayoutParams<ViewGroup.LayoutParams> {
                    width = viewportWidth
                }
                binding.tvCodeContent.updateLayoutParams<android.widget.LinearLayout.LayoutParams> {
                    width = 0
                    weight = 1f
                }
            } else {
                binding.llCodeRow.updateLayoutParams<ViewGroup.LayoutParams> {
                    width = ViewGroup.LayoutParams.WRAP_CONTENT
                }
                binding.tvCodeContent.updateLayoutParams<android.widget.LinearLayout.LayoutParams> {
                    width = ViewGroup.LayoutParams.WRAP_CONTENT
                    weight = 0f
                }
            }
            syncLineNumbersAfterLayout()
        }
    }

    /** 同步调整行号栏与正文区字号及等比行高，保证双栏基线逐行对齐。 */
    private fun applyFontSize() {
        val lineHeightPx = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP,
            fontSizeSp * CODE_LINE_HEIGHT_MULTIPLIER,
            resources.displayMetrics,
        ).roundToInt()

        binding.tvLineNumbers.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSizeSp.toFloat())
        binding.tvCodeContent.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSizeSp.toFloat())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            binding.tvLineNumbers.lineHeight = lineHeightPx
            binding.tvCodeContent.lineHeight = lineHeightPx
        }

        binding.tvFontSize.text = getString(R.string.code_preview_font_size_format, fontSizeSp)
        binding.btnFontDecrease.isEnabled = fontSizeSp > MIN_FONT_SIZE_SP
        binding.btnFontDecrease.alpha = if (fontSizeSp > MIN_FONT_SIZE_SP) 1f else 0.38f
        binding.btnFontIncrease.isEnabled = fontSizeSp < MAX_FONT_SIZE_SP
        binding.btnFontIncrease.alpha = if (fontSizeSp < MAX_FONT_SIZE_SP) 1f else 0.38f
    }

    /**
     * 布局完成后同步左侧行号：
     * 横向滚动模式直接输出 `1..N`；自动换行模式下按 TextView 实际视觉行数逐行生成，
     * 仅逻辑新行输出行号、折行续行留空，保持行号与代码严格对齐。
     */
    private fun syncLineNumbersAfterLayout() {
        if (!isWordWrap) {
            binding.tvLineNumbers.text = buildSimpleLineNumbers(lineCount)
            return
        }
        binding.tvCodeContent.doOnPreDraw {
            val layout = binding.tvCodeContent.layout
            if (layout == null) {
                binding.tvLineNumbers.text = buildSimpleLineNumbers(lineCount)
                return@doOnPreDraw
            }
            val text = binding.tvCodeContent.text
            val visualLineCount = layout.lineCount
            val lineNumbersBuilder = StringBuilder(visualLineCount * 4)
            var logicalLineNumber = 1
            for (visualLineIndex in 0 until visualLineCount) {
                if (visualLineIndex > 0) lineNumbersBuilder.append('\n')
                val lineStart = layout.getLineStart(visualLineIndex)
                val isNewLogicalLine = visualLineIndex == 0 ||
                    (lineStart > 0 && lineStart <= text.length && text[lineStart - 1] == '\n')
                if (isNewLogicalLine) {
                    lineNumbersBuilder.append(logicalLineNumber++)
                }
            }
            binding.tvLineNumbers.text = lineNumbersBuilder.toString()
        }
    }

    private fun copyCodeToClipboard() {
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText("code", rawCode))
        ToastMaker.showShort(R.string.reader_code_copied)
    }

    private fun closeWithTransition() {
        finish()
        applyExitTransition()
    }

    @Suppress("DEPRECATION")
    private fun applyExitTransition() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, R.anim.preview_exit)
        } else {
            overridePendingTransition(0, R.anim.preview_exit)
        }
    }

    private fun buildSimpleLineNumbers(count: Int): String =
        buildString(count * 4) {
            for (lineNumber in 1..count) {
                if (lineNumber > 1) append('\n')
                append(lineNumber)
            }
        }

    /** 统一换行符为 LF 并去除末尾多余空行。 */
    private fun normalizeLineEndings(source: String): String =
        source.replace("\r\n", "\n").replace('\r', '\n').trimEnd('\n')

    private fun formatLanguageName(language: String?): String {
        return when (val normalizedLang = language?.trim()?.lowercase().orEmpty()) {
            "kt", "kotlin" -> "Kotlin"
            "java" -> "Java"
            "xml", "html" -> normalizedLang.uppercase()
            "json" -> "JSON"
            "js", "javascript" -> "JavaScript"
            "ts", "typescript" -> "TypeScript"
            "py", "python" -> "Python"
            "cpp", "c++" -> "C++"
            "c" -> "C"
            "cs", "csharp" -> "C#"
            "go", "golang" -> "Go"
            "rs", "rust" -> "Rust"
            "sh", "bash", "shell" -> "Shell"
            "sql" -> "SQL"
            "groovy", "gradle" -> "Gradle"
            "yaml", "yml" -> "YAML"
            "dart" -> "Dart"
            "swift" -> "Swift"
            "" -> getString(R.string.code_preview_default_lang)
            else -> normalizedLang.replaceFirstChar { it.uppercaseChar() }
        }
    }

    private fun inferFileTitle(language: String?, sectionTitle: String?): String {
        val extension = when (language?.trim()?.lowercase().orEmpty()) {
            "kt", "kotlin" -> "kt"
            "java" -> "java"
            "xml" -> "xml"
            "json" -> "json"
            "js", "javascript" -> "js"
            "ts", "typescript" -> "ts"
            "py", "python" -> "py"
            "cpp", "c++" -> "cpp"
            "c" -> "c"
            "go", "golang" -> "go"
            "rs", "rust" -> "rs"
            "sh", "bash", "shell" -> "sh"
            "sql" -> "sql"
            "groovy", "gradle" -> "gradle"
            "yaml", "yml" -> "yaml"
            "dart" -> "dart"
            "swift" -> "swift"
            else -> null
        }
        return when {
            !sectionTitle.isNullOrBlank() -> sectionTitle
            extension != null -> "CodeSnippet.$extension"
            else -> getString(R.string.code_preview_default_title)
        }
    }

    companion object {
        private const val EXTRA_PAYLOAD_KEY = "extra_code_payload_key"
        private const val EXTRA_CODE_FALLBACK = "extra_code_fallback"
        private const val EXTRA_LANGUAGE_FALLBACK = "extra_language_fallback"
        private const val EXTRA_SECTION_FALLBACK = "extra_section_fallback"
        private const val EXTRA_ARTICLE_TITLE_FALLBACK = "extra_article_title_fallback"

        private const val INVALID_KEY = -1L
        private const val DEFAULT_FONT_SIZE_SP = 13
        private const val MIN_FONT_SIZE_SP = 11
        private const val MAX_FONT_SIZE_SP = 22
        private const val CODE_LINE_HEIGHT_MULTIPLIER = 1.54f
        private const val SYNC_HIGHLIGHT_THRESHOLD = 4_000
        private const val INTENT_FALLBACK_MAX_LENGTH = 32_000

        /** 构建代码全屏预览 Intent：优先走进程内缓存，短代码同步写入 Intent 兜底重建恢复。 */
        fun createIntent(
            context: Context,
            code: String,
            language: String? = null,
            sectionTitle: String? = null,
            articleTitle: String? = null,
        ): Intent {
            val key = ReaderPreviewPayloadStore.putCode(
                ReaderPreviewPayloadStore.CodePayload(
                    code = code,
                    language = language,
                    sectionTitle = sectionTitle,
                    articleTitle = articleTitle,
                ),
            )
            return Intent(context, CodePreviewActivity::class.java).apply {
                putExtra(EXTRA_PAYLOAD_KEY, key)
                if (code.length <= INTENT_FALLBACK_MAX_LENGTH) {
                    putExtra(EXTRA_CODE_FALLBACK, code)
                    if (!language.isNullOrBlank()) putExtra(EXTRA_LANGUAGE_FALLBACK, language)
                    if (!sectionTitle.isNullOrBlank()) putExtra(EXTRA_SECTION_FALLBACK, sectionTitle)
                    if (!articleTitle.isNullOrBlank()) putExtra(EXTRA_ARTICLE_TITLE_FALLBACK, articleTitle)
                }
            }
        }
    }
}
