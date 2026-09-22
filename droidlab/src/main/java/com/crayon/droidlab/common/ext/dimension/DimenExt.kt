package com.crayon.droidlab.common.ext.dimension

import android.content.res.Resources
import android.util.TypedValue
import androidx.core.util.TypedValueCompat

private val displayMetrics get() = Resources.getSystem().displayMetrics

// ── dp → px ─────────────────────────────────────────────────────────────

/** dp 值转为 px（Float），基于当前设备屏幕密度 */
val Int.dp: Float get() = TypedValueCompat.dpToPx(this.toFloat(), displayMetrics)

/** dp 值转为 px（Float），基于当前设备屏幕密度 */
val Float.dp: Float get() = TypedValueCompat.dpToPx(this, displayMetrics)

/** dp 值转为 px（Int），基于当前设备屏幕密度 */
val Int.dpInt: Int get() = dp.toInt()

/** dp 值转为 px（Int），基于当前设备屏幕密度 */
val Float.dpInt: Int get() = dp.toInt()

// ── sp → px ─────────────────────────────────────────────────────────────

/** sp 值转为 px（Float），基于当前设备缩放密度（用于文字大小） */
val Int.sp: Float get() = TypedValueCompat.spToPx(this.toFloat(), displayMetrics)

/** sp 值转为 px（Float），基于当前设备缩放密度（用于文字大小） */
val Float.sp: Float get() = TypedValueCompat.spToPx(this, displayMetrics)

// ── px → dp ─────────────────────────────────────────────────────────────

/** px 值转为 dp（Float） */
val Int.pxToDp: Float get() = TypedValueCompat.pxToDp(this.toFloat(), displayMetrics)

/** px 值转为 dp（Float） */
val Float.pxToDp: Float get() = TypedValueCompat.pxToDp(this, displayMetrics)

// ── px → sp ─────────────────────────────────────────────────────────────

/** px 值转为 sp（Float） */
val Int.pxToSp: Float get() = TypedValueCompat.pxToSp(this.toFloat(), displayMetrics)

/** px 值转为 sp（Float） */
val Float.pxToSp: Float get() = TypedValueCompat.pxToSp(this, displayMetrics)
