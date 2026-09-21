package com.crayon.droidlab.data.remote.response

import kotlinx.serialization.Serializable

/**
 *      {
 *   "status": "200",
 *   "data": [
 *     {
 *       "title": "32岁'母单'女孩：6年相亲百人",
 *       "url": "https://www.baidu.com/s?word=32%E5%B2%81%E2%80%9C%E6%AF%8D%E5%8D%95%E2%80%9D%E5%A5%B3%E5%AD%A9%EF%BC%9A6%E5%B9%B4%E7%9B%B8%E4%BA%B2%E7%99%BE%E4%BA%BA&sa=fyb_news",
 *       "score": "4955232",
 *       "desc": ""
 *     },
 *     {
 *       "title": "女高中生被父母退学：打工卖包子",
 *       "url": "https://www.baidu.com/s?word=%E5%A5%B3%E9%AB%98%E4%B8%AD%E7%94%9F%E8%A2%AB%E7%88%B6%E6%AF%8D%E9%80%80%E5%AD%A6%EF%BC%9A%E6%89%93%E5%B7%A5%E5%8D%96%E5%8C%85%E5%AD%90&sa=fyb_news",
 *       "score": "100000",
 *       "desc": "近日，一名高二女生被父母强制辍学去广东打工卖包子，引发热议。26日，当地教育局回应：已经妥善处理了，女生已复学。"
 *     }
 *   ],
 *   "msg": "success"
 * }
 *
 */
@Serializable
data class TrendingResponse<T>(
    val status: String,
    val data: List<T>,
    val msg: String,
)
