package com.ryan.dev.data.remote.dto.wandto

import kotlinx.serialization.Serializable

/**
 * 章节 / 分类通用数据传输对象
 *
 * 被以下接口复用：
 * - 体系数据 `tree/json`
 * - 项目分类 `project/tree/json`
 * - 公众号列表 `wxarticle/chapters/json`
 * - 教程列表 `chapter/547/sublist/json`
 * - 鸿蒙专栏 `harmony/index/json`
 * - 最受欢迎板块 `popular/wenda/json`、`popular/column/json`、`popular/route/json`
 *
 *
 *      {
 *          "children": [],
 *          "courseId": 13,
 *          "id": 294,
 *          "name": "完整项目",
 *          "order": 145000,
 *          "parentChapterId": 293,
 *          "visible": 0
 *      }
 *
 * 体系数据为两级树结构，children 中包含子分类。
 * 项目分类、公众号列表等为扁平列表，children 为空数组。
 */
@Serializable
data class ChapterDto(
    val author: String = "",
    val children: List<ChapterDto> = emptyList(),
    val courseId: Int = 13,
    val cover: String = "",
    val desc: String = "",
    val id: Int = 0,
    val lisense: String = "",
    val lisenseLink: String = "",
    val name: String = "",
    val order: Int = 0,
    val parentChapterId: Int = 0,
    val type: Int = 0,
    val userControlSetTop: Boolean = false,
    val visible: Int = 1
)
