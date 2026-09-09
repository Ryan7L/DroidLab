package com.ryan.wanandroid.common.utils

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.core.content.getSystemService
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import kotlin.math.abs

/**
 * 视差效果工具类，基于旋转向量传感器驱动任意 ViewGroup 内的子 View 产生多层视差位移与旋转。
 *
 * 典型用法：
 * ```kotlin
 * // 在 Activity / Fragment 中
 * private val parallaxHelper = ParallaxHelper()
 *
 * override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
 *     parallaxHelper.attach(binding.root, viewLifecycleOwner)
 *
 *     parallaxHelper.addTarget(
 *         binding.ivLogo,
 *         ParallaxHelper.Params(deviationX = 20f, deviationY = 20f)
 *     )
 *     parallaxHelper.addTarget(
 *         binding.ivBackground,
 *         ParallaxHelper.Params(deviationX = 8f, deviationY = 8f)
 *     )
 * }
 * ```
 *
 * 若不使用 [LifecycleOwner]（如自定义 View 场景），可手动调用 [onResume] / [onPause] / [onDestroy]
 * 管理生命周期。
 *
 * @param smoothingAlpha 低通滤波系数，范围 (0f, 1f]。
 *   值越小画面越平滑但响应越迟钝；值越大响应越灵敏但可能出现轻微抖动。
 *   默认值 0.15f 在大多数场景下表现良好。
 */
class ParallaxHelper(private val smoothingAlpha: Float = 0.15f) {
    
    // -------------------------------------------------------------------------
    // region 数据结构
    // -------------------------------------------------------------------------
    
    /**
     * 单个 View 的视差参数。
     *
     * @param deviationX  水平方向最大位移（px），手机左右倾斜时生效。
     * @param deviationY  垂直方向最大位移（px），手机前后倾斜时生效。
     * @param rotationX   绕 X 轴最大旋转角度（度）。正值与手机倾斜方向同向，负值反向。
     * @param rotationY   绕 Y 轴最大旋转角度（度）。正值与手机倾斜方向同向，负值反向。
     * @param rotationZ   绕 Z 轴最大旋转角度（度）。正值与手机旋转方向同向，负值反向。
     */
    data class Params(
        val deviationX: Float = 0f,
        
        val deviationY: Float = 0f,
        val rotationX: Float = 0f,
        val rotationY: Float = 0f,
        val rotationZ: Float = 0f,
    ) {
        /** 当所有参数均为 0 时视为无效配置，跳过该 View 的计算以节省开销。 */
        val isEffective: Boolean
            get() = deviationX != 0f || deviationY != 0f ||
                    rotationX != 0f || rotationY != 0f || rotationZ != 0f
    }
    
    /**
     * 目标 View 与其视差参数的组合，以列表形式存储，避免并发遍历与写入时产生冲突。
     */
    private data class Target(val view: View, val params: Params)
    
    // endregion
    
    // -------------------------------------------------------------------------
    // region 内部状态
    // -------------------------------------------------------------------------
    
    /**
     * 目标列表使用 [ArrayList] 存储，所有写操作均在主线程执行，读操作（传感器回调）
     * 访问的是通过 [volatileTargets] 发布的不可变快照，因此无需加锁。
     */
    private val targets = ArrayList<Target>()
    
    /**
     * 供传感器线程读取的目标快照。每次 [targets] 发生变更时，在主线程更新此引用；
     * 传感器线程只读取该引用，不直接访问 [targets]，从而规避跨线程并发问题。
     */
    @Volatile
    private var volatileTargets: List<Target> = emptyList()
    
    /** 传感器管理器，attach 时从 Context 获取。 */
    private var sensorManager: SensorManager? = null
    
    /**
     * 旋转向量传感器（[Sensor.TYPE_ROTATION_VECTOR]），精度优于已废弃的
     * [Sensor.TYPE_ORIENTATION]，且在所有现代 Android 设备上均有软件实现兜底。
     */
    private var rotationSensor: Sensor? = null
    
    /** 当前注册的传感器监听，null 表示未注册。 */
    private var sensorEventListener: SensorEventListener? = null
    
    /**
     * 低通滤波后的平滑角度值（单位：度）。
     * [0] = 绕 X 轴（俯仰，手机前后倾斜）
     * [1] = 绕 Y 轴（偏航，手机左右倾斜）
     * [2] = 绕 Z 轴（滚转，手机顺/逆时针旋转）
     *
     * 初始值全为 NaN，表示尚未收到任何传感器数据，用于跳过首帧滤波以避免从 0 渐变到真实角度。
     */
    private val smoothDegrees = FloatArray(3) { Float.NaN }
    
    /**
     * [SensorManager.getRotationMatrixFromVector] 所需的中间旋转矩阵缓冲区（3×3 = 9 个 float）。
     * 复用此数组以避免在传感器高频回调中频繁分配对象。
     */
    private val rotationMatrix = FloatArray(9)
    
    /**
     * [SensorManager.getOrientation] 的输出缓冲区，存储三轴方向角（弧度）。
     * 同样复用以减少 GC 压力。
     */
    private val orientationAngles = FloatArray(3)
    
    /** 主线程 Handler，用于将传感器数据派发到主线程更新 View 属性。 */
    private val mainHandler = Handler(Looper.getMainLooper())
    
    /** 当前是否处于 resumed 状态（即宿主 Activity/Fragment 可见）。 */
    private var isResumed = false
    
    /**
     * 绑定时持有的 [LifecycleOwner] 引用，用于在 [detach] 时移除生命周期观察者，
     * 防止观察者在 [detach] 后继续触发回调。
     */
    private var lifecycleOwner: LifecycleOwner? = null
    
    /** 注册到 [lifecycleOwner] 的观察者，detach 时需同步移除。 */
    private var lifecycleObserver: DefaultLifecycleObserver? = null
    /**
     * 视差效果的启用开关。
     *
     * 设为 false 时立即注销传感器并重置所有 View 变换；
     * 设为 true 时若其他条件满足（已 resumed、有目标 View）则自动重新注册传感器。
     *
     * 默认为 true，attach 后即生效。
     */
    var isEnabled: Boolean = true
        set(value) {
            if (field == value) return  // 幂等，避免重复触发
            field = value
            if (value) {
                registerSensorIfNeeded()
            } else {
                unregisterSensor()
                targets.forEach { resetView(it.view) }  // 关闭时归位，避免 View 停在偏移位置
            }
        }
    // endregion
    
    // -------------------------------------------------------------------------
    // region 公开 API
    // -------------------------------------------------------------------------
    
    /**
     * 将视差效果绑定到指定容器，并自动跟随 [owner] 的生命周期管理传感器注册/注销。
     *
     * 多次调用会先解绑旧绑定再重新绑定，不会产生重复监听。
     *
     * @param context   用于获取 [SensorManager] 的上下文。
     * @param owner     提供生命周期的宿主（Activity / Fragment）。
     */
    fun attach(context: Context, owner: LifecycleOwner) {
        detach() // 清理上一次绑定，保证状态干净
        
        sensorManager = context.getSystemService()
        rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        
        val observer = object : DefaultLifecycleObserver {
            override fun onResume(owner: LifecycleOwner) {
                isResumed = true
                registerSensorIfNeeded()
            }
            
            override fun onPause(owner: LifecycleOwner) {
                isResumed = false
                unregisterSensor()
            }
            
            override fun onDestroy(owner: LifecycleOwner) {
                // onDestroy 由生命周期框架在主线程回调，此处调用 detach 是安全的
                detach()
            }
        }
        
        lifecycleOwner = owner
        lifecycleObserver = observer
        owner.lifecycle.addObserver(observer)
        
        // 若 attach 时宿主已处于 resumed 状态（如动态添加 View），立即注册传感器
        registerSensorIfNeeded()
    }
    
    /**
     * 解绑视差效果，注销传感器，清理所有目标 View 并将其变换重置，移除生命周期观察者。
     *
     * 若使用了 [LifecycleOwner]，通常不需要手动调用（onDestroy 时自动执行）；
     * 在手动管理生命周期的场景下需显式调用。
     */
    fun detach() {
        unregisterSensor()
        
        // 先从 LifecycleOwner 移除观察者，再清空引用，防止后续生命周期回调访问已清空的状态
        lifecycleObserver?.let { observer ->
            lifecycleOwner?.lifecycle?.removeObserver(observer)
        }
        lifecycleOwner = null
        lifecycleObserver = null
        
        sensorManager = null
        rotationSensor = null
        isResumed = false
        isEnabled = true
        
        // 重置所有 View 变换后清空列表
        targets.forEach { resetView(it.view) }
        targets.clear()
        publishTargetSnapshot()
        
        // 重置滤波状态，下次 attach 时从真实角度开始，避免首帧跳变
        smoothDegrees.fill(Float.NaN)
    }
    
    /**
     * 添加一个需要产生视差效果的目标 View。
     *
     * 可在 [attach] 前后任意时机调用；若 [params] 全为默认值（即 [Params.isEffective] 为 false），
     * 则该 View 不会产生任何效果，但仍会被记录。
     * 若同一 View 被重复添加，其参数将被覆盖。
     *
     * @param view   需要视差效果的 View。
     * @param params 该 View 的视差参数，见 [Params]。
     */
    fun addTarget(view: View, params: Params) {
        // 若已存在则更新参数，否则追加；均在主线程执行，无并发风险
        val index = targets.indexOfFirst { it.view === view }
        if (index >= 0) {
            targets[index] = Target(view, params)
        } else {
            targets.add(Target(view, params))
        }
        publishTargetSnapshot()
        registerSensorIfNeeded()
    }
    
    /**
     * 移除一个目标 View，同时将其 translation / rotation 重置为初始值。
     *
     * @param view 要移除的 View。
     */
    fun removeTarget(view: View) {
        val removed = targets.removeAll { it.view === view }
        if (removed) {
            resetView(view)
            publishTargetSnapshot()
        }
        if (targets.isEmpty()) {
            unregisterSensor()
        }
    }
    
    /**
     * 清空所有目标 View 并重置其变换，同时注销传感器。
     */
    fun clearTargets() {
        targets.forEach { resetView(it.view) }
        targets.clear()
        publishTargetSnapshot()
        unregisterSensor()
    }
    
    /**
     * 手动触发 Resume，适用于不使用 [LifecycleOwner] 的场景（如自定义 View）。
     */
    fun onResume() {
        isResumed = true
        registerSensorIfNeeded()
    }
    
    /**
     * 手动触发 Pause，适用于不使用 [LifecycleOwner] 的场景。
     */
    fun onPause() {
        isResumed = false
        unregisterSensor()
    }
    
    /**
     * 手动触发 Destroy，适用于不使用 [LifecycleOwner] 的场景。
     */
    fun onDestroy() {
        detach()
    }
    
    // endregion
    
    // -------------------------------------------------------------------------
    // region 核心逻辑
    // -------------------------------------------------------------------------
    
    /**
     * 将平滑后的三轴角度应用到所有有效目标 View 的位移与旋转属性上。
     *
     * 坐标约定（右手坐标系，与 [SensorManager.getOrientation] 输出转换后一致）：
     * - [degreeX]：绕 X 轴角度，对应手机前后倾斜（俯仰），范围约 ±90°
     * - [degreeY]：绕 Y 轴角度，对应手机左右倾斜（偏航），范围约 ±90°
     * - [degreeZ]：绕 Z 轴角度，对应手机平面内旋转（滚转），范围约 ±180°
     *
     * 必须在主线程调用，直接操作 View 属性。
     */
    private fun applyParallax(degreeX: Float, degreeY: Float, degreeZ: Float) {
        // 读取当前快照；此引用在主线程中赋值，Volatile 保证可见性
        val snapshot = volatileTargets
        
        snapshot.forEach { (view, params) ->
            if (!params.isEffective) return@forEach
            
            // --- 位移 ---
            // 水平位移由左右倾斜（Y 轴）线性驱动，超出 ±90° 时保持上一帧值以防跳变
            if (degreeY in -90f..90f) {
                view.translationX = degreeY / 90f * params.deviationX
            }
            // 垂直位移由前后倾斜（X 轴）线性驱动
            if (degreeX in -90f..90f) {
                view.translationY = degreeX / 90f * params.deviationY
            }
            
            // --- 旋转 ---
            // 统一使用 abs 取极值，符号决定与传感器的同向/反向关系，避免 coerceIn 参数顺序易错的问题。
            // rotationZ > 0 表示与屏幕内旋转同向，< 0 表示反向，= 0 不旋转。
            view.rotation = if (params.rotationZ != 0f) {
                val limit = abs(params.rotationZ)
                degreeZ.coerceIn(-limit, limit) * (if (params.rotationZ > 0f) 1f else -1f)
            } else 0f
            
            view.rotationX = if (params.rotationX != 0f) {
                val limit = abs(params.rotationX)
                degreeX.coerceIn(-limit, limit) * (if (params.rotationX > 0f) 1f else -1f)
            } else 0f
            
            view.rotationY = if (params.rotationY != 0f) {
                val limit = abs(params.rotationY)
                degreeY.coerceIn(-limit, limit) * (if (params.rotationY > 0f) 1f else -1f)
            } else 0f
        }
    }
    
    /**
     * 对传感器原始角度应用低通滤波（指数移动平均），消除高频噪声抖动。
     *
     * 滤波公式：smoothed = smoothed + α × (raw - smoothed)
     * 其中 α = [smoothingAlpha]，值越小滤波越强，响应越滞后。
     *
     * 首次调用时（[smoothDegrees] 含 NaN）直接以原始值初始化，跳过渐变过程。
     *
     * @param raw 原始角度值（度）。
     * @param index [smoothDegrees] 数组下标，0=X，1=Y，2=Z。
     * @return 滤波后的角度值。
     */
    private fun smooth(raw: Float, index: Int): Float {
        if (smoothDegrees[index].isNaN()) {
            // 首帧直接赋值，避免从 0° 渐变到真实角度产生初始抖动
            smoothDegrees[index] = raw
        } else {
            smoothDegrees[index] += smoothingAlpha * (raw - smoothDegrees[index])
        }
        return smoothDegrees[index]
    }
    
    // endregion
    
    // -------------------------------------------------------------------------
    // region 传感器管理
    // -------------------------------------------------------------------------
    
    /**
     * 满足以下所有条件时注册传感器监听：
     * 1. 当前处于 resumed 状态（宿主可见）
     * 2. 目标列表非空
     * 3. 传感器尚未注册（幂等保护）
     *
     * 不再检查 [ViewGroup.isVisible]：该状态在调用时机不确定（View 可能尚未完成布局），
     * 生命周期本身已足以保证宿主可见性。
     */
    private fun registerSensorIfNeeded() {
        if (!isEnabled) return
        if (!isResumed) return
        if (targets.isEmpty()) return
        if (sensorEventListener != null) return // 已注册，幂等返回
        
        sensorEventListener = object : SensorEventListener {
            
            /**
             * 传感器数据回调，运行在专用传感器线程。
             *
             * 流程：
             * 1. 将旋转向量转换为旋转矩阵（消除万向节锁问题）
             * 2. 从旋转矩阵提取三轴方向角（弧度），转换为角度
             * 3. 将角度 post 到主线程进行平滑滤波和 View 属性更新
             */
            override fun onSensorChanged(event: SensorEvent) {
                // TYPE_ROTATION_VECTOR 的 values 可能有 3 或 5 个元素，需截取前 4 个
                val vector = if (event.values.size >= 4) event.values.copyOf(4) else event.values
                
                SensorManager.getRotationMatrixFromVector(rotationMatrix, vector)
                
                // getOrientation 输出顺序：[azimuth（方位角）, pitch（俯仰）, roll（滚转）]，单位弧度
                SensorManager.getOrientation(rotationMatrix, orientationAngles)
                
                // 将弧度转为角度，并调整坐标轴映射，与原实现的左手坐标系语义保持一致：
                //   X 轴（俯仰）：pitch，手机前后倾斜
                //   Y 轴（偏航）：roll 取反，手机左右倾斜
                //   Z 轴（滚转）：azimuth，手机平面内旋转
                val rawX = Math.toDegrees(orientationAngles[1].toDouble()).toFloat()
                val rawY = -Math.toDegrees(orientationAngles[2].toDouble()).toFloat()
                val rawZ = Math.toDegrees(orientationAngles[0].toDouble()).toFloat()
                
                // 切换到主线程后执行滤波与 View 更新；直接在传感器线程操作 View 属性会导致崩溃
                mainHandler.post {
                    val sx = smooth(rawX, 0)
                    val sy = smooth(rawY, 1)
                    val sz = smooth(rawZ, 2)
                    applyParallax(sx, sy, sz)
                }
            }
            
            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
        }
        
        sensorManager?.registerListener(
            sensorEventListener,
            rotationSensor,
            SensorManager.SENSOR_DELAY_UI,
        )
    }
    
    /**
     * 注销传感器监听，释放传感器资源。
     * 同时移除所有尚未执行的主线程回调，防止在 pause/destroy 后仍触发 View 更新。
     */
    private fun unregisterSensor() {
        sensorEventListener?.let {
            sensorManager?.unregisterListener(it)
            sensorEventListener = null
        }
        // 清理因传感器线程与主线程之间的时间差而遗留在消息队列中的回调
        mainHandler.removeCallbacksAndMessages(null)
    }
    
    // endregion
    
    // -------------------------------------------------------------------------
    // region 辅助函数
    // -------------------------------------------------------------------------
    
    /**
     * 将 [targets] 的当前内容发布为不可变快照，供传感器线程安全读取。
     * 必须在主线程调用，与 [targets] 的所有写操作保持同线程。
     */
    private fun publishTargetSnapshot() {
        volatileTargets = targets.toList() // toList() 返回新的只读列表副本
    }
    
    /**
     * 将指定 View 的所有视差变换重置为初始状态（位移归零，旋转归零）。
     */
    private fun resetView(view: View) {
        view.translationX = 0f
        view.translationY = 0f
        view.rotation = 0f
        view.rotationX = 0f
        view.rotationY = 0f
    }
    
    // endregion
}