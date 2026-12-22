package per.goweii.refactory.web.wan.reader

import android.content.Context
import com.crayon.web.reader.model.ArticleDocument
import com.crayon.web.reader.model.ArticleHeading
import com.crayon.web.reader.model.ExtractionMeta
import com.crayon.web.util.ContentUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/**
 * 阅读文档磁盘缓存：以请求 URL 的 SHA-256 为文件名保存已清洗、主题无关的 [ArticleDocument]。
 */
class WanArticleStore(context: Context) {
    private val cacheDir = File(context.applicationContext.cacheDir, "web-reader")
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /** 读取 [requestedUrl] 对应的磁盘缓存；反序列化失败时自动删除损坏文件并返回 `null`。 */
    suspend fun load(requestedUrl: String): ArticleDocument? = withContext(Dispatchers.IO) {
        val cacheFile = cacheFileFor(requestedUrl)
        if (!cacheFile.isFile) return@withContext null
        val document = runCatching {
            json.decodeFromString<ArticleCacheDto>(cacheFile.readText(Charsets.UTF_8)).toDocument()
        }.getOrNull()
        if (document == null) {
            cacheFile.delete()
        }
        document
    }

    /** 将清洗后的 [document] 写入磁盘缓存；采用临时文件落盘后替换，降低进程中断导致半写 JSON 的风险。 */
    suspend fun save(requestedUrl: String, document: ArticleDocument) = withContext(Dispatchers.IO) {
        cacheDir.mkdirs()
        val targetFile = cacheFileFor(requestedUrl)
        val tempFile = File(cacheDir, "${targetFile.name}.tmp")
        runCatching {
            tempFile.writeText(json.encodeToString(ArticleCacheDto.from(document)), Charsets.UTF_8)
            if (targetFile.exists()) targetFile.delete()
            // 部分文件系统 renameTo 失败时回退为直接覆写目标文件并清理临时文件。
            if (!tempFile.renameTo(targetFile)) {
                targetFile.writeText(tempFile.readText(Charsets.UTF_8), Charsets.UTF_8)
                tempFile.delete()
            }
        }.onFailure {
            tempFile.delete()
        }
    }

    private fun cacheFileFor(url: String): File = File(cacheDir, ContentUtils.sha256Hex(url) + ".json")
}

/** [ArticleDocument] 磁盘 JSON 持久化结构（字段名直接对应缓存格式，不可随意重命名）。 */
@Serializable
private data class ArticleCacheDto(
    val id: String,
    val sourceUrl: String,
    val finalUrl: String,
    val siteId: String?,
    val title: String,
    val byline: String?,
    val publishedAt: String?,
    val contentHtml: String,
    val plainText: String,
    val headings: List<ArticleHeadingDto>,
    val meta: ExtractionMetaDto,
) {
    fun toDocument(): ArticleDocument = ArticleDocument(
        id = id,
        sourceUrl = sourceUrl,
        finalUrl = finalUrl,
        siteId = siteId,
        title = title,
        byline = byline,
        publishedAt = publishedAt,
        contentHtml = contentHtml,
        plainText = plainText,
        headings = headings.map { ArticleHeading(it.level, it.text) },
        meta = ExtractionMeta(
            parserId = meta.parserId,
            parserVersion = meta.parserVersion,
            normalizerVersion = meta.normalizerVersion,
            sanitizerVersion = meta.sanitizerVersion,
            extractedAt = meta.extractedAt,
            contentHash = meta.contentHash,
            ruleSetVersion = meta.ruleSetVersion,
            diagnostics = meta.diagnostics,
        ),
    )

    companion object {
        fun from(document: ArticleDocument): ArticleCacheDto = ArticleCacheDto(
            id = document.id,
            sourceUrl = document.sourceUrl,
            finalUrl = document.finalUrl,
            siteId = document.siteId,
            title = document.title,
            byline = document.byline,
            publishedAt = document.publishedAt,
            contentHtml = document.contentHtml,
            plainText = document.plainText,
            headings = document.headings.map { ArticleHeadingDto(it.level, it.text) },
            meta = ExtractionMetaDto(
                parserId = document.meta.parserId,
                parserVersion = document.meta.parserVersion,
                normalizerVersion = document.meta.normalizerVersion,
                sanitizerVersion = document.meta.sanitizerVersion,
                extractedAt = document.meta.extractedAt,
                contentHash = document.meta.contentHash,
                ruleSetVersion = document.meta.ruleSetVersion,
                diagnostics = document.meta.diagnostics,
            ),
        )
    }
}

@Serializable
private data class ArticleHeadingDto(val level: Int, val text: String)

@Serializable
private data class ExtractionMetaDto(
    val parserId: String?,
    val parserVersion: Int?,
    val normalizerVersion: Int,
    val sanitizerVersion: Int,
    val extractedAt: Long,
    val contentHash: String,
    val ruleSetVersion: String = "",
    val diagnostics: Map<String, String> = emptyMap(),
)
