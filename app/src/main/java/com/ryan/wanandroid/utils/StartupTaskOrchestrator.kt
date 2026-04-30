package com.ryan.wanandroid.utils

import com.ryan.wanandroid.model.entity.BookmarkEntity
import com.ryan.wanandroid.model.model.SplashAdModel
import com.ryan.wanandroid.model.model.AppUpdateModel
import com.ryan.wanandroid.utils.wanpwd.WanPwdParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/**
 * 启动任务编排器（无 UI 依赖）
 *
 * 通过 [commands] Flow 向外发射 [StartupCommand]，
 * 由收集方（MainActivity）负责执行具体 UI 操作并回调 complete()。
 *
 * Orchestrator 自身完全不持有 Context / View 引用，可在 ViewModel 中创建，
 * 也可作为独立对象在 Activity 中构建并传入 [scope]。
 */
class StartupTaskOrchestrator(private val scope: CoroutineScope) {
    
    companion object {
        const val TASK_PRIVACY     = "PrivacyPolicy"
        const val TASK_UPDATE      = "Update"
        const val TASK_UPDATE_BETA = "BetaUpdate"
        const val TASK_DOWNLOAD    = "Download"
        const val TASK_POP_UP_AD   = "Advert"
        const val TASK_PWD         = "WanPwd"
        const val TASK_COPY        = "CopiedLink"
        const val TASK_BOOKMARK    = "ReadLater"
    }
    
    // Channel 容量为 1，保证命令被串行消费
    private val _commands = Channel<StartupCommand>(capacity = Channel.BUFFERED)
    
    /** Activity 订阅此 Flow 接收并执行命令 */
    val commands: Flow<StartupCommand> = _commands.receiveAsFlow()
    
    private val taskQueue = PredefinedTaskQueue()
    
    val isQueueCompleted: Boolean get() = taskQueue.isCompleted
    
    // ── 初始化 ─────────────────────────────────────────────────────────────────
    
    fun init() {
        listOf(
            TASK_PRIVACY, TASK_UPDATE, TASK_UPDATE_BETA, TASK_DOWNLOAD,
            TASK_POP_UP_AD, TASK_PWD, TASK_COPY, TASK_BOOKMARK,
        ).forEach { taskQueue.append(PredefinedTaskQueue.Task(it)) }
        
        taskQueue.get(TASK_PRIVACY).runnable { completion ->
            emit(StartupCommand.ShowPrivacyPolicy { completion.complete() })
        }
        
        taskQueue.start()
    }
    
    // ── 剪贴板回调 ─────────────────────────────────────────────────────────────
    
    fun onCopiedLink(link: String) {
        taskQueue.get(TASK_PWD).complete()
        val task       = taskQueue.get(TASK_COPY)
        val awaitDismiss = !taskQueue.isCompleted && !task.isCompleted
        if (awaitDismiss) {
            task.runnable { completion ->
                emit(StartupCommand.ShowCopiedLinkDialog(link, awaitDismiss = true) {
                    completion.complete()
                })
            }
        } else {
            emit(StartupCommand.ShowCopiedLinkDialog(link, awaitDismiss = false) {})
        }
    }
    
    fun onCopiedPwd(parser: WanPwdParser) {
        taskQueue.get(TASK_COPY).complete()
        val task       = taskQueue.get(TASK_PWD)
        val awaitDismiss = !taskQueue.isCompleted && !task.isCompleted
        if (awaitDismiss) {
            task.runnable { completion ->
                emit(StartupCommand.ShowWanPwdDialog(parser, awaitDismiss = true) {
                    completion.complete()
                })
            }
        } else {
            emit(StartupCommand.ShowWanPwdDialog(parser, awaitDismiss = false) {})
        }
    }
    
    fun onCopiedIgnored() = completeTasks(TASK_COPY, TASK_PWD)
    
    // ── ViewModel 事件回调 ─────────────────────────────────────────────────────
    
    fun onAppVersionResult(
        isBeta: Boolean,
        result: Result<AppUpdateModel?>
    ) {
        fun failure() {
            if (isBeta) {
                completeTasks(TASK_UPDATE_BETA, TASK_DOWNLOAD)
            } else {
                completeTasks(TASK_UPDATE, TASK_UPDATE_BETA, TASK_DOWNLOAD)
            }
        }
        
        result
            .mapCatching { it ?: throw NullPointerException("AppUpdateModel is null") }
            .onSuccess { data ->
                if (isBeta) startBetaUpdate(data)
                else startReleaseUpdate(data)
            }
            .onFailure {
                failure()
            }
    }
    
    fun onAdResult(result: Result<SplashAdModel?>) {
        result
            .mapCatching { it ?: throw NullPointerException("SplashAdModel is null") }
            .onSuccess { data ->
                showAdTask(data)
            }
            .onFailure {
                completeTasks(TASK_POP_UP_AD)
            }
    }
    fun onReadLaterResult(result: Result<BookmarkEntity?>) {
        result
            .mapCatching { it ?: throw NullPointerException("BookmarkEntity is null") }
            .onSuccess { entity ->
                showBookmarkTask(entity)
            }
            .onFailure {
                completeTasks(TASK_BOOKMARK)
            }
    }
    
    // ── 私有：更新流程 ─────────────────────────────────────────────────────────
    
    private fun startReleaseUpdate(data: AppUpdateModel) {
        taskQueue.get(TASK_UPDATE).runnable { completion ->
            val shouldForce = AppVersionUtils.shouldForceUpdate(data)
            when {
                shouldForce || AppVersionUtils.shouldUpdate(data) -> {
                    taskQueue.get(TASK_UPDATE_BETA).complete()
                    emitUpdateDialog(data, isBeta = false, completion)
                }
                !AppVersionUtils.isNewest(data) && UserUtils.getInstance().isLogin() -> {
                    emit(StartupCommand.RequestBetaUpdate)
                    completion.complete()
                }
                else -> {
                    completeTasks(TASK_UPDATE_BETA, TASK_DOWNLOAD)
                    completion.complete()
                }
            }
        }
    }
    
    private fun startBetaUpdate(data: AppUpdateModel) {
        taskQueue.get(TASK_UPDATE_BETA).runnable { completion ->
            if (AppVersionUtils.shouldForceUpdate(data) || AppVersionUtils.shouldUpdateBeta(data)) {
                emitUpdateDialog(data, isBeta = true, completion)
            } else {
                completion.complete()
                taskQueue.get(TASK_DOWNLOAD).complete()
            }
        }
    }
    
    private fun emitUpdateDialog(
        data: AppUpdateModel,
        isBeta: Boolean,
        completion: PredefinedTaskQueue.Completion,
    ) {
        emit(StartupCommand.ShowUpdateDialog(
            data     = data,
            isBeta   = isBeta,
            onIgnore = { model ->
                if (isBeta) AppVersionUtils.ignoreBeta(model.versionName, model.versionCode)
                else        AppVersionUtils.ignore(model.versionCode)
            },
            onDownload = { url, urlBackup, isForce -> startDownload(url, urlBackup, isForce) },
            complete   = { completeUpdateThenDownload(completion) },
        ))
    }
    
    private fun startDownload(url: String, urlBackup: String, isForce: Boolean) {
        taskQueue.get(TASK_DOWNLOAD).runnable { completion ->
            emit(StartupCommand.RequestPermissionAndDownload(
                url          = url,
                urlBackup    = urlBackup,
                isForce      = isForce,
                complete     = { completion.complete() },
                onForceRetry = { u, ub -> startDownload(u, ub, isForce = true) },
            ))
        }
    }
    
    private fun completeUpdateThenDownload(completion: PredefinedTaskQueue.Completion) {
        completion.complete()
        if (!taskQueue.get(TASK_DOWNLOAD).isRunnable) {
            taskQueue.get(TASK_DOWNLOAD).complete()
        }
    }
    
    private fun showAdTask(splashAdModel: SplashAdModel) {
        if (!ADUtils.getInstance().shouldShowAD(splashAdModel)) {
            taskQueue.get(TASK_POP_UP_AD).complete()
            return
        }
        taskQueue.get(TASK_POP_UP_AD).runnable { completion ->
            emit(StartupCommand.ShowAdDialog(
                splashAdModel   = splashAdModel,
                onAdShown = { ADUtils.getInstance().setAdShown() },
                complete  = { completion.complete() },
            ))
        }
    }
    
    private fun showBookmarkTask(entity: BookmarkEntity) {
        taskQueue.get(TASK_BOOKMARK).runnable { completion ->
            emit(StartupCommand.ShowBookmarkNotification(entity) { completion.complete() })
        }
    }
    
    // ── 工具 ───────────────────────────────────────────────────────────────────
    
    private fun completeTasks(vararg names: String) =
        names.forEach { taskQueue.get(it).complete() }
    
    /** 在协程作用域内安全发射命令 */
    private fun emit(command: StartupCommand) {
        scope.launch { _commands.send(command) }
    }
}