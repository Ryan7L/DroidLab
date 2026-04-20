package com.ryan.wanandroid.ui.module.book.ui.activity

import android.content.Context
import android.content.Intent
import android.os.Parcelable
import androidx.activity.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.ryan.droidlab.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.droidlab.core.base.mvvm.vm.onError
import com.ryan.droidlab.core.base.mvvm.vm.onSuccess
import com.ryan.droidlab.core.utils.ext.collectIn
import com.ryan.droidlab.core.utils.ext.viewBinding
import com.ryan.droidlab.utils.ResUtils
import com.ryan.wanandroid.R
import com.ryan.wanandroid.databinding.ActivityBookDetailsBinding
import com.ryan.wanandroid.databinding.ActivityBookDetailsBinding.inflate
import com.ryan.wanandroid.event.ReadRecordAddedEvent
import com.ryan.wanandroid.event.ReadRecordUpdateEvent
import com.ryan.wanandroid.oldModel.model.BookBean
import com.ryan.wanandroid.oldModel.model.BookChapterBean
import com.ryan.wanandroid.ui.adapter.BookChapterAdapter
import com.ryan.wanandroid.ui.module.book.vm.BookViewModel
import com.ryan.wanandroid.utils.ImageLoader
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.MultiStateUtils.Companion.toContent
import com.ryan.wanandroid.utils.MultiStateUtils.Companion.toEmpty
import com.ryan.wanandroid.utils.MultiStateUtils.Companion.toError
import com.ryan.wanandroid.utils.UrlOpenUtils
import kotlinx.coroutines.CoroutineScope
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode
import kotlin.getValue
import kotlin.math.abs

class BookActivityNew : BaseMvvmActivity() {
    override val vb: ActivityBookDetailsBinding by viewBinding(ActivityBookDetailsBinding::inflate)
    override val vm: BookViewModel by viewModels()
    
    companion object {
        private const val PAGE_START = 0
        private const val PARAM_BOOK = "book"
        
        fun start(context: Context, bookBean: BookBean) {
            context.startActivity(Intent(context, BookActivity::class.java).apply {
                putExtra(PARAM_BOOK, bookBean as Parcelable)
            })
        }
    }
    
    private lateinit var bookBean: BookBean
    private lateinit var adapter: BookChapterAdapter
    
    private var currPage = PAGE_START
    
    override fun initViews() {
        bookBean = intent.getParcelableExtra(PARAM_BOOK)!!
        
        ImageLoader.userIcon(vb.rivBookImg, bookBean.cover)
        vb.abc.titleTextView.text = bookBean.name
        vb.tvBookName.text = bookBean.name
        vb.tvBookAuthor.text = bookBean.author
        vb.tvBookDesc.text = bookBean.desc
        vb.tvBookCopyright.text = bookBean.lisense
        vb.tvBookCopyright.setOnClickListener {
            UrlOpenUtils.with(bookBean.lisenseLink).open(this)
        }
        
        vb.rv.layoutManager = LinearLayoutManager(this)
        adapter = BookChapterAdapter()
        adapter.setEnableLoadMore(false)
        adapter.setOnLoadMoreListener({
            vm.getChapters(bookBean.id, currPage)
        }, vb.rv)
        adapter.setOnItemClickListener { _, _, position ->
            val item: BookChapterBean = adapter.getItem(position) ?: return@setOnItemClickListener
            UrlOpenUtils.with(item.articleBean).open(this)
        }
        vb.rv.adapter = adapter
        MultiStateUtils.setEmptyAndErrorClick(vb.msv) {
            MultiStateUtils.toLoading(vb.msv)
            vm.getChapters(bookBean.id, currPage)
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
        vm.getChapters(bookBean.id, currPage)
    }
    
    override val isRegisterEventBus: Boolean
        get() = true
    
    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onReadRecordAddedEvent(event: ReadRecordAddedEvent) {
        run {
            adapter.data.forEachIndexed { index, bookChapterBean ->
                if (bookChapterBean.articleBean.link == event.readRecordModel.link) {
                    bookChapterBean.time = event.readRecordModel.time
                    bookChapterBean.percent = event.readRecordModel.percentFloat
                    adapter.notifyItemChanged(index)
                    return@run
                }
            }
        }
    }
    
    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onReadRecordUpdateEvent(event: ReadRecordUpdateEvent) {
        run {
            adapter.data.forEachIndexed { index, bookChapterBean ->
                if (bookChapterBean.articleBean.link == event.link) {
                    if (event.time != null) {
                        bookChapterBean.time = event.time
                    }
                    if (event.percent != null) {
                        bookChapterBean.percent = (event.percent.toFloat() / 10000).coerceIn(0f, 1f)
                    }
                    adapter.notifyItemChanged(index)
                    return@run
                }
            }
        }
    }
    
    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.bookDetailState.collectIn(scope) {
            it.onSuccess { d->
                getBookChaptersSuccess(d.data, d.currPage, d.isOver)
            }.onError {
                getBookChaptersFailed()
            }
            
        }
    }
    
    private fun getBookChaptersSuccess(
        list: List<BookChapterBean>, curPage: Int, isOver: Boolean
    ) {
        currPage = curPage + PAGE_START
        if (curPage == 1) {
            adapter.setNewData(list)
            adapter.setEnableLoadMore(true)
            if (list.isEmpty()) {
                toEmpty(vb.msv)
            } else {
                toContent(vb.msv)
            }
        } else {
            adapter.addData(list)
            adapter.loadMoreComplete()
        }
        if (isOver) {
            adapter.loadMoreEnd()
        }
    }
    
    private fun getBookChaptersFailed() {
        adapter.loadMoreFail()
        if (currPage == PAGE_START) {
            toError(vb.msv)
        }
    }
}