package com.ryan.wanandroid.module.mine.view

import com.ryan.droidlab.core.base.BaseView
import com.ryan.wanandroid.module.main.model.CollectionLinkBean

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
interface CollectionLinkView : BaseView {
    fun getCollectLinkListSuccess(code: Int, data: List<CollectionLinkBean>)
    fun getCollectLinkListFailed(code: Int, msg: String)
    fun updateCollectLinkSuccess(code: Int, data: CollectionLinkBean)
}