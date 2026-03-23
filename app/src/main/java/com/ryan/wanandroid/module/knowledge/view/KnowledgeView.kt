package com.ryan.wanandroid.module.knowledge.view

import com.ryan.droidlab.core.base.BaseView
import com.ryan.wanandroid.module.main.model.ChapterBean

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
interface KnowledgeView : BaseView {
    fun getKnowledgeListSuccess(code: Int, data: List<ChapterBean>)
    fun getKnowledgeListFail(code: Int, msg: String)
}