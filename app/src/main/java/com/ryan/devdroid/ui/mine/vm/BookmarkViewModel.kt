package com.ryan.devdroid.ui.mine.vm

import androidx.lifecycle.viewModelScope
import com.ryan.devdroid.common.core.pagin.OffsetPagingCursor
import com.ryan.devdroid.common.core.pagin.PagingDeletable
import com.ryan.devdroid.common.core.pagin.PagingListViewModel
import com.ryan.devdroid.data.repository.BookmarkRepository
import com.ryan.devdroid.domain.model.BookmarkModel

class BookmarkViewModel(private val bookmarkRepo: BookmarkRepository) : PagingListViewModel<BookmarkModel>(
    cursor = OffsetPagingCursor(pageSize = 20){offset, count -> bookmarkRepo.getPageList(offset,count)}
) {
    
    private val deleteAble = PagingDeletable<BookmarkModel>(_uiState){item, key -> item.url == key}
    
    override suspend fun loadIncremental(currentData: List<BookmarkModel>): Result<List<BookmarkModel>>?  = bookmarkRepo.getNewerThan(currentData.first().time)
    
    fun deleteByUrl(url: String){
        deleteAble.removeItem(url,{bookmarkRepo.deleteBookmarkByUrl(url)},viewModelScope)
    }
    
    fun deleteAll(){
        deleteAble.removeAll({bookmarkRepo.deleteAll()},viewModelScope)
    }
}