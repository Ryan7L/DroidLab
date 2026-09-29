package com.ryan.dev.data.remote.dto.wandto

import kotlinx.serialization.Serializable

/**
 * 工具列表数据传输对象
 *
 * 接口：`tools/list/json`
 *
 *      {
 *          "desc": "支持JSON格式化，JSON转Java类，树形展示等",
 *          "icon": "bejson.png",
 *          "id": 1,
 *          "isNew": 0,
 *          "link": "https://www.wanandroid.com/tools/bejson",
 *          "name": "Json格式化转Bean",
 *          "order": 1,
 *          "showInTab": 1,
 *          "tabName": "bejson",
 *          "visible": 1
 *      }
 *
 * 注意：单个工具的详情页可能未适配移动端，展示效果不一定理想。
 */
@Serializable
data class ToolDto(
    val desc: String = "",
    val icon: String = "",
    val id: Int = 0,
    val isNew: Int = 0,
    val link: String = "",
    val name: String = "",
    val order: Int = 0,
    val showInTab: Int = 0,
    val tabName: String = "",
    val visible: Int = 1
)
