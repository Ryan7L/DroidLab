package com.ryan.dev.common.ext.dimension

import android.content.res.Resources
import androidx.core.util.TypedValueCompat

/**
 * 系统默认的 DisplayMetrics。
 *
 * 用于 dp、sp 与 px 之间的单位转换。
 *
 * 注意：
 * Resources.getSystem() 获取的是系统资源。
 * 对于普通的单屏 Android 应用场景通常足够使用。
 *
 * 如果应用需要严格适配特定 Context / Display（例如多屏、外接显示器、
 * 特殊 Display 等场景），建议改为使用对应 Context 的 resources.displayMetrics。
 */
private val displayMetrics
    get() = Resources.getSystem().displayMetrics


// ═══════════════════════════════════════════════════════════════════════════
// dp → px
// ═══════════════════════════════════════════════════════════════════════════

/**
 * 将 Int 类型的 dp 转换为 px。
 *
 * 示例：
 *
 *     val width = 16.dpToPx
 *
 * 返回值为 Float，可以保留小数精度。
 */
val Int.dpToPx: Float
    get() = TypedValueCompat.dpToPx(
        this.toFloat(),
        displayMetrics
    )

/**
 * 将 Float 类型的 dp 转换为 px。
 *
 * 示例：
 *
 *     val width = 16.5f.dpToPx
 *
 * 返回值为 Float，可以保留小数精度。
 */
val Float.dpToPx: Float
    get() = TypedValueCompat.dpToPx(
        this,
        displayMetrics
    )

/**
 * 将 Int 类型的 dp 转换为 px，并返回 Int。
 *
 * 转换结果会直接截断小数部分，相当于：
 *
 *     dpToPx.toInt()
 *
 * 示例：
 *
 *     val padding = 16.dpToPxInt
 */
val Int.dpToPxInt: Int
    get() = dpToPx.toInt()

/**
 * 将 Float 类型的 dp 转换为 px，并返回 Int。
 *
 * 转换结果会直接截断小数部分，相当于：
 *
 *     dpToPx.toInt()
 *
 * 示例：
 *
 *     val padding = 16.5f.dpToPxInt
 */
val Float.dpToPxInt: Int
    get() = dpToPx.toInt()


// ═══════════════════════════════════════════════════════════════════════════
// sp → px
// ═══════════════════════════════════════════════════════════════════════════

/**
 * 将 Int 类型的 sp 转换为 px。
 *
 * sp 通常用于文字大小，因为 sp 会考虑用户的字体缩放设置。
 *
 * 示例：
 *
 *     textView.textSize = 16.spToPx
 *
 * 返回值为 Float，可以保留小数精度。
 */
val Int.spToPx: Float
    get() = TypedValueCompat.spToPx(
        this.toFloat(),
        displayMetrics
    )

/**
 * 将 Float 类型的 sp 转换为 px。
 *
 * 示例：
 *
 *     textSize = 16.5f.spToPx
 *
 * 返回值为 Float，可以保留小数精度。
 */
val Float.spToPx: Float
    get() = TypedValueCompat.spToPx(
        this,
        displayMetrics
    )

/**
 * 将 Int 类型的 sp 转换为 px，并返回 Int。
 *
 * 转换结果会直接截断小数部分。
 *
 * 示例：
 *
 *     val textSize = 16.spToPxInt
 */
val Int.spToPxInt: Int
    get() = spToPx.toInt()

/**
 * 将 Float 类型的 sp 转换为 px，并返回 Int。
 *
 * 转换结果会直接截断小数部分。
 *
 * 示例：
 *
 *     val textSize = 16.5f.spToPxInt
 */
val Float.spToPxInt: Int
    get() = spToPx.toInt()


// ═══════════════════════════════════════════════════════════════════════════
// px → dp
// ═══════════════════════════════════════════════════════════════════════════

/**
 * 将 Int 类型的 px 转换为 dp。
 *
 * 示例：
 *
 *     val dp = 48.pxToDp
 *
 * 返回值为 Float，可以保留小数精度。
 */
val Int.pxToDp: Float
    get() = TypedValueCompat.pxToDp(
        this.toFloat(),
        displayMetrics
    )

/**
 * 将 Float 类型的 px 转换为 dp。
 *
 * 示例：
 *
 *     val dp = 48.5f.pxToDp
 *
 * 返回值为 Float，可以保留小数精度。
 */
val Float.pxToDp: Float
    get() = TypedValueCompat.pxToDp(
        this,
        displayMetrics
    )

/**
 * 将 Int 类型的 px 转换为 dp，并返回 Int。
 *
 * 转换结果会直接截断小数部分。
 *
 * 示例：
 *
 *     val dp = 48.pxToDpInt
 */
val Int.pxToDpInt: Int
    get() = pxToDp.toInt()

/**
 * 将 Float 类型的 px 转换为 dp，并返回 Int。
 *
 * 转换结果会直接截断小数部分。
 *
 * 示例：
 *
 *     val dp = 48.5f.pxToDpInt
 */
val Float.pxToDpInt: Int
    get() = pxToDp.toInt()


// ═══════════════════════════════════════════════════════════════════════════
// px → sp
// ═══════════════════════════════════════════════════════════════════════════

/**
 * 将 Int 类型的 px 转换为 sp。
 *
 * sp 通常用于文字大小。
 *
 * 示例：
 *
 *     val sp = 48.pxToSp
 *
 * 返回值为 Float，可以保留小数精度。
 */
val Int.pxToSp: Float
    get() = TypedValueCompat.pxToSp(
        this.toFloat(),
        displayMetrics
    )

/**
 * 将 Float 类型的 px 转换为 sp。
 *
 * 示例：
 *
 *     val sp = 48.5f.pxToSp
 *
 * 返回值为 Float，可以保留小数精度。
 */
val Float.pxToSp: Float
    get() = TypedValueCompat.pxToSp(
        this,
        displayMetrics
    )

/**
 * 将 Int 类型的 px 转换为 sp，并返回 Int。
 *
 * 转换结果会直接截断小数部分。
 *
 * 示例：
 *
 *     val sp = 48.pxToSpInt
 */
val Int.pxToSpInt: Int
    get() = pxToSp.toInt()

/**
 * 将 Float 类型的 px 转换为 sp，并返回 Int。
 *
 * 转换结果会直接截断小数部分。
 *
 * 示例：
 *
 *     val sp = 48.5f.pxToSpInt
 */
val Float.pxToSpInt: Int
    get() = pxToSp.toInt()