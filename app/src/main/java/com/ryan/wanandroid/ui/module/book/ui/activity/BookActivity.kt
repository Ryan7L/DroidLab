package com.ryan.wanandroid.ui.module.book.ui.activity

import android.content.Context
import android.content.Intent
import android.os.Parcelable
import androidx.activity.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.ryan.wanandroid.common.base.mvvm.ui.BaseMvvmActivity
import com.ryan.wanandroid.common.base.mvvm.vm.onError
import com.ryan.wanandroid.common.base.mvvm.vm.onSuccess
import com.ryan.wanandroid.common.utils.ext.collectIn
import com.ryan.wanandroid.common.utils.ext.viewBinding
import com.ryan.devdroid.common.utils.ResUtils
import com.ryan.wanandroid.R
import com.ryan.wanandroid.databinding.ActivityBookDetailsBinding
import com.ryan.wanandroid.model.entity.ReadingType
import com.ryan.wanandroid.model.model.BookChapterModel
import com.ryan.wanandroid.model.model.BookModel
import com.ryan.wanandroid.ui.adapter.BookChapterAdapter
import com.ryan.wanandroid.ui.module.book.vm.BookViewModel
import com.ryan.wanandroid.utils.ImageLoader
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.ryan.wanandroid.utils.ext.loadMoreCompleted
import com.ryan.wanandroid.utils.ext.toContent
import com.ryan.wanandroid.utils.ext.toEmpty
import com.ryan.wanandroid.utils.ext.toError
import kotlinx.coroutines.CoroutineScope
import kotlin.math.abs

/**
 * 书籍界面
 *
 */
class BookActivity : BaseMvvmActivity() {
    override val vb: ActivityBookDetailsBinding by viewBinding(ActivityBookDetailsBinding::inflate)
    override val vm: BookViewModel by viewModels {
        BookViewModel.Factory
    }
    
    companion object {
        private const val PAGE_START = 0
        private const val PARAM_BOOK = "book"
        
        fun start(context: Context, bookBean: BookModel) {
            context.startActivity(Intent(context, BookActivity::class.java).apply {
                putExtra(PARAM_BOOK, bookBean as Parcelable)
            })
        }
    }
    
    private lateinit var bookBean: BookModel
    private lateinit var adapter: BookChapterAdapter
    
    private var currPage = PAGE_START
    
    override fun initViews() {
        bookBean = intent.getParcelableExtra(PARAM_BOOK)!!
        ImageLoader.userIcon(vb.rivBookImg, bookBean.cover)
        vb.abc.titleTextView.text = bookBean.name
        vb.tvBookName.text = bookBean.name
        vb.tvBookAuthor.text = bookBean.author
        vb.tvBookDesc.text = bookBean.desc
        vb.tvBookCopyright.text = bookBean.license
        vb.tvBookCopyright.setOnClickListener {
            UrlOpenUtils.with(bookBean.licenseLink).open(this)
        }
        
        vb.rv.layoutManager = LinearLayoutManager(this)
        adapter = BookChapterAdapter()
        vb.srl.setOnLoadMoreListener {
            vm.loadMore()
        }
        adapter.setOnItemClickListener { _, _, position ->
            val item: BookChapterModel = adapter.getItem(position)
            UrlOpenUtils.with(item.articleModel).open(this, ReadingType.BOOK_CHAPTER)
        }
        vb.rv.adapter = adapter
        MultiStateUtils.setEmptyAndErrorClick(vb.msv) {
            MultiStateUtils.toLoading(vb.msv)
            vm.refresh(bookBean.id)
        }
        vb.abl.addOnOffsetChangedListener { abl, offset ->
            if (abs(offset) == abl.totalScrollRange) {
                vb.abc.titleTextView.alpha = 1f
                val color = ResUtils.getThemeColor(vb.abc, R.attr.colorMainOrSurface)
                vb.abc.setBackgroundColor(color)
                vb.llTop.alpha = 1F
            } else {
                vb.abc.titleTextView.alpha = 0f
                val color = ResUtils.getThemeColor(vb.abc, R.attr.colorTransparent)
                vb.abc.setBackgroundColor(color)
                vb.llTop.alpha = 1f - (abs(offset).toFloat() / abl.totalScrollRange.toFloat())
            }
        }
        vb.ctbl.post {
            vb.ctbl.minimumHeight = vb.abc.actionBar.height
            vb.ctbl.scrimVisibleHeightTrigger = vb.abc.actionBar.height
        }
    }
    
    override fun loadData() {
        MultiStateUtils.toLoading(vb.msv)
        vm.refresh(bookBean.id)
    }
    
    override val isRegisterEventBus: Boolean
        get() = true

//    @Subscribe(threadMode = ThreadMode.MAIN)
//    fun onReadRecordAddedEvent(event: ReadRecordAddedEvent) {
//        run {
//            adapter.data.forEachIndexed { index, bookChapterBean ->
//                if (bookChapterBean.articleModel.link == event.readRecordModel.link) {
//                    bookChapterBean.time = event.readRecordModel.time
//                    bookChapterBean.percent = event.readRecordModel.percentFloat
//                    adapter.notifyItemChanged(index)
//                    return@run
//                }
//            }
//        }
//    }

//    @Subscribe(threadMode = ThreadMode.MAIN)
//    fun onReadRecordUpdateEvent(event: ReadRecordUpdateEvent) {
//        run {
//            adapter.data.forEachIndexed { index, bookChapterBean ->
//                if (bookChapterBean.articleModel.link == event.link) {
//                    if (event.time != null) {
//                        bookChapterBean.time = event.time
//                    }
//                    if (event.percent != null) {
//                        bookChapterBean.percent = (event.percent.toFloat() / 10000).coerceIn(0f, 1f)
//                    }
//                    adapter.notifyItemChanged(index)
//                    return@run
//                }
//            }
//        }
//    }
    
    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
       vm.bookChapterUiState.collectIn(scope){
           it.onSuccess { (data, isFromCache) ->
               if (vm.isRefresh){
                   adapter.submitList(data)
                   if (data.isNullOrEmpty()){
                       vb.msv.toEmpty(true)
                   }else{
                       vb.msv.toContent()
                   }
               }else{
                   adapter.addAll(data?:emptyList())
                   vb.srl.loadMoreCompleted(true,vm.isOver)
               }
           }.onError {
               if (vm.curPage == 0){
                   vb.msv.toError()
               }
               if (!vm.isRefresh){
                   vb.srl.loadMoreCompleted(false)
               }
           }
       }
    }

}