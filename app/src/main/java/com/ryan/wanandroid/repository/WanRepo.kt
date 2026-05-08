package com.ryan.wanandroid.repository

import com.ryan.wanandroid.datasource.remote.api.ApiManager
import com.ryan.wanandroid.datasource.remote.api.WanApi
import com.ryan.wanandroid.model.mapper.toBookModel
import com.ryan.wanandroid.model.mapper.toModel
import com.ryan.wanandroid.model.model.ArticleModel
import com.ryan.wanandroid.model.model.BookModel
import com.ryan.wanandroid.model.model.PageModel

class WanRepo(private val api: WanApi = ApiManager.wanApi) : BaseRepository() {
    
    
    suspend fun getBooks(): List<BookModel>? = safeCallList(
        { api.getBooks() }) {
        it.toBookModel()
    }
    
    suspend fun getBookChapters(
        page: Int, cid: Int
    ): PageModel<ArticleModel>? = safeCall({ api.getBookChapters(page, cid, 1) }) {
        it.toModel { articleDto -> articleDto.toModel() }
    }
}