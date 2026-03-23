package com.ryan.wanandroid.module.main.view

import com.ryan.droidlab.core.base.BaseView
import com.ryan.wanandroid.db.model.ReadLaterModel
import com.ryan.wanandroid.module.main.model.AdvertBean
import com.ryan.wanandroid.module.main.model.ConfigBean
import com.ryan.wanandroid.module.main.model.UpdateBean

/**
 * @author CuiZhen
 * @date 2019/5/19
 * GitHub: https://github.com/goweii
 */
interface MainView : BaseView {
    fun updateSuccess(code: Int, data: UpdateBean)
    fun updateFailed(code: Int, msg: String)
    fun betaUpdateSuccess(code: Int, data: UpdateBean)
    fun betaUpdateFailed(code: Int, msg: String)
    fun getConfigSuccess(configBean: ConfigBean)
    fun getConfigFailed(code: Int, msg: String)
    fun newThemeFounded()
    fun getAdvertSuccess(code: Int, advertBean: AdvertBean)
    fun getAdvertFailed(code: Int, msg: String)
    fun getReadLaterArticleSuccess(readLaterModel: ReadLaterModel)
    fun getReadLaterArticleFailed()
}