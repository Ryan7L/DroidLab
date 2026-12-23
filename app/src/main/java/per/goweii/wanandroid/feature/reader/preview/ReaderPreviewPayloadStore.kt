package per.goweii.wanandroid.feature.reader.preview

import android.graphics.Rect
import com.crayon.web.reader.ReaderImageItem
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * 进程内轻量预览数据缓存：
 * 避免超大代码块（最高 200KB）或多图元数据列表通过 Intent Binder 传输触发 TransactionTooLargeException。
 */
internal object ReaderPreviewPayloadStore {

    /** 代码全屏预览传递载体。 */
    data class CodePayload(
        val code: String,
        val language: String?,
        val sectionTitle: String?,
        val articleTitle: String?,
    )

    /** 图片预览传递载体（含源图屏幕坐标用于平滑缩放进退场）。 */
    data class ImagePayload(
        val images: List<ReaderImageItem>,
        val initialIndex: Int,
        val articleTitle: String?,
        val originRect: Rect?,
    )

    private const val MAX_ENTRIES = 8
    private val idGenerator = AtomicLong(1L)
    private val codePayloads = ConcurrentHashMap<Long, CodePayload>()
    private val imagePayloads = ConcurrentHashMap<Long, ImagePayload>()

    /** 存入代码载荷并返回自增句柄键。 */
    fun putCode(payload: CodePayload): Long {
        trimIfNeeded(codePayloads)
        val key = idGenerator.getAndIncrement()
        codePayloads[key] = payload
        return key
    }

    fun getCode(key: Long): CodePayload? = codePayloads[key]

    fun removeCode(key: Long) {
        codePayloads.remove(key)
    }

    /** 存入图片列表载荷并返回自增句柄键。 */
    fun putImages(payload: ImagePayload): Long {
        trimIfNeeded(imagePayloads)
        val key = idGenerator.getAndIncrement()
        imagePayloads[key] = payload
        return key
    }

    fun getImages(key: Long): ImagePayload? = imagePayloads[key]

    fun removeImages(key: Long) {
        imagePayloads.remove(key)
    }

    /** 超出容量上限时淘汰最早插入（最小键值）的条目，防止异常未销毁页面泄漏内存。 */
    private fun <T : Any> trimIfNeeded(map: ConcurrentHashMap<Long, T>) {
        if (map.size < MAX_ENTRIES) return
        val oldestKey = map.keys.minOrNull() ?: return
        map.remove(oldestKey)
    }
}
