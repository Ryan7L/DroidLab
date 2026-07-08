//package com.ryan.devdroid.ui.mine.vm
//
//import androidx.lifecycle.viewModelScope
//import com.ryan.devdroid.common.core.pagin.OffsetPagingCursor
//import com.ryan.devdroid.common.core.pagin.PagingDeletable
//import com.ryan.devdroid.common.core.pagin.PagingListViewModel
//import com.ryan.devdroid.data.repository.BookmarkRepository
//import com.ryan.devdroid.data.repository.ReadingRecordRepository
//import com.ryan.devdroid.domain.model.BookmarkModel
//import com.ryan.devdroid.domain.model.ReadingRecordModel
//import com.ryan.devdroid.domain.model.RecordModel
//
//class BookmarkViewModel(private val bookmarkRepo: BookmarkRepository) : PagingListViewModel<BookmarkModel>(
//    cursor = OffsetPagingCursor(pageSize = 20){offset, count -> bookmarkRepo.getPageList(offset,count)}
//) {
//
//    private val deleteAble = PagingDeletable<BookmarkModel>(_uiState){item, key -> item.url == key}
//
//    override suspend fun loadIncremental(currentData: List<BookmarkModel>): Result<List<BookmarkModel>>?  = bookmarkRepo.getNewerThan(currentData.first().time)
//
//    fun deleteByUrl(url: String){
//        deleteAble.removeItem(url,{bookmarkRepo.deleteBookmarkByUrl(url)},viewModelScope)
//    }
//
//    fun deleteAll(){
//        deleteAble.removeAll({bookmarkRepo.deleteAll()},viewModelScope)
//    }
//}
//
//class ReadingRecordViewModel(
//    private val repo: ReadingRecordRepository
//) : PagingListViewModel<ReadingRecordModel>(OffsetPagingCursor(pageSize = 20){offset, count -> repo.getReadingRecordPage(offset, count)}) {
//    // 不覆写 loadIncremental，保持基类默认行为：刷新 = 重新拉取第一页并整体替换。
//    // 这是必须的——阅读记录里，已存在的记录会因为重新打开文章而被 touch 到最新，
//    // 排序位置发生变化，增量合并模型无法正确处理这种"记录被重新排到头部"的情况
//    private val deletable =
//        PagingDeletable(_uiState) { item, key -> item.url == key }
//
//    fun remove(url: String) {
//        deletable.removeItem(url, { repo.remove(url) }, viewModelScope)
//    }
//
//    fun removeAll() {
//        deletable.removeAll({ repo.removeAll() }, viewModelScope)
//    }
//
//
//}