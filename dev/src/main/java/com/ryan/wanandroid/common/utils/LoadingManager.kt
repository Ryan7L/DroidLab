package com.ryan.wanandroid.common.utils

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.utils.LoadingManager.Companion.MIN_BAR_SHOW_TIME
import per.goweii.actionbarex.ActionBarEx
import per.goweii.anylayer.dialog.DialogLayer
import per.goweii.anylayer.ktx.backgroundColorInt
import per.goweii.anylayer.ktx.cancelableOnClickKeyBack
import per.goweii.anylayer.ktx.cancelableOnTouchOutside
import per.goweii.anylayer.ktx.contentAnimator
import per.goweii.anylayer.ktx.contentView
import per.goweii.anylayer.ktx.gravity
import per.goweii.anylayer.utils.AnimatorHelper

/**
 * Loading 状态管理器，整合了 LoadingDialog（弹窗式加载）与 LoadingBarManager（ActionBar 前景层加载条）。
 *
 * 设计思路：
 * - 通过引用计数（count）支持嵌套调用：多次 show() 后需要相同次数的 dismiss() 才会真正隐藏。
 * - 弹窗（DIALOG）和加载条（BAR）彼此独立管理，互不干扰。
 * - ActionBarEx 采用懒加载策略，仅在首次使用时遍历视图树查找，避免重复遍历。
 * - clear() 会同时重置 ActionBarEx 的查找状态，以应对视图树重建（如横竖屏切换）的场景。
 *
 * ⚠️ Context 持有说明：
 * 构造函数持有的 Context 仅用于创建 DialogLayer。
 * 传入 Activity Context 时，请务必在 Activity.onDestroy() 中调用 clear()，
 * 并确保 LoadingManager 实例不超出 Activity 的生命周期，以避免内存泄漏。
 *
 * 典型用法：
 * ```
 * // 在 Activity/Fragment 中
 * private val loadingManager by lazy { LoadingManager(this, binding.root) }
 *
 * fun fetchData() {
 *     loadingManager.show(LoadingType.BAR)
 *     viewModel.loadData { loadingManager.dismiss(LoadingType.BAR) }
 * }
 *
 * override fun onDestroy() {
 *     super.onDestroy()
 *     loadingManager.clear()
 * }
 * ```
 *
 * @param context  用于创建 DialogLayer 的 Context，请传入 Activity Context，
 *                 并保证其生命周期与 LoadingManager 一致。
 * @param rootView 用于遍历视图树查找 ActionBarEx 的根视图。
 */
class LoadingManager(
    private val context: Context,
    private val rootView: View,
) {
    
    // -------------------------------------------------------------------------
    // region Dialog Loading
    // -------------------------------------------------------------------------
    
    /** 当前展示的 DialogLayer 实例，未显示时为 null。 */
    private var loadingDialog: DialogLayer? = null
    
    /**
     * 弹窗的引用计数。
     * 每次 showLoadingDialog() 时 +1，每次 dismissLoadingDialog() 时 -1，
     * 归零时才真正关闭弹窗。
     */
    private var dialogShowCount = 0
    
    /**
     * 显示加载弹窗。
     *
     * 仅当引用计数为 0（即弹窗尚未显示）时才创建并展示 DialogLayer，
     * 随后将计数 +1，支持嵌套调用。
     */
    private fun showLoadingDialog() {
        if (dialogShowCount <= 0) {
            dialogShowCount = 0 // 防止计数因异常变为负数
            loadingDialog = DialogLayer(context).apply {
                contentView(R.layout.dialog_loading).backgroundColorInt(Color.TRANSPARENT)
                    .cancelableOnTouchOutside(false)  // 点击外部不关闭
                    .cancelableOnClickKeyBack(false)  // 返回键不关闭
                    .gravity(Gravity.CENTER).contentAnimator(
                        onIn = { AnimatorHelper.createZoomInAnim(it).setDuration(ANIM_DURATION) },
                        onOut = { AnimatorHelper.createZoomOutAnim(it).setDuration(ANIM_DURATION) },
                    )
            }
            loadingDialog?.show()
        }
        dialogShowCount++
    }
    
    /**
     * 关闭加载弹窗。
     *
     * 将引用计数 -1，只有计数归零时才真正执行 dismiss 并释放 DialogLayer 引用。
     * 若计数已经为 0（即未配对调用）则直接返回，避免重复 dismiss。
     */
    private fun dismissLoadingDialog() {
        if (dialogShowCount <= 0) return // 守卫：防止未配对的 dismiss 调用
        
        dialogShowCount--
        if (dialogShowCount <= 0) {
            loadingDialog?.dismiss(false)
            loadingDialog = null
            dialogShowCount = 0 // 兜底归零，防止负数
        }
    }
    
    // endregion
    
    // -------------------------------------------------------------------------
    // region Bar Loading
    // -------------------------------------------------------------------------
    
    /**
     * 标记是否已执行过 ActionBarEx 的查找。
     *
     * 为 false 时表示尚未查找，为 true 时表示已查找（无论结果是否为 null）。
     * clear() 会将其重置为 false，以支持视图树重建后重新查找。
     */
    private var hasTryToFindActionBarEx = false
    
    /**
     * 懒查找到的 ActionBarEx 实例。
     *
     * 找不到时为 null，clear() 会将其置空以释放视图引用，防止内存泄漏。
     */
    private var actionBarEx: ActionBarEx? = null
    
    /** 记录加载条开始显示的时间戳（毫秒），用于计算最短展示时长的补偿延迟。 */
    private var barShowTime = 0L
    
    /**
     * 加载条的引用计数，逻辑同 [dialogShowCount]。
     * 注意：仅在成功找到 ActionBarEx 的情况下才会发生变化。
     */
    private var barCount = 0
    
    /**
     * 隐藏加载条的 Runnable，通过 postDelayed 在最短展示时长结束后执行。
     *
     * 复用同一个实例，以便通过 removeCallbacks 精确取消待执行的隐藏任务。
     * 使用 safe-call（?.）访问 actionBarEx，防止 clear() 后回调仍被执行时出现 NPE。
     */
    private val hideBarRunnable = Runnable {
        actionBarEx?.foregroundLayer?.visibility = View.GONE
    }
    
    /**
     * 显示 ActionBar 的前景加载条。
     *
     * 仅当引用计数为 0 时才真正执行显示逻辑，并记录当前时间戳；
     * 若 ActionBarEx 不存在（视图树中未找到），则静默忽略，不影响其他功能。
     */
    private fun showLoadingBar() {
        tryToFindActionBarEx()
        
        // 找不到 ActionBarEx 时直接返回，barCount 不做变动
        val bar = actionBarEx ?: return
        
        if (barCount <= 0) {
            barCount = 0 // 防止负数
            bar.removeCallbacks(hideBarRunnable) // 取消可能挂起的隐藏任务
            barShowTime = System.currentTimeMillis()
            bar.foregroundLayer.visibility = View.VISIBLE
        }
        barCount++
    }
    
    /**
     * 关闭 ActionBar 的前景加载条。
     *
     * 引用计数归零后，计算距最短展示时长（[MIN_BAR_SHOW_TIME]）的剩余时间，
     * 通过 postDelayed 延迟隐藏，保证动画/交互体验流畅，不会因接口过快返回而一闪而过。
     *
     * 守卫逻辑提前到 let 外部，避免在 lambda 内使用 return 时语义不清晰的问题。
     */
    private fun dismissLoadingBar() {
        // 守卫：防止未配对的 dismiss 调用，且放在 let 外部语义更清晰
        if (barCount <= 0) return
        
        tryToFindActionBarEx()
        
        // 找不到 ActionBarEx 时直接返回，barCount 不做变动
        val bar = actionBarEx ?: return
        
        barCount--
        if (barCount == 0) {
            val elapsed = System.currentTimeMillis() - barShowTime
            // 若展示时间不足最短时长，补偿剩余延迟；否则延迟为 0，立即执行
            val delay = (MIN_BAR_SHOW_TIME - elapsed).coerceAtLeast(0)
            bar.postDelayed(hideBarRunnable, delay)
        }
    }
    
    /**
     * 懒加载：若尚未查找过 ActionBarEx，则遍历 rootView 视图树查找并缓存结果。
     *
     * 结果（包括未找到的 null）只查找一次，后续调用直接复用缓存。
     * clear() 会重置查找状态，以支持横竖屏切换等视图树重建的场景。
     */
    private fun tryToFindActionBarEx() {
        if (!hasTryToFindActionBarEx) {
            hasTryToFindActionBarEx = true
            actionBarEx = findActionBarEx(rootView)
        }
    }
    
    /**
     * 深度优先递归遍历视图树，查找第一个 [ActionBarEx] 实例。
     *
     * @param view 当前遍历节点
     * @return 找到的 [ActionBarEx]，未找到时返回 null
     */
    private fun findActionBarEx(view: View): ActionBarEx? {
        if (view is ActionBarEx) return view
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                findActionBarEx(view.getChildAt(i))?.let { return it }
            }
        }
        return null
    }
    
    // endregion
    
    // -------------------------------------------------------------------------
    // region Public API
    // -------------------------------------------------------------------------
    
    /**
     * 显示指定类型的加载状态。
     *
     * 支持嵌套调用：每次 [show] 必须对应一次 [dismiss]，
     * 仅当所有 show 都被配对 dismiss 后，加载 UI 才会真正消失。
     *
     * @param type 加载类型，见 [LoadingType]
     */
    fun show(type: LoadingType) {
        when (type) {
            LoadingType.DIALOG -> showLoadingDialog()
            LoadingType.BAR -> showLoadingBar()
        }
    }
    
    /**
     * 关闭指定类型的加载状态。
     *
     * 引用计数归零后才真正隐藏 UI；多余的 dismiss 调用会被静默忽略。
     *
     * @param type 加载类型，见 [LoadingType]
     */
    fun dismiss(type: LoadingType) {
        when (type) {
            LoadingType.DIALOG -> dismissLoadingDialog()
            LoadingType.BAR -> dismissLoadingBar()
        }
    }
    
    /**
     * 强制清除所有加载状态，重置全部内部状态。
     *
     * 适用场景：
     * - Activity/Fragment onDestroy() 时调用，防止 UI 残留和内存泄漏。
     * - 异常流程中断时调用，确保引用计数和 UI 状态一致。
     * - 横竖屏切换导致视图树重建后调用，使 ActionBarEx 能够重新查找。
     *
     * 调用后可继续使用 [show]/[dismiss]，内部状态会在下次调用时重新初始化。
     */
    fun clear() {
        // 清除加载条：移除待执行的隐藏任务，立即隐藏前景层，重置计数
        actionBarEx?.let { bar ->
            bar.removeCallbacks(hideBarRunnable)
            bar.foregroundLayer.visibility = View.GONE
        }
        barCount = 0
        
        // 重置 ActionBarEx 查找状态，释放旧视图引用，防止内存泄漏
        // 下次调用 showLoadingBar/dismissLoadingBar 时将重新遍历视图树
        hasTryToFindActionBarEx = false
        actionBarEx = null
        
        // 清除弹窗：立即关闭（跳过退出动画），释放 DialogLayer 引用，重置计数
        loadingDialog?.dismiss(false)
        loadingDialog = null
        dialogShowCount = 0
    }
    
    // endregion
    
    companion object {
        /** 弹窗进入/退出动画时长（毫秒）。 */
        private const val ANIM_DURATION = 200L
        
        /**
         * 加载条最短展示时长（毫秒）。
         *
         * dismiss 时若实际展示时间不足此值，会通过 postDelayed 补偿剩余时间后再隐藏，
         * 避免加载条因接口响应过快而一闪而过，影响用户体验。
         */
        private const val MIN_BAR_SHOW_TIME = 500L
    }
}

/**
 * 加载状态的展示类型。
 *
 * @property DIALOG 全屏居中的弹窗式 Loading，适用于需要阻止用户操作的场景（如提交表单、支付等）。
 * @property BAR    ActionBar 前景层的进度条式 Loading，适用于页面级数据加载，不阻断用户交互。
 */
enum class LoadingType {
    DIALOG, BAR,
}