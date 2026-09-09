package com.ryan.wanandroid.common.utils

import android.animation.ObjectAnimator
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import androidx.core.view.OnApplyWindowInsetsListener
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsAnimationCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.ryan.wanandroid.common.ext.dpToPx
import com.ryan.wanandroid.common.utils.KeyboardOverlapHelper.attach
import com.ryan.wanandroid.common.utils.KeyboardOverlapHelper.currentOverlap

/**
 * 软键盘弹出/收起时，将被遮挡的 [container] 上移，露出 [targets] 中
 * 位置最靠下的那个 view；键盘收起、或者键盘虽然弹出但并未真正遮挡到
 * 任何 [targets] 时，[container] 都会保持原位或自动归位。
 *
 * 整体设计取代了传统"测量根布局高度变化来猜测键盘弹出"的旧方案，改用
 * 官方 WindowInsets API 拿到键盘的精确高度，按版本分两条路径实现：
 *
 * - **API 30+**：[WindowInsetsAnimationCompat.Callback] 可以拿到键盘弹出/收起
 *   动画过程中的每一帧 insets 值（[onProgress]），所以位移和键盘动画是逐帧
 *   同步的，视觉上完全跟手，没有任何延迟感。
 * - **API 24-29**：系统不会回调动画过程中的中间帧，[onApplyWindowInsets] 只能
 *   拿到动画开始前/结束后的最终状态，因此退化为：监听到目标状态后，自己用
 *   [ObjectAnimator] 模拟一段近似的过渡动画，体验上会比 API 30+ 略生硬，
 *   但功能完全等价。
 *
 * ### 用法
 * ```
 * KeyboardOverlapHelper.attach(
 *     lifecycleOwner = this,           // 可选，传入后会在 ON_DESTROY 时自动 detach
 *     rootView = vb.root,
 *     container = vb.rlInput,
 *     targets = arrayOf(vb.svSubmit, vb.pivPassword)
 * )
 * ```
 * 如果不传 [LifecycleOwner]，需要调用方自行在合适的时机（通常是
 * `onDestroy`/`onDestroyView`）调用返回值的 [Binding.detach]，避免监听器
 * 在页面销毁后继续持有 view 引用。
 */
object KeyboardOverlapHelper {
    
    /** 上移后与键盘顶部预留的默认间距（dp），避免内容贴着键盘边缘 */
    private const val DEFAULT_GAP_DP = 10
    
    /** API 24-29 上模拟过渡动画的默认时长（ms） */
    private const val DEFAULT_ANIM_DURATION = 250L
    
    /**
     * 判定"是否存在遮挡"时使用的容差（dp）。
     *
     * 必要性：[currentOverlap] 的计算链路里，[View.getLocationOnScreen] 返回的是
     * 整数像素坐标，而 [View.getTranslationY] 是浮点数，两者相减再转 Int 的过程中，
     * 即便逻辑上"恰好没有遮挡"，也几乎不可能精确算出 0——往往会残留 1~2px 的误差
     * （动画过程中的浮点截断、坐标系换算误差等来源）。如果不做容差过滤，这种噪声
     * 会被 `overlap > 0` 的判断当成"存在遮挡"，进而把整段 [gapDp] 间距加上去，
     * 在视觉上表现为一次不该发生的、突兀的位移跳变。
     */
    private const val OVERLAP_TOLERANCE_DP = 2
    
    /**
     * 绑定遮挡上移逻辑。
     *
     * @param rootView 用于监听 insets 变化的根布局，通常是 Activity/Fragment 的最外层
     *                 view。要求它能收到完整未被截断的 IME insets（即没有被更上层的
     *                 view 提前消费掉），否则键盘高度会读取不到。
     * @param container 实际发生位移的容器，可以和 [rootView] 是同一个 view，也可以是
     *                  其子 view，工具类只会修改它的 [View.translationY]。
     * @param targets 表单内"必须保证不被键盘遮挡"的关键 view，可以传多个；内部会自动
     *                取这些 view 中 bottom 坐标最大（也就是视觉上最靠下）的那个作为
     *                判断基准，调用方不需要自己排序。
     * @param gapDp 上移到位后，[targets] 最底部与键盘顶部之间预留的间距，单位 dp，
     *              默认 12dp；传 0 即可让内容贴键盘边缘、无间隙。
     * @param animDurationMs 仅 API 24-29 生效：模拟过渡动画的时长，单位 ms。
     * @param lifecycleOwner 可选。传入后会监听其生命周期，在进入 [Lifecycle.Event.ON_DESTROY]
     *                       时自动调用 [Binding.detach]，调用方不需要手动管理解绑时机。
     * @return 解绑句柄。不传 [lifecycleOwner] 时，调用方必须在页面销毁时手动调用
     *         其 [Binding.detach]，否则监听器会随 view 树继续存活造成隐性泄漏。
     */
    @JvmStatic
    fun attach(
        rootView: View,
        container: View,
        targets: Array<out View>,
        gapDp: Int = DEFAULT_GAP_DP,
        animDurationMs: Long = DEFAULT_ANIM_DURATION,
        lifecycleOwner: LifecycleOwner? = null
    ): Binding {
        require(targets.isNotEmpty()) { "targets 不能为空，至少传入一个需要露出的 view" }
        
        val gapPx = gapDp.dpToPx
        val tolerancePx = OVERLAP_TOLERANCE_DP.dpToPx
        
        val binding = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            attachWithAnimationCallback(rootView, container, targets, gapPx, tolerancePx)
        } else {
            attachWithLegacyAnimator(rootView, container, targets, gapPx, tolerancePx, animDurationMs)
        }
        
        lifecycleOwner?.let { owner ->
            bindAutoDetach(owner, binding)
        }
        
        return binding
    }
    
    /**
     * 监听 [owner] 的生命周期，在 [Lifecycle.Event.ON_DESTROY] 时自动调用一次 [binding.detach]。
     *
     * 用 [LifecycleEventObserver] 而不是 `DefaultLifecycleObserver`，是因为前者只需要一个
     * lambda 就能实现，不需要额外定义一个内部类去重写一堆不关心的生命周期方法。
     * 观察者自身在触发一次 ON_DESTROY 后会被自动从 Lifecycle 上移除（系统行为），
     * 不需要再手动 removeObserver。
     */
    private fun bindAutoDetach(owner: LifecycleOwner, binding: Binding) {
        owner.lifecycle.addObserver(LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_DESTROY) {
                binding.detach()
            }
        })
    }
    
    // ---------------------------------------------------------------------
    // API 30+：WindowInsetsAnimationCompat 逐帧跟随系统键盘动画
    // ---------------------------------------------------------------------
    
    /**
     * API 30+ 实现：注册 [WindowInsetsAnimationCompat.Callback]，在键盘弹出/收起
     * 动画的每一帧都会收到回调，据此实时计算并设置 [container] 的位移。
     *
     * [WindowInsetsAnimationCompat.Callback] 构造时传入的 `DISPATCH_MODE_STOP` 表示：
     * 这个 insets 动画事件只在当前注册的 view（也就是 [rootView]）上处理，不再继续
     * 往下分发给子 view，避免子 view 上如果也注册了类似回调导致重复处理。
     */
    private fun attachWithAnimationCallback(
        rootView: View,
        container: View,
        targets: Array<out View>,
        gapPx: Int,
        tolerancePx: Int
    ): Binding {
        // 动画开始前的位移值和键盘高度，作为收起阶段插值计算的起点
        var startTranslationY = 0f
        var startKeyboardHeight = 0
        
        val callback = object : WindowInsetsAnimationCompat.Callback(DISPATCH_MODE_STOP) {
            
            /**
             * 动画即将开始时调用一次，先把"起点状态"记录下来。
             * 这是为了在 [onProgress] 的收起分支里，能按"键盘收起的完成比例"
             * 对 [startTranslationY] 做线性插值，让收起过程的位移曲线和键盘
             * 收起的视觉节奏保持一致，而不是凭空套用 [currentOverlap] 在
             * 中间某一帧算出的、可能已经失真的瞬时值。
             */
            override fun onPrepare(animation: WindowInsetsAnimationCompat) {
                startTranslationY = container.translationY
                startKeyboardHeight = ViewCompat.getRootWindowInsets(rootView)
                    ?.getInsets(WindowInsetsCompat.Type.ime())?.bottom ?: 0
            }
            
            /**
             * 动画运行期间，每一帧都会回调一次，[insets] 里包含了当前帧键盘的
             * 实时高度。在这里区分"弹起"和"收起"两种场景，分别用不同的计算方式：
             *
             * - 弹起：键盘越来越高，直接根据当前帧算出的遮挡深度实时计算位移，
             *   这样位移会紧跟着键盘升起的节奏同步增加。
             * - 收起：如果同样用"实时遮挡深度"来算，键盘完全收起前的最后几帧，
             *   遮挡深度会先变成 0（因为键盘还没完全降到底，但已经低于内容底部），
             *   导致位移提前归零、和键盘还没完全收起的视觉不同步，看起来像是
             *   "内容比键盘先到位"。所以收起阶段改用线性插值：用当前键盘高度
             *   占起始高度的比例，去缩放起始位移量，保证位移归零的速度和键盘
             *   降下去的速度完全同步。
             */
            override fun onProgress(
                insets: WindowInsetsCompat,
                runningAnimations: MutableList<WindowInsetsAnimationCompat>
            ): WindowInsetsCompat {
                val keyboardHeight = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
                val overlap = currentOverlap(container, targets, keyboardHeight)
                
                container.translationY = if (keyboardHeight > startKeyboardHeight) {
                    // 弹起阶段：遮挡深度超过容差才上移，否则视为没有遮挡
                    if (overlap > tolerancePx) -(overlap + gapPx).toFloat() else 0f
                } else {
                    // 收起阶段：按"当前键盘高度 / 起始键盘高度"的比例，
                    // 把起始位移量线性缩放到 0
                    val fraction = if (startKeyboardHeight == 0) 0f
                    else keyboardHeight.toFloat() / startKeyboardHeight
                    startTranslationY * fraction
                }
                return insets
            }
            
            /**
             * 动画结束后调用一次，用当前真实键盘高度重新计算一次最终位移并强制赋值。
             * 这一步是必要的兜底：[onProgress] 里的插值计算是连续近似值，动画结束
             * 那一刻未必能精确停在该停的位置（尤其是收起阶段的比例缩放，理论上
             * fraction 应该正好是 0，但浮点运算不保证绝对精确），这里用真实的、
             * 离散的 insets 状态再校正一次，消除任何可能残留的微小误差。
             */
            override fun onEnd(animation: WindowInsetsAnimationCompat) {
                val keyboardHeight = ViewCompat.getRootWindowInsets(rootView)
                    ?.getInsets(WindowInsetsCompat.Type.ime())?.bottom ?: 0
                val overlap = currentOverlap(container, targets, keyboardHeight)
                container.translationY = if (overlap > tolerancePx) {
                    -(overlap + gapPx).toFloat()
                } else {
                    0f
                }
            }
        }
        
        ViewCompat.setWindowInsetsAnimationCallback(rootView, callback)
        
        return Binding {
            ViewCompat.setWindowInsetsAnimationCallback(rootView, null)
        }
    }
    
    // ---------------------------------------------------------------------
    // API 24-29：没有逐帧回调能力，用 OnApplyWindowInsetsListener + ObjectAnimator 模拟
    // ---------------------------------------------------------------------
    
    /**
     * API 24-29 实现：[WindowInsetsAnimationCompat.Callback] 在这个版本区间不会被
     * 系统真正调用，只能退而求其次，监听 [OnApplyWindowInsetsListener]——它只会在
     * insets 发生变化的"最终状态"触发（没有中间帧），所以收到回调后自己起一个
     * [ObjectAnimator] 去模拟从当前值过渡到目标值的动画效果。
     */
    private fun attachWithLegacyAnimator(
        rootView: View,
        container: View,
        targets: Array<out View>,
        gapPx: Int,
        tolerancePx: Int,
        animDurationMs: Long
    ): Binding {
        // 记录上一次设定的目标位移值，避免目标值没变时重复触发一次没有意义的新动画
        var lastTargetTranslationY = 0f
        var animator: ObjectAnimator? = null
        
        // 每次收到 insets 回调就递增一次。这个序列号的作用是给每次回调
        // 排进消息队列的 post 任务做"过期校验"：
        //
        // 键盘收起过程中，系统可能短时间内连续触发好几次 onApplyWindowInsets
        // 回调，每次回调内部都用 rootView.post { ... } 把计算逻辑推迟到下一帧
        // 执行（为了保证布局已经测量完成、view 坐标是准确的）。问题是，这些
        // post 任务是异步排队的，先回调的任务不一定先执行完；如果不加任何
        // 控制，后执行的任务可能会用一份"过期的 insets 快照"覆盖掉刚刚被更
        // 新 insets 计算出的正确结果，导致 container 出现一次错误的瞬时跳动，
        // 然后又被下一帧纠正回来——这种"先错后对"的过程肉眼看就是一次诡异
        // 的抖动。
        //
        // 解法：每次回调都生成一个递增的序列号并随闭包传给对应的 post 任务，
        // 任务真正执行时检查自己的序列号是否还是"最新的"，如果在排队期间
        // 又有更新的回调发生（说明 requestSeq 已被后来者继续递增），就直接
        // 丢弃这次过期任务，只让最新一次的计算结果生效。
        var requestSeq = 0
        
        val listener = OnApplyWindowInsetsListener { v, insets ->
            val imeInsets = insets.getInsets(WindowInsetsCompat.Type.ime())
            val imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())
            
            val mySeq = ++requestSeq
            
            // post 到下一帧执行，确保此时布局已完成测量，getLocationOnScreen
            // 能拿到准确的、最新的 view 坐标
            rootView.post {
                if (mySeq != requestSeq) return@post // 已过期，直接丢弃
                
                // 键盘明确不可见时，直接判定为无遮挡，不再走坐标计算这条路径——
                // 一是没必要，二是避免用可能还残留中间值的 imeInsets.bottom 参与运算
                val overlap = if (imeVisible) currentOverlap(container, targets, imeInsets.bottom) else 0
                val targetTranslationY = if (overlap > tolerancePx) {
                    -(overlap + gapPx).toFloat()
                } else {
                    0f
                }
                
                // 目标值和上次相同，说明这次回调不需要产生任何新动画，直接跳过
                if (targetTranslationY == lastTargetTranslationY) return@post
                lastTargetTranslationY = targetTranslationY
                
                // 开始新动画前，先取消上一个可能还没播完的动画，避免两个动画
                // 同时操作同一个属性产生冲突
                animator?.cancel()
                animator = ObjectAnimator.ofFloat(
                    container, View.TRANSLATION_Y, container.translationY, targetTranslationY
                ).apply {
                    duration = animDurationMs
                    interpolator = DecelerateInterpolator() // 减速收尾，视觉上更平稳自然
                    start()
                }
            }
            
            ViewCompat.onApplyWindowInsets(v, insets)
        }
        
        ViewCompat.setOnApplyWindowInsetsListener(rootView, listener)
        
        return Binding {
            ViewCompat.setOnApplyWindowInsetsListener(rootView, null)
            // 递增序列号，让任何已经排队但还没轮到执行的旧 post 任务在校验时
            // 自动判定为过期，不会在 detach 之后还去触碰 container
            requestSeq++
            animator?.cancel()
        }
    }
    
    /**
     * 计算 [targets] 中最靠下的 view，相对"键盘顶部"产生了多少像素的遮挡。
     *
     * 计算步骤：
     * 1. 拿到 view 树根节点的整体高度 [rootHeight]（即屏幕可用高度），
     *    减去当前键盘高度，得到"键盘顶部在屏幕上的 y 坐标" [keyboardTop]——
     *    键盘是从屏幕底部往上长出来的，所以键盘顶部的位置就是屏幕底部往上
     *    退让一个键盘高度的距离。
     * 2. 遍历 [targets]，用 [View.getLocationOnScreen] 拿到每个 view
     *    在屏幕上的真实坐标。注意这个坐标是"当前帧、已经包含了 container
     *    位移之后"的坐标，而不是 view 在未发生任何位移时、原本应该在的位置。
     *    要把它换算回"原始未位移坐标"，需要减去 [container] 当前已经施加的
     *    [View.getTranslationY]：
     *    `真实屏幕坐标 = 原始坐标 + translationY`
     *    `=> 原始坐标 = 真实屏幕坐标 - translationY`
     *    如果不做这一步换算，每一帧的计算都会在"上一帧已经施加的位移"基础上
     *    重复叠加，导致位移量越滚越大或者来回震荡。
     * 3. 取所有 [targets] 换算后 bottom 坐标里最大（也就是最靠下）的那个，
     *    作为本次判断的基准——只要它没被遮住，比它更靠上的其他 target
     *    自然也不会被遮住。
     * 4. 用基准坐标减去 [keyboardTop]：如果结果是正数，说明这个 view 的
     *    底部已经超出了键盘顶部的范围，正数的大小就是具体被遮住的像素深度；
     *    如果结果是负数或 0，说明完全没有遮挡。
     */
    private fun currentOverlap(container: View, targets: Array<out View>, keyboardHeight: Int): Int {
        if (keyboardHeight <= 0) return 0
        
        val rootHeight = (container.rootView as? ViewGroup)?.height ?: container.rootView.height
        val keyboardTop = rootHeight - keyboardHeight
        
        val bottomMostBottom = targets.maxOf { target ->
            val location = IntArray(2)
            target.getLocationOnScreen(location)
            location[1] + target.height - container.translationY
        }
        
        return (bottomMostBottom - keyboardTop).toInt()
    }
    
    /** [attach] 返回的解绑句柄，调用 [detach] 即可移除所有已注册的监听器/回调 */
    fun interface Binding {
        fun detach()
    }
}