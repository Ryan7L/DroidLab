package com.ryan.devdroid.data.repository

import com.ryan.devdroid.data.local.dao.BookmarkDao
import com.ryan.devdroid.data.local.entity.BookmarkEntity
import com.ryan.devdroid.data.mapper.toModel

class BookmarkRepository(private val dao: BookmarkDao) : BaseRepository() {
    
    
    suspend fun getBookmarkByUrl(url: String) = executeLocal {
        dao.getBookmarkByUrl(url).toModel()
    }
    
    suspend fun addBookmark(url: String, title: String) = executeLocal {
        val entity = BookmarkEntity(url, title, System.currentTimeMillis())
        dao.insert(entity)
//        getBookmarkByUrl(url)
    }
    
    suspend fun deleteBookmarkByUrl(url: String) = executeLocal {
        dao.deleteByUrl(url)
    }
    
    suspend fun deleteAll() = executeLocal {
        dao.deleteAll()
    }
    
    suspend fun getPageList(offset: Int, count: Int) = executeLocal {
        dao.getPageList(offset, count).map { it.toModel() }
    }
    
    suspend fun getNewerThan(sinceTime: Long) = executeLocal {
        dao.getNewerThan(sinceTime).map { it.toModel() }
    }
    
    suspend fun getLatest(count: Int) = executeLocal {
        dao.getLatest(count)
    }
}