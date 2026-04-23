package com.ryan.wanandroid.model.model

import com.chad.library.adapter.base.entity.MultiItemEntity
import com.ryan.wanandroid.ui.adapter.ArticleAdapter

data class ArticleModel(
    val author: String,
    val chapterId: Int,
    val chapterName: String,
    var collect: Boolean,
    val desc: String,
    val envelopePic: String,
    var top: Boolean,
    val fresh: Boolean,
    val id: Int,
    var link: String,
    val niceDate: String,
    val superChapterId: Int,
    val superChapterName: String,
    val title: String,
    val userId: Int,
    val tags: List<ArticleTagModel>,
    val originId: Int

) : MultiItemEntity {
    override fun getItemType(): Int {
        return ArticleAdapter.ITEM_TYPE_ARTICLE
    }

    
}