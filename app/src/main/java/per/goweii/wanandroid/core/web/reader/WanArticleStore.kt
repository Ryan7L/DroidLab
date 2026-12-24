package per.goweii.wanandroid.core.web.reader

import android.content.Context
import android.os.Build
import com.crayon.web.reader.model.ArticleDocument
import com.crayon.web.reader.model.ArticleHeading
import com.crayon.web.reader.model.ExtractionMeta
import com.crayon.web.util.ContentUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * 阅读文档磁盘缓存：按会话命名空间子目录隔离（`web-reader/<namespace>/<sha256>.json`）。
 *
 * - 登出或切号时同步切换活跃命名空间 [rotateNamespace]，再异步清理旧目录：
 *   - 登出前已在途的写盘即使继续完成，也只会落入旧目录，新会话完全不可见；
 *   - 异步清理严格跳过当前活跃命名空间，绝不误删新会话刚写入的缓存；
 * - 固定分段锁 + 唯一临时文件 + 原子替换，LRU 上限 20 MiB。
 */
class WanArticleStore(
    private val cacheRoot: File,
) {
    constructor(context: Context) : this(File(context.applicationContext.cacheDir, CACHE_DIR_NAME))

    private val stripeLocks = Array(LOCK_STRIPES) { Mutex() }
    private val pruneLock = Mutex()
    private val writesSincePrune = AtomicInteger(0)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    init {
        ensureActiveNamespace(cacheRoot)
    }

    /** 返回当前活跃会话命名空间标识（读取与写入默认指向该子目录）。 */
    fun currentNamespace(): String = ensureActiveNamespace(cacheRoot)

    /** 同步切换至新会话命名空间，并可由调用方在后台清理旧命名空间目录。 */
    fun rotateNamespace(): String = rotateActiveNamespace(cacheRoot)

    /** 读取 [requestedUrl] 在指定 [namespace] 下的磁盘缓存；反序列化失败时自动删除损坏文件并返回 `null`。 */
    suspend fun load(
        requestedUrl: String,
        namespace: String = currentNamespace(),
    ): ArticleDocument? = withContext(Dispatchers.IO) {
        val key = keyFor(requestedUrl)
        lockFor("$namespace:$key").withLock {
            val cacheFile = File(namespaceDir(namespace), "$key.json")
            if (!cacheFile.isFile) return@withLock null
            val document = runCatching {
                json.decodeFromString<ArticleCacheDto>(cacheFile.readText(Charsets.UTF_8)).toDocument()
            }.getOrNull()
            if (document == null) {
                cacheFile.delete()
            } else {
                cacheFile.setLastModified(System.currentTimeMillis())
            }
            document
        }
    }

    /** 将清洗后的 [document] 写入指定 [namespace] 子目录，并在必要时触发过期与容量裁剪。 */
    suspend fun save(
        requestedUrl: String,
        document: ArticleDocument,
        maxAgeMs: Long = DEFAULT_MAX_AGE_MS,
        namespace: String = currentNamespace(),
    ) = withContext(Dispatchers.IO) {
        val key = keyFor(requestedUrl)
        lockFor("$namespace:$key").withLock {
            val dir = namespaceDir(namespace)
            dir.mkdirs()
            val targetFile = File(dir, "$key.json")
            val tempFile = File(dir, "$key.${UUID.randomUUID()}.tmp")
            runCatching {
                val payload = json.encodeToString(ArticleCacheDto.from(document))
                tempFile.writeText(payload, Charsets.UTF_8)
                replaceAtomically(tempFile, targetFile)
            }.onFailure {
                tempFile.delete()
            }
        }
        if (writesSincePrune.incrementAndGet() >= PRUNE_EVERY_N_WRITES) {
            writesSincePrune.set(0)
            pruneExpiredAndOversized(maxAgeMs)
        }
    }

    /** 切换会话命名空间并清理所有非当前命名空间的旧缓存目录。 */
    suspend fun clearAll() = withContext(Dispatchers.IO) {
        rotateNamespace()
        cleanupStaleNamespaces()
    }

    /** 仅删除非活跃命名空间目录及根目录遗留旧文件，绝不碰当前活跃命名空间。 */
    suspend fun cleanupStaleNamespaces() = withContext(Dispatchers.IO) {
        pruneLock.withLock {
            deleteInactiveNamespaces(cacheRoot, currentNamespace())
        }
    }

    /** 清理非活跃命名空间、当前目录内残留 `.tmp`/过期缓存，并按 LRU 裁剪至 [MAX_CACHE_BYTES] 以内。 */
    suspend fun pruneExpiredAndOversized(maxAgeMs: Long = DEFAULT_MAX_AGE_MS) = withContext(Dispatchers.IO) {
        pruneLock.withLock {
            val active = currentNamespace()
            deleteInactiveNamespaces(cacheRoot, active)
            val activeDir = namespaceDir(active)
            val files = activeDir.listFiles()?.filter { it.isFile }.orEmpty()
            if (files.isEmpty()) return@withLock
            val now = System.currentTimeMillis()
            val validJsonFiles = mutableListOf<File>()
            for (file in files) {
                val ageMs = now - file.lastModified()
                when {
                    file.name.endsWith(".tmp") && ageMs > STALE_TMP_AGE_MS -> file.delete()
                    file.name.endsWith(".json") && (ageMs < 0 || ageMs > maxAgeMs) -> file.delete()
                    file.name.endsWith(".json") -> validJsonFiles += file
                }
            }
            var totalBytes = validJsonFiles.sumOf { it.length() }
            if (totalBytes <= MAX_CACHE_BYTES) return@withLock
            validJsonFiles.sortBy { it.lastModified() }
            for (file in validJsonFiles) {
                if (totalBytes <= MAX_CACHE_BYTES) break
                val size = file.length()
                if (file.delete()) {
                    totalBytes -= size
                }
            }
        }
    }

    private fun namespaceDir(namespace: String): File = File(cacheRoot, namespace)

    private fun replaceAtomically(tempFile: File, targetFile: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                Files.move(
                    tempFile.toPath(),
                    targetFile.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
                return
            } catch (_: Exception) {
                Files.move(
                    tempFile.toPath(),
                    targetFile.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                )
                return
            }
        }
        if (!tempFile.renameTo(targetFile)) {
            targetFile.writeBytes(tempFile.readBytes())
            tempFile.delete()
        }
    }

    private fun keyFor(url: String): String = ContentUtils.sha256Hex(url.trim())

    private fun lockFor(key: String): Mutex =
        stripeLocks[(key.hashCode() and Int.MAX_VALUE) % stripeLocks.size]

    companion object {
        private const val CACHE_DIR_NAME = "web-reader"
        private const val NAMESPACE_MARKER_FILE = ".active_namespace"
        private const val DEFAULT_NAMESPACE = "session_default"
        private const val LOCK_STRIPES = 64
        private const val DEFAULT_MAX_AGE_MS = 6L * 60L * 60L * 1000L
        private const val STALE_TMP_AGE_MS = 10L * 60L * 1000L
        private const val MAX_CACHE_BYTES = 20L * 1024L * 1024L
        private const val PRUNE_EVERY_N_WRITES = 8

        private val namespaceLock = Any()
        private val activeNamespaceRef = AtomicReference<String?>(null)
        private val activeRootPathRef = AtomicReference<String?>(null)

        private fun ensureActiveNamespace(root: File): String {
            val rootPath = root.absolutePath
            val cached = activeNamespaceRef.get()
            if (cached != null && activeRootPathRef.get() == rootPath) {
                return cached
            }
            return synchronized(namespaceLock) {
                val again = activeNamespaceRef.get()
                if (again != null && activeRootPathRef.get() == rootPath) {
                    return@synchronized again
                }
                val marker = File(root, NAMESPACE_MARKER_FILE)
                val persisted = runCatching {
                    marker.takeIf { it.isFile }?.readText(Charsets.UTF_8)?.trim()
                }.getOrNull()?.takeIf { isValidNamespace(it) }
                val resolved = persisted ?: DEFAULT_NAMESPACE
                activeRootPathRef.set(rootPath)
                activeNamespaceRef.set(resolved)
                resolved
            }
        }

        private fun rotateActiveNamespace(root: File): String = synchronized(namespaceLock) {
            val next = "session_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
            activeRootPathRef.set(root.absolutePath)
            activeNamespaceRef.set(next)
            try {
                root.mkdirs()
                File(root, NAMESPACE_MARKER_FILE).writeText(next, Charsets.UTF_8)
            } catch (_: Exception) {
                // 标记文件写失败不阻断内存态命名空间切换。
            }
            next
        }

        private fun deleteInactiveNamespaces(root: File, activeNamespace: String) {
            try {
                root.listFiles()?.forEach { entry ->
                    if (entry.name == NAMESPACE_MARKER_FILE || entry.name == activeNamespace) {
                        return@forEach
                    }
                    entry.deleteRecursively()
                }
            } catch (_: Exception) {
                // 清理失败不阻断正常读写或登出流程。
            }
        }

        private fun isValidNamespace(name: String): Boolean =
            name.isNotEmpty() && !name.contains('/') && !name.contains('\\') && name != "." && name != ".."

        /**
         * 同步切换缓存会话命名空间（可在主线程安全调用，立即隔离旧缓存，后续异步调用 [cleanupInactiveCacheDirectories]）。
         */
        fun rotateSessionNamespace(context: Context): String {
            val root = File(context.applicationContext.cacheDir, CACHE_DIR_NAME)
            return rotateActiveNamespace(root)
        }

        /** 异步清理非当前活跃会话的旧缓存目录，绝不误删新会话已写入的文件。 */
        fun cleanupInactiveCacheDirectories(context: Context) {
            val root = File(context.applicationContext.cacheDir, CACHE_DIR_NAME)
            val active = ensureActiveNamespace(root)
            deleteInactiveNamespaces(root, active)
        }
    }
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
    val imageUrls: List<String> = emptyList(),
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
        imageUrls = imageUrls,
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
            imageUrls = document.imageUrls,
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
