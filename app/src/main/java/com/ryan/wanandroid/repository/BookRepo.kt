package com.ryan.wanandroid.repository

import com.ryan.wanandroid.datasource.local.room.DroidLabDb
import com.ryan.wanandroid.datasource.remote.api.ApiManager
import com.ryan.wanandroid.datasource.remote.requestCacheFirst
import com.ryan.wanandroid.model.mapper.toEntity
import com.ryan.wanandroid.model.mapper.toModel
import kotlinx.coroutines.flow.map

class BookRepo() {
    private val api = ApiManager.wanApi

    private val bookDao = DroidLabDb.instance.bookDao()


    fun getBook() =
        requestCacheFirst(dbFlow = bookDao.getBookFlow(), apiCall = { api.getBooks() }, saveToDb = {
            bookDao.insertAll(it.map { dto -> dto.toEntity() })
            bookDao.trimToSize()
        })


}