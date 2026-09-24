package com.crayon.droidlab.common.ui.secondfloor

/**
 * 二楼组件配置
 *
 * 所有动画参数集中管理，调整交互效果时只需修改此配置。
 *
 * @param pullThreshold    触发二楼的下拉倍数（相对于 header 高度），默认 1.5f
 * @param maskStartFraction 遮罩开始显示的拖拽比例（0~1），默认 0.6f
 * @param minContentScale  拖拽过程中主内容的最小缩放比例，默认 0.95f
 * @param animDuration     开/关动画时长（毫秒），默认 300
 * @param bgScale          二楼背景图初始缩放比例，默认 1.3f（视差效果）
 * @param cornerRadius     二楼打开时主内容的圆角半径（px），默认 24dp
 * @param hapticEnabled    是否在触发二楼时播放触觉反馈，默认 true
 */
data class SecondFloorConfig(
    val pullThreshold: Float = 1.5f,
    val maskStartFraction: Float = 0.6f,
    val minContentScale: Float = 0.95f,
    val animDuration: Long = 300,
    val bgScale: Float = 1.3f,
    val cornerRadius: Float = 24f, // 由外部转为 dp 后传入
    val hapticEnabled: Boolean = true,
    val maskColor: Int = 0, // 遮罩颜色，默认 0 表示使用 ?attr/appColorSurface
)
