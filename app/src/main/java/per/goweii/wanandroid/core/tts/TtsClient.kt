package per.goweii.wanandroid.core.tts

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import per.goweii.wanandroid.app.runtime.AppManager
import java.util.Locale
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList

object TtsClient {
    private val main = Handler(Looper.getMainLooper())

    private var textToSpeech: TextToSpeech

    private val buffer = StringBuilder()

    val isSpeaking: Boolean
        get() = textToSpeech.isSpeaking

    private data class Utterance(val id: String, val text: String)
    private val pending = mutableMapOf<String, Utterance>()

    private val stateChangeListeners = CopyOnWriteArrayList<OnTtsStateChangeListener>()

    init {
        textToSpeech = TextToSpeech(AppManager.app) { status ->
            if (status == TextToSpeech.SUCCESS) {
                textToSpeech.language = Locale.CHINESE
                textToSpeech.setSpeechRate(1.0f)
                textToSpeech.setPitch(1.0f)
            }
        }
        textToSpeech.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {
                main.post {
                    val item = pending[id] ?: return@post
                    stateChangeListeners.forEach { it.onStart(item.id, item.text) }
                }
            }

            override fun onDone(id: String?) = finishUtterance(id, failed = false)

            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) = finishUtterance(id, failed = true)

            override fun onError(id: String?, errorCode: Int) = finishUtterance(id, failed = true)
        })
    }

    private fun finishUtterance(id: String?, failed: Boolean) {
        main.post {
            val item = pending.remove(id) ?: return@post
            stateChangeListeners.forEach {
                if (failed) it.onError(item.id, item.text) else it.onDone(item.id, item.text)
            }
            if (!failed && buffer.isNotEmpty()) speak(null)
        }
    }

    fun addStateChangeListener(listener: OnTtsStateChangeListener) {
        stateChangeListeners.add(listener)
    }

    fun removeStateChangeListener(listener: OnTtsStateChangeListener) {
        stateChangeListeners.remove(listener)
    }

    // 流式逐段播报
    // textChunk == null 表示结束添加文本
    fun speak(
        textChunk: String?,
        id: String? = null,
        useBuffer: Boolean = false,
    ) {
        if (textChunk == null) {
            if (buffer.isNotEmpty()) {
                val text = buffer.toString()
                buffer.clear()
                speakNow(text, id)
            }
            return
        }
        if (useBuffer) {
            buffer.append(textChunk)
            if (buffer.contains("。")
                || buffer.contains("！")
                || buffer.contains("？")
                || buffer.contains("；")
                || buffer.contains("\\n")
            ) {
                val text = buffer.toString()
                buffer.clear()
                speakNow(text, id)
            }
        } else {
            speakNow(textChunk, id)
        }
    }

    fun stop() {
        buffer.clear()
        pending.clear()
        textToSpeech.stop()
    }

    private fun speakNow(text: String, id: String?) {
        // 暂停后可能重读同一段，不能用段落序号匹配旧队列迟到的回调。
        val token = UUID.randomUUID().toString()
        pending[token] = Utterance(id ?: token, text)
        val params = Bundle().apply {
            putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, token)
        }
        if (textToSpeech.speak(text, TextToSpeech.QUEUE_ADD, params, token) == TextToSpeech.ERROR) {
            finishUtterance(token, failed = true)
        }
    }

    interface OnTtsStateChangeListener {
        fun onStart(id: String, text: String)
        fun onDone(id: String, text: String)
        fun onError(id: String, text: String)
    }
}
