package com.ryan.wanandroid.model.dto

import kotlinx.serialization.Serializable

/**
 *
 *       {
 *          "id": "5b8b9572e116fb3714e6fbb9",
 *          "content": "丞相祠堂何处寻，锦官城外柏森森。",
 *          "popularity": 517000,
 *          "origin": {
 *            "title": "蜀相",
 *            "dynasty": "唐代",
 *            "author": "杜甫",
 *            "content": [
 *              "丞相祠堂何处寻，锦官城外柏森森。",
 *              "映阶碧草自春色，隔叶黄鹂空好音。",
 *              "三顾频烦天下计，两朝开济老臣心。",
 *              "出师未捷身先死，长使英雄泪满襟。"
 *            ],
 *            "translate": null
 *          },
 *          "matchTags": [
 *            "成都",
 *            "西南"
 *          ],
 *          "recommendedReason": "",
 *          "cacheAt": "2026-03-09T09:41:50.900724715"
 *      }
 *
 */
@Serializable
data class PoetryDto(
    val id: String,
    val content: String,
    val popularity: Int,
    val origin: PoetryOrigin,
    val matchTags: List<String>,
    val recommendedReason: String,
    val cacheAt: String
)

@Serializable
data class PoetryOrigin(
    val title: String,
    val dynasty: String,
    val author: String,
    val content: List<String>,
    val translate: List<String>?

)