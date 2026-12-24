package per.goweii.wanandroid.data.repository

import android.content.Context
import androidx.core.content.edit
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.core.network.NetworkConfig
import per.goweii.wanandroid.core.network.error.runNetworkCall
import per.goweii.wanandroid.app.runtime.AppManager
import per.goweii.wanandroid.data.mapper.toDomain
import per.goweii.wanandroid.data.remote.ApiManager
import per.goweii.wanandroid.data.remote.api.WanApi
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.domain.model.wan.ChapterModel
import per.goweii.wanandroid.domain.model.wan.PageModel
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * 单套系统教程的学习进度快照（按 `tutorialId` 持久化，支持二楼网格卡片与顶部最近学习卡同步展示）。
 *
 * @property chapterIndex 当前学习到的章节序号（1-based，范围 `1..totalChapters`）
 * @property updatedAtMs 最近一次更新进度的 UTC 毫秒时间戳，用于排序选出最近学习的教程
 */
@Serializable
data class TutorialRecentProgress(
    val tutorialId: Int,
    val tutorialName: String,
    val chapterTitle: String,
    val chapterUrl: String,
    val chapterIndex: Int,
    val totalChapters: Int,
    val updatedAtMs: Long = System.currentTimeMillis(),
)

/**
 * 教程学习进度本地存储契约（便于单元测试替换为内存实现）。
 */
interface TutorialProgressStore {
    /** 读取最近一次更新学习进度的教程记录。 */
    fun loadRecent(): TutorialRecentProgress?

    /** 读取全部教程的学习进度映射（key 为 `tutorialId`）。 */
    fun loadAll(): Map<Int, TutorialRecentProgress>

    /** 保存或更新指定教程的学习进度。 */
    fun saveRecent(progress: TutorialRecentProgress)

    /** 清空所有已保存的教程学习进度。 */
    fun clear()
}

/**
 * 基于 SharedPreferences + kotlinx.serialization 的轻量教程进度存储。
 *
 * 读取时自动兼容旧版单条进度键（`recent_tutorial_progress`），并在下次写入时完成迁移清理；
 * 反序列化异常时静默降级为空集合，避免本地脏数据导致崩溃。
 */
class SharedPrefsTutorialProgressStore(
    context: Context,
    private val json: Json = NetworkConfig.DEFAULT_JSON,
    prefsName: String = PREFS_NAME,
) : TutorialProgressStore {

    private val prefs = context.applicationContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE)

    override fun loadRecent(): TutorialRecentProgress? =
        loadAll().values.maxByOrNull { it.updatedAtMs }

    override fun loadAll(): Map<Int, TutorialRecentProgress> {
        val rawProgressMapJson = prefs.getString(KEY_ALL_PROGRESS, null)
        if (!rawProgressMapJson.isNullOrBlank()) {
            val decodedProgressMap = runCatching {
                json.decodeFromString<Map<Int, TutorialRecentProgress>>(rawProgressMapJson)
            }.getOrNull()
            if (decodedProgressMap != null) return decodedProgressMap
        }
        // 新键缺失或损坏时，回退读取旧版单条进度键以兼容历史版本升级
        val legacyProgressJson = prefs.getString(KEY_LEGACY_RECENT_PROGRESS, null) ?: return emptyMap()
        val legacyProgress = runCatching {
            json.decodeFromString<TutorialRecentProgress>(legacyProgressJson)
        }.getOrNull() ?: return emptyMap()
        return mapOf(legacyProgress.tutorialId to legacyProgress)
    }

    override fun saveRecent(progress: TutorialRecentProgress) {
        val updatedProgressMap = loadAll().toMutableMap().apply {
            put(progress.tutorialId, progress)
        }
        val encodedProgressMap = json.encodeToString(updatedProgressMap)
        prefs.edit {
            putString(KEY_ALL_PROGRESS, encodedProgressMap)
            // 写入多课程映射后清理旧版单条键，完成懒迁移
            remove(KEY_LEGACY_RECENT_PROGRESS)
        }
    }

    override fun clear() {
        prefs.edit {
            remove(KEY_ALL_PROGRESS)
            remove(KEY_LEGACY_RECENT_PROGRESS)
        }
    }

    private companion object {
        const val PREFS_NAME = "wanandroid_tutorial_progress"
        const val KEY_ALL_PROGRESS = "all_tutorial_progress"
        const val KEY_LEGACY_RECENT_PROGRESS = "recent_tutorial_progress"
    }
}

/**
 * 系统教程数据仓库：拉取官方教程清单、章节目录及读写本地各套教程学习进度。
 */
class TutorialRepository(
    private val wanApi: WanApi = ApiManager.wanApi,
    private val progressStore: TutorialProgressStore = SharedPrefsTutorialProgressStore(AppManager.app),
) {

    /** 拉取官方系统教程清单（仅保留可见且名称非空的教程，按 `order` 升序排列）。 */
    suspend fun getTutorials(): AppResult<List<ChapterModel>> = runNetworkCall {
        wanApi.getTutorials()
            .requireData()
            .filter { it.visible == CHAPTER_VISIBLE && it.name.isNotBlank() }
            .sortedBy { it.order }
            .map { it.toDomain() }
    }

    /**
     * 拉取指定教程下的章节文章分页列表（[page] 为 0-based 页码）。
     * 固定传入 `orderType = 1` 以按官方正序目录返回章节。
     */
    suspend fun getTutorialArticles(
        chapterId: Int,
        page: Int = 0,
    ): AppResult<PageModel<ArticleModel>> = runNetworkCall {
        wanApi.getTutorialArticles(
            page = page,
            chapterId = chapterId,
            orderType = ORDER_TYPE_ASCENDING,
        ).requireData().toDomain { it.toDomain(isTop = false) }
    }

    /** 读取最近一次学习的教程进度，尚无记录时返回 `null`。 */
    fun getRecentProgress(): TutorialRecentProgress? = progressStore.loadRecent()

    /** 读取本地已记录的全部教程学习进度映射（key 为 `tutorialId`）。 */
    fun getAllProgress(): Map<Int, TutorialRecentProgress> = progressStore.loadAll()

    /** 持久化最新一次章节学习进度。 */
    fun saveRecentProgress(progress: TutorialRecentProgress) {
        progressStore.saveRecent(progress)
    }

    companion object {
        private const val CHAPTER_VISIBLE = 1
        private const val ORDER_TYPE_ASCENDING = 1

        @Volatile
        private var instance: TutorialRepository? = null

        /** 获取全局 [TutorialRepository] 单例。 */
        fun getInstance(): TutorialRepository = instance ?: synchronized(this) {
            instance ?: TutorialRepository(
                wanApi = ApiManager.wanApi,
                progressStore = SharedPrefsTutorialProgressStore(AppManager.app),
            ).also { instance = it }
        }
    }
}
