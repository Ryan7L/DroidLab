package per.goweii.wanandroid.core.ai

import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources
import per.goweii.wanandroid.core.config.SettingStore
import per.goweii.wanandroid.core.log.AppLogger
import java.util.concurrent.TimeUnit

/**
 * AI 客户端，基于 OkHttp SSE + `kotlinx.serialization` 实现流式调用。
 */
object AiClient {
    private const val TAG = "AiClient"
    
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()
    
    private val mediaType = "application/json; charset=utf-8".toMediaType()
    
    @JvmStatic
    fun stream(messages: List<AiMessage>): Flow<String> = callbackFlow {
        val settings = SettingStore.getInstance()
        val aiProvider = AiProvider.findProvider(settings.aiProvider)
            ?: AiProvider.providers.first()
        val aiModel = aiProvider.findModel(settings.aiModel)
            ?: aiProvider.models.first()
        
        val payload = ChatRequest(
            model = aiModel.id,
            stream = true,
            messages = messages.map { msg ->
                val map = msg.toMap()
                ChatMessagePayload(
                    role = map["role"].orEmpty(),
                    content = map["content"].orEmpty(),
                )
            },
        )
        
        val request = Request.Builder()
            .url("${aiProvider.baseUrl}/chat/completions")
            .addHeader("Authorization", "Bearer ${settings.aiApiKey}")
            .addHeader("Accept", "text/event-stream")
            .post(json.encodeToString(payload).toRequestBody(mediaType))
            .build()
        
        AppLogger.d("Url: ${request.url}", TAG)
        
        val factory = EventSources.createFactory(client)
        val eventSource = factory.newEventSource(request, object : EventSourceListener() {
            override fun onEvent(
                eventSource: EventSource,
                id: String?,
                type: String?,
                data: String,
            ) {
                AppLogger.d("onEvent: id=$id, type=$type, data=$data", TAG)
                if (data == "[DONE]") {
                    close()
                    return
                }
                val content = runCatching {
                    json.decodeFromString<ChatResponse>(data)
                        .choices
                        ?.firstOrNull()
                        ?.delta
                        ?.content
                }.getOrNull()
                if (content != null) {
                    trySend(content)
                }
            }
            
            override fun onFailure(eventSource: EventSource, t: Throwable?, response: Response?) {
                AppLogger.d("onFailure: $t", TAG)
                close(t ?: Exception("SSE failure"))
            }
            
            override fun onClosed(eventSource: EventSource) {
                AppLogger.d("onClosed", TAG)
                close()
            }
        })
        
        awaitClose {
            eventSource.cancel()
        }
    }
    
    @Serializable
    private data class ChatRequest(
        val model: String,
        val stream: Boolean,
        val messages: List<ChatMessagePayload>,
    )
    
    @Serializable
    private data class ChatMessagePayload(
        val role: String,
        val content: String,
    )
    
    @Serializable
    private data class ChatResponse(
        val choices: List<Choice>? = null,
    )
    
    @Serializable
    private data class Choice(
        val delta: Delta? = null,
    )
    
    @Serializable
    private data class Delta(
        val content: String? = null,
    )
}
