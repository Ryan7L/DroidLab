package per.goweii.wanandroid.core.tts

import com.crayon.web.reader.extract.ReadabilityExtractor
import com.crayon.web.reader.model.FetchedPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import per.goweii.wanandroid.core.ai.AiClient
import per.goweii.wanandroid.core.ai.AssistantMessage
import per.goweii.wanandroid.core.ai.UserMessage
import per.goweii.wanandroid.core.config.SettingStore

class TtsPlayable(
    val source: TtsSource,
    val onPlayStateChangeListener: OnPlayStateChangeListener,
    val onSpeakTextChangeListener: OnSpeakTextChangeListener,
) {
    private val prompt = """
你是一个专业的AI助理，我会给你提供一个网页 HTML 源码，你需要帮我总结并生成一份纯文本格式文章总结。

你需要：
- 使用中文
- 尽量保持原文输出，不要过于压缩总结
- 只输出文章总结，不要输出任何无关的内容
- 不要输出类似“根据所提供的HTML源码”等前缀回复
- 纯文本格式，方便朗读

你不能：
- 不要压缩过多
- 不能输出富文本合适或者markdown格式
- 如果文章包含代码块，你不能输出大面积代码
""".trim()

    private val scope = MainScope()

    private val listener = object : TtsClient.OnTtsStateChangeListener {
        override fun onStart(id: String, text: String) {
            if (state == TtsState.STOPPED || state == TtsState.RECYCLED) return
            state = TtsState.SPEAKING
            index = id.toIntOrNull() ?: return
            onSpeakTextChangeListener.onSpeakStart(text, index, cache.size)
        }

        override fun onDone(id: String, text: String) {
            if (state == TtsState.STOPPED || state == TtsState.RECYCLED) return
            index = id.toIntOrNull() ?: return
            onSpeakTextChangeListener.onSpeakDone(text, index, cache.size)
            onSegmentFinished()
        }

        override fun onError(id: String, text: String) {
            if (state == TtsState.STOPPED || state == TtsState.RECYCLED) return
            index = id.toIntOrNull() ?: return
            onSpeakTextChangeListener.onSpeakError(text, index, cache.size)
            onSegmentFinished()
        }
    }

    var state: TtsState = TtsState.IDLE
        private set

    private var job: Job? = null

    private val cache = arrayListOf<String>()
    private var index: Int = -1
    private var completed = false
    private var lastFinished = -1
    private val buffer = StringBuilder()

    private fun onSegmentFinished() {
        lastFinished = index
        if (job?.isActive != true) completeIfFinished()
    }

    private fun completeIfFinished() {
        // AI 文本可能一直到流尾才产出缓存；若首个朗读回调直接失败（从未进入 SPEAKING），
        // 仍要从 THINKING 收尾，否则状态会永久卡在 THINKING 且再点朗读被当成正在播放。
        if ((state != TtsState.SPEAKING && state != TtsState.THINKING) ||
            cache.isEmpty() || lastFinished != cache.lastIndex
        ) return
        completed = true
        state = TtsState.STOPPED
        onPlayStateChangeListener.onStopped(true)
    }

    fun start() {
        if (state == TtsState.RECYCLED) return
        if (state == TtsState.THINKING) return
        if (state == TtsState.SPEAKING) return

        if (state == TtsState.IDLE) {
            onPlayStateChangeListener.onIdle()
            TtsClient.addStateChangeListener(listener)
            startNewJob()
            return
        }

        if (state == TtsState.ERROR) {
            startNewJob()
            return
        }

        if (state == TtsState.STOPPED) {
            if (cache.isNotEmpty()) {
                state = TtsState.SPEAKING
                onPlayStateChangeListener.onSpeaking()
                index = if (completed) 0 else index.coerceIn(cache.indices)
                completed = false
                lastFinished = -1
                for (i in index..cache.lastIndex) {
                    TtsClient.speak(cache[i], useBuffer = false, id = i.toString())
                }
            } else if (job?.isActive == true) {
                state = TtsState.THINKING
                onPlayStateChangeListener.onThinking()
            } else {
                startNewJob()
            }
            return
        }
    }

    fun stop() {
        if (state == TtsState.RECYCLED) return
        if (state == TtsState.IDLE) return
        if (state == TtsState.STOPPED) return
        state = TtsState.STOPPED
        onPlayStateChangeListener.onStopped(false)
        TtsClient.stop()
    }

    fun release() {
        if (state == TtsState.RECYCLED) return
        stop()
        TtsClient.removeStateChangeListener(listener)
        scope.cancel()
        state = TtsState.RECYCLED
        onPlayStateChangeListener.onReleased()
    }

    private fun startNewJob() {
        job?.cancel()
        cache.clear()
        buffer.clear()
        index = -1
        completed = false
        lastFinished = -1
        state = TtsState.THINKING
        onPlayStateChangeListener.onThinking()
        job = scope.launch {
            TtsClient.stop()
            if (SettingStore.getInstance().isAiEnabled && SettingStore.getInstance().aiApiKey.isNotEmpty()) {
                startByAI()
            } else {
                startByLocal()
            }
        }
    }

    private suspend fun startByLocal() {
        try {
            val speechText = withContext(Dispatchers.Default) {
                extractReadableText(source.url, source.html, forLocalSpeech = true)
            }
            buffer.append(speechText)
            processBuffer(isEnd = true)
            if (state == TtsState.RECYCLED || state == TtsState.STOPPED) return
            if (cache.isEmpty()) {
                state = TtsState.ERROR
                onPlayStateChangeListener.onErrored()
                return
            }
            if (state != TtsState.SPEAKING) {
                state = TtsState.SPEAKING
                onPlayStateChangeListener.onSpeaking()
            }
            cache.forEachIndexed { index, string ->
                TtsClient.speak(string, useBuffer = false, id = index.toString())
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            state = TtsState.ERROR
            onPlayStateChangeListener.onErrored()
        }
    }

    private suspend fun startByAI() {
        val readableText = withContext(Dispatchers.Default) {
            extractReadableText(source.url, source.html, forLocalSpeech = false)
        }
        val flow = AiClient.stream(
            listOf(
                AssistantMessage(prompt),
                UserMessage(readableText),
            )
        )
        flow.catch {
            state = TtsState.ERROR
            onPlayStateChangeListener.onErrored()
        }.collect { chunk ->
            if (chunk.isEmpty()) return@collect
            buffer.append(chunk)
            val oldSize = cache.size
            processBuffer()
            val newSize = cache.size
            if (state == TtsState.RECYCLED) return@collect
            if (state == TtsState.STOPPED) return@collect
            if (state != TtsState.SPEAKING) {
                state = TtsState.SPEAKING
                onPlayStateChangeListener.onSpeaking()
            }
            for (i in oldSize until newSize) {
                TtsClient.speak(cache[i], useBuffer = false, id = i.toString())
            }
        }
        val oldSize = cache.size
        processBuffer(isEnd = true)
        val newSize = cache.size
        kotlin.run {
            if (state == TtsState.RECYCLED) return@run
            if (state == TtsState.STOPPED) return@run
            for (i in oldSize until newSize) {
                TtsClient.speak(cache[i], useBuffer = false, id = i.toString())
            }
            TtsClient.speak(null, useBuffer = false)
            // 流结束时最后一句可能已在此前的分块中播完。
            completeIfFinished()
        }
    }

    private fun processBuffer(isEnd: Boolean = false) {
        if (buffer.isEmpty()) return
        val lines = buffer.lines()
        buffer.clear()
        if (lines.isEmpty()) return

        fun String.texts(): List<String> {
            return split("(?<=[，。！？；：])".toRegex())
                .filter { it.isNotBlank() }
        }

        lines
            .take(lines.size - 1)
            .forEach { line ->
                line.texts()
                    .forEach { text ->
                        cache.add(text)
                    }
            }

        val line = lines.last()
        if (line.isEmpty()) return
        val texts = line.texts()
        if (texts.isEmpty()) return
        texts
            .take(texts.size - 1)
            .forEach { text ->
                cache.add(text)
            }
        val text = texts.last()
        if (isEnd) {
            cache.add(text)
        } else {
            buffer.append(text)
        }
    }

    /** 复用 `:web-core` [ReadabilityExtractor] 抽取可朗读正文，移除脚本/冗余标签，本地朗读时额外过滤代码块与表格。 */
    private fun extractReadableText(url: String, html: String, forLocalSpeech: Boolean): String {
        val doc = Jsoup.parse(html, url)
        doc.select("script, style, noscript").remove()
        if (forLocalSpeech) {
            doc.select("pre, code, table, img, iframe, hr").remove()
        }
        val cleanedHtml = doc.html()
        val extractedHtml = runCatching {
            ReadabilityExtractor().extract(FetchedPage(url, url, cleanedHtml))?.contentHtml
        }.getOrNull().orEmpty().ifBlank { cleanedHtml }

        val body = Jsoup.parseBodyFragment(extractedHtml).body()
        body.select("br").append("\\n")
        body.select("p, h1, h2, h3, h4, h5, h6, li, blockquote, div, tr").forEach { el ->
            el.append("\\n")
        }
        return body.text()
            .replace("\\n", "\n")
            .lines()
            .map { it.trim().replace(Regex("\\s+"), " ") }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
    }

    enum class TtsState {
        IDLE,
        THINKING,
        SPEAKING,
        STOPPED,
        ERROR,
        RECYCLED,
    }

    interface OnPlayStateChangeListener {
        fun onIdle()
        fun onThinking()
        fun onSpeaking()
        fun onStopped(completed: Boolean)
        fun onReleased()
        fun onErrored()
    }

    interface OnSpeakTextChangeListener {
        fun onSpeakStart(text: String, index: Int, total: Int)
        fun onSpeakDone(text: String, index: Int, total: Int)
        fun onSpeakError(text: String, index: Int, total: Int)
    }
}
