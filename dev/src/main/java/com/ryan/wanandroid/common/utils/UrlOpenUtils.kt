package com.ryan.wanandroid.common.utils

import android.content.Context
import com.ryan.wanandroid.domain.model.WebModel
import com.ryan.wanandroid.feature.main.ui.activity.ArticleActivity
import com.ryan.wanandroid.feature.main.ui.activity.WebActivity
import com.ryan.wanandroid.model.ArticleBean

/**
 * @author CuiZhen
 * @date 2020/2/23
 */
class UrlOpenUtils private constructor(
    private var model: WebModel
) {
    
    companion object {
        fun with(url: String?) = UrlOpenUtils(WebModel(url = url ?: ""))
        
        fun with(article: ArticleBean?): UrlOpenUtils {
            val model = article?.let {
                WebModel(
                    url = it.link,
                    title = it.title,
                    id = if (it.originId != 0) it.originId else it.id,
                    authorName = it.author,
                    authorId = it.userId,
                    favorite = it.isCollect
                )
            } ?: WebModel()
            return UrlOpenUtils(model)
        }
    }
    
    fun title(title: String) = apply { model = model.copy(title = title) }
    
    fun id(id: Int) = apply { model = model.copy(id = id) }
    
    fun author(authorName: String) = apply { model = model.copy(authorName = authorName) }
    
    fun authorId(authorId: Int) = apply { model = model.copy(authorId = authorId) }
    
    fun favorite(favorite: Boolean) = apply { model = model.copy(favorite = favorite) }
    
    fun favoriteId(favoriteId: Int) = apply { model = model.copy(favoriteId = favoriteId) }
    
    fun forceWeb() = apply { model = model.copy(forceWeb = true) }
    
    fun bookmark(bookmark: Boolean) = apply { model = model.copy(bookmark = bookmark) }
    fun open(context: Context?) {
        context ?: return
        if (!model.forceWeb && model.id > 0) {
            ArticleActivity.start(context, model)
        } else {
            WebActivity.start(context, model)
        }
    }
}