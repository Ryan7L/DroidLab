package com.ryan.wanandroid.common.ext

import android.content.res.Resources
import android.os.Build
import android.util.TypedValue
import kotlin.random.Random


// -----------------------------------------------------------------------
// dp 转 px
// -----------------------------------------------------------------------

/**
 * 将 [Int] 类型的 dp 值转换为 px。
 * 使用 [TypedValue.applyDimension] 确保转换精度与系统一致。
 */
val Int.dpToPx: Int
    get() = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, toFloat(), Resources.getSystem().displayMetrics
    ).toInt()

/**
 * 将 [Float] 类型的 dp 值转换为 px。
 */
val Float.dpToPx: Int
    get() = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, this, Resources.getSystem().displayMetrics
    ).toInt()

/**
 * 将 [Double] 类型的 dp 值转换为 px。
 */
val Double.dpToPx: Int
    get() = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, toFloat(), Resources.getSystem().displayMetrics
    ).toInt()

// -----------------------------------------------------------------------
// sp 转 px
// -----------------------------------------------------------------------

/**
 * 将 [Int] 类型的 sp 值转换为 px。
 * [TypedValue.COMPLEX_UNIT_SP] 会自动跟随系统字体缩放比例。
 */
val Int.spToPx: Int
    get() = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_SP, toFloat(), Resources.getSystem().displayMetrics
    ).toInt()

/**
 * 将 [Float] 类型的 sp 值转换为 px。
 */
val Float.spToPx: Int
    get() = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_SP, this, Resources.getSystem().displayMetrics
    ).toInt()

/**
 * 将 [Double] 类型的 sp 值转换为 px。
 */
val Double.spToPx: Int
    get() = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_SP, toFloat(), Resources.getSystem().displayMetrics
    ).toInt()

// -----------------------------------------------------------------------
// px 转 dp
// -----------------------------------------------------------------------

/**
 * 将 [Int] 类型的 px 值转换为 dp。
 * px 除以屏幕密度（displayMetrics.density）得到 dp。
 */
val Int.pxToDp: Float
    get() = this / Resources.getSystem().displayMetrics.density

/**
 * 将 [Float] 类型的 px 值转换为 dp。
 */
val Float.pxToDp: Float
    get() = this / Resources.getSystem().displayMetrics.density

/**
 * 将 [Double] 类型的 px 值转换为 dp。
 */
val Double.pxToDp: Float
    get() = toFloat() / Resources.getSystem().displayMetrics.density

// -----------------------------------------------------------------------
// px 转 sp
// -----------------------------------------------------------------------

/**
 * 将 [Int] 类型的 px 值转换为 sp。
 * 使用 [TypedValue.deriveDimension] 替代已废弃的 [scaledDensity]，
 * 确保在自适应非线性字体缩放场景下转换结果准确。
 */
val Int.pxToSp: Float
    get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        TypedValue.deriveDimension(
            TypedValue.COMPLEX_UNIT_SP, toFloat(), Resources.getSystem().displayMetrics
        )
    } else {
        @Suppress("DEPRECATION") this / Resources.getSystem().displayMetrics.scaledDensity
    }

/**
 * 将 [Float] 类型的 px 值转换为 sp。
 */
val Float.pxToSp: Float
    get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        TypedValue.deriveDimension(
            TypedValue.COMPLEX_UNIT_SP, this, Resources.getSystem().displayMetrics
        )
    } else {
        @Suppress("DEPRECATION") this / Resources.getSystem().displayMetrics.scaledDensity
    }

/**
 * 将 [Double] 类型的 px 值转换为 sp。
 */
val Double.pxToSp: Float
    get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        TypedValue.deriveDimension(
            TypedValue.COMPLEX_UNIT_SP, toFloat(), Resources.getSystem().displayMetrics
        )
    } else {
        @Suppress("DEPRECATION") (this / Resources.getSystem().displayMetrics.scaledDensity).toFloat()
    }
// -----------------------------------------------------------------------
// 文件大小格式化
// -----------------------------------------------------------------------

/**
 * 将 [Long] 类型的字节数格式化为可读的文件大小字符串。
 * - < 1 KB   → B
 * - < 1 MB   → KB
 * - < 1 GB   → MB
 * - >= 1 GB  → GB
 */
fun Long.formatFileSize(): String = when {
    this < 1024L -> "$this B"
    this < 1024L * 1024 -> "${"%.2f".format(this / 1024f)} KB"
    this < 1024L * 1024 * 1024 -> "${"%.2f".format(this / 1024f / 1024f)} MB"
    else -> "${"%.2f".format(this / 1024f / 1024f / 1024f)} GB"
}

/**
 * 将 [Int] 类型的字节数格式化为可读的文件大小字符串。
 * 内部转为 [Long] 后委托给 [Long.formatFileSize]。
 */
fun Int.formatFileSize(): String = toLong().formatFileSize()




/**
 * 生成指定长度的随机字母字符串（大小写混合）
 *
 * 用法：
 *   val s = 8.randomLetter()   // 生成 8 位随机字母
 */
fun Int.randomLetter(): String {
    val builder = StringBuilder(this)
    repeat(this) {
        val base = if (Random.nextBoolean()) 'a' else 'A'
        val offset = Random.nextInt(26)
        builder.append(base + offset)
    }
    return builder.toString()
}