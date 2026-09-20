package com.ryan.wanandroid.feature.mine.vm

import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.core.paging.OffsetPagingCursor
import com.ryan.wanandroid.core.paging.PagingDeletable
import com.ryan.wanandroid.core.paging.PagingListViewModel
import com.ryan.wanandroid.data.repository.BookmarkRepository
import com.ryan.wanandroid.data.repository.ReadingRecordRepository
import com.ryan.wanandroid.domain.model.RecordModel


class RecordViewModel(
    private val bookmarkRepo: BookmarkRepository,
    private val readingRecordRepo: ReadingRecordRepository,
    private val isBookmark: Boolean
) : PagingListViewModel<RecordModel>(
    cursor = OffsetPagingCursor(pageSize = 20) { offset, count ->
        if (isBookmark) {
            bookmarkRepo.getPageList(offset, count)
        } else {
            readingRecordRepo.getReadingRecordPage(offset, count)
        }
    }) {
    override suspend fun loadIncremental(currentData: List<RecordModel>): Result<List<RecordModel>>? =
        if (isBookmark) bookmarkRepo.getNewerThan(currentData.first().time) else super.loadIncremental(
            currentData
        )
    
    private val deleteAble = PagingDeletable(_uiState) { item, key -> item.url == key }
    fun deleteByUrl(url: String) {
        deleteAble.removeItem(url, {
            deleteByUrlInternal(url)
        }, viewModelScope)
    }
    
    fun deleteAll() {
        deleteAble.removeAll({
            deleteAllInternal()
        }, viewModelScope)
    }
    
    private suspend fun deleteByUrlInternal(url: String) = if (isBookmark) {
        bookmarkRepo.deleteBookmarkByUrl(url)
    } else {
        readingRecordRepo.remove(url)
    }
    
    private suspend fun deleteAllInternal() = if (isBookmark) {
        bookmarkRepo.deleteAll()
    } else {
        readingRecordRepo.removeAll()
    }
}
