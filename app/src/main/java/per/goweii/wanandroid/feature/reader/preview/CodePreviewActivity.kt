package per.goweii.wanandroid.feature.reader.preview

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.ViewGroup
import androidx.core.view.doOnPreDraw
import androidx.core.view.updateLayoutParams
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.ext.applySystemBarsPadding
import per.goweii.wanandroid.core.ext.copyText
import per.goweii.wanandroid.databinding.ActivityCodePreviewBinding
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import per.goweii.wanandroid.ui.motion.FilterChipMotion
import per.goweii.wanandroid.ui.motion.UiMotion
import per.goweii.wanandroid.ui.toast.ToastMaker
import kotlin.math.roundToInt

/**
 * 代码全屏 M3 预览页（跟随系统日/夜模式）：
 * - 顶栏双行工具条：关闭、文件名/元信息、主色「复制代码」胶囊 + 自动换行切换、A-/A+ 字号调节、语言徽章；
 * - 取消底部 Dock，释放全屏代码阅读空间，支持左侧行号同步对齐与轻语法着色。
 */
class CodePreviewActivity :
    BaseBindingActivity<ActivityCodePreviewBinding>(ActivityCodePreviewBinding::inflate) {
    
    override val applyDefaultBottomSystemBarInset: Boolean = false
    
    private var payloadKey: Long = INVALID_KEY
    private var rawCode: String = ""
    private var lineCount: Int = 1
    private var isWordWrap: Boolean = false
    private var fontSizeSp: Int = DEFAULT_FONT_SIZE_SP
    private val motion by lazy { UiMotion(this) }
    private val wrapMotion by lazy { FilterChipMotion(binding.btnWordWrap) }
    private val resetCopyButtonRunnable = Runnable {
        if (!isFinishing && !isDestroyed) {
            binding.btnCopyAll.setText(R.string.code_copy_btn)
            binding.btnCopyAll.setBackgroundResource(R.drawable.bg_btn_filled_pill)
        }
    }
    
    override fun applyInsets() {
        binding.scrollCodeVertical.applySystemBarsPadding(left = true, right = true, bottom = true)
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
        setupControls()
        applyFontSize()
        renderCode()
        applyWrapMode()
    }
    
    override fun onDestroy() {
        binding.btnCopyAll.removeCallbacks(resetCopyButtonRunnable)
        if (isFinishing && payloadKey != INVALID_KEY) {
            ReaderPreviewPayloadStore.removeCode(payloadKey)
        }
        super.onDestroy()
    }
    
    private fun setupHeader(payload: ReaderPreviewPayloadStore.CodePayload) {
        val displayLanguage = formatLanguageName(payload.language)
        val fileTitle = inferFileTitle(payload.language, payload.sectionTitle)
        binding.tvCodeFilename.text = fileTitle
        binding.tvLanguageBadge.text = displayLanguage
        
        val articleTitle = payload.articleTitle?.trim().orEmpty()
        binding.tvCodeMeta.text = if (articleTitle.isNotEmpty()) {
            getString(R.string.code_meta_with_source_fmt, lineCount, articleTitle)
        } else {
            getString(R.string.code_meta_fmt, lineCount)
        }
    }
    
    private fun setupControls() {
        binding.btnClose.setOnClickListener { onBackPressedDispatcher.onBackPressed() }
        binding.btnCopyAll.setOnClickListener { copyCodeToClipboard() }
        binding.btnWordWrap.setOnClickListener { toggleWrapMode() }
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
    }
    
    private fun renderCode() {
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
    
    private fun applyWrapMode() {
        wrapMotion.select(isWordWrap, motion.enabled)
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
        
        binding.btnFontDecrease.isEnabled = fontSizeSp > MIN_FONT_SIZE_SP
        binding.btnFontDecrease.alpha = if (fontSizeSp > MIN_FONT_SIZE_SP) 1f else 0.38f
        binding.btnFontIncrease.isEnabled = fontSizeSp < MAX_FONT_SIZE_SP
        binding.btnFontIncrease.alpha = if (fontSizeSp < MAX_FONT_SIZE_SP) 1f else 0.38f
    }
    
    private fun syncLineNumbersAfterLayout() {
        if (!isWordWrap) {
            binding.tvLineNumbers.text = buildSimpleLineNumbers(lineCount)
            return
        }
        binding.tvCodeContent.doOnPreDraw {
            if (!isWordWrap) return@doOnPreDraw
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
        copyText(rawCode)
        binding.btnCopyAll.removeCallbacks(resetCopyButtonRunnable)
        binding.btnCopyAll.setText(R.string.code_copied_btn)
        binding.btnCopyAll.setBackgroundResource(R.drawable.bg_code_copied_pill)
        binding.btnCopyAll.postDelayed(resetCopyButtonRunnable, COPIED_FEEDBACK_MS)
        ToastMaker.showShort(getString(R.string.reader_code_copied))
    }
    
    override fun onStop() {
        wrapMotion.settle()
        super.onStop()
    }
    
    private fun buildSimpleLineNumbers(count: Int): String =
        buildString(count * 4) {
            for (lineNumber in 1..count) {
                if (lineNumber > 1) append('\n')
                append(lineNumber)
            }
        }
    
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
        private const val COPIED_FEEDBACK_MS = 1_400L
        private const val SYNC_HIGHLIGHT_THRESHOLD = 4_000
        private const val INTENT_FALLBACK_MAX_LENGTH = 32_000
        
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
                    if (!sectionTitle.isNullOrBlank()) putExtra(
                        EXTRA_SECTION_FALLBACK,
                        sectionTitle
                    )
                    if (!articleTitle.isNullOrBlank()) putExtra(
                        EXTRA_ARTICLE_TITLE_FALLBACK,
                        articleTitle
                    )
                }
            }
        }
    }
}
