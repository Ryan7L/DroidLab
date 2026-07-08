package com.ryan.devdroid.ui.mine.ui.activity

import android.content.Context
import android.content.Intent
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.chad.library.adapter4.loadState.LoadState
import com.ryan.devdroid.common.core.pagin.DeleteAction
import com.ryan.devdroid.common.core.pagin.PagingListController
import com.ryan.devdroid.common.ext.collectIn
import com.ryan.devdroid.common.ext.copy
import com.ryan.devdroid.common.ext.openBrowser
import com.ryan.devdroid.common.ext.toEmpty
import com.ryan.devdroid.common.ext.toLoading
import com.ryan.devdroid.common.ext.viewBinding
import com.ryan.devdroid.data.local.WanDb
import com.ryan.devdroid.data.repository.BookmarkRepository
import com.ryan.devdroid.data.repository.ReadingRecordRepository
import com.ryan.devdroid.domain.model.RecordModel
import com.ryan.devdroid.ui.mine.adapter.RecordAdapter
import com.ryan.devdroid.ui.mine.vm.RecordViewModel
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.dialog.TipDialog
import com.ryan.wanandroid.common.toast.ToastMaker
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.wanandroid.databinding.ActivityRecordBinding
import com.ryan.wanandroid.event.ReadRecordAddedEvent
import com.ryan.wanandroid.event.ReadRecordUpdateEvent
import com.ryan.wanandroid.utils.UrlOpenUtils
import kotlinx.coroutines.CoroutineScope
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

/**
 * 收藏列表页 / 阅读记录列表页的合并实现。
 *
 * 两者在 UI 交互上完全一致（下拉刷新/上拉加载更多/单条删除/全部删除），
 * 只有数据来源不同（收藏 vs 阅读记录），以及阅读记录额外需要通过 EventBus
 * 接收外部页面（比如文章详情页）的新增/更新通知。用同一个 Activity + [isBookmark]
 * 标志区分两种模式，而不是各自维护一份几乎相同的 Activity 代码。
 *
 * @param isBookmark true 表示书签模式，false 表示阅读记录模式；由启动 Intent 携带
 */
class RecordActivity : BaseMvvmActivity() {
    override val vb: ActivityRecordBinding by viewBinding(ActivityRecordBinding::inflate)
    
    private val isBookmark: Boolean by lazy {
        intent.getBooleanExtra(EXTRA_IS_BOOKMARK, false)
    }
    
    override val vm: RecordViewModel by viewModels {
        viewModelFactory {
            initializer {
                RecordViewModel(
                    BookmarkRepository(WanDb.db().bookmarkDao()),
                    ReadingRecordRepository(WanDb.db().readingRecordDao()),
                    isBookmark
                )
            }
        }
    }
    
    /**
     * 只有阅读记录模式才需要监听 EventBus——收藏的新增/更新完全在本页面内部
     * 通过收藏按钮触发，不存在"外部页面写入收藏后需要通知这里刷新"的场景；
     * 阅读记录则不同，用户在文章详情页阅读时会持续 touch 阅读进度/lastTime，
     * 需要外部页面主动通知这里刷新。书签模式下不注册，避免无意义的订阅开销，
     * 也避免混淆——书签模式下这两个 @Subscribe 方法永远不会被触发。
     */
    override val isRegisterEventBus: Boolean get() = !isBookmark
    
    companion object {
        private const val EXTRA_IS_BOOKMARK = "isBookmark"
        
        @JvmStatic
        fun start(context: Context, isBookmark: Boolean) {
            val intent =
                Intent(context, RecordActivity::class.java).putExtra(EXTRA_IS_BOOKMARK, isBookmark)
            context.startActivity(intent)
        }
    }
    
    private var adapter: RecordAdapter<RecordModel>? = null
    
    private lateinit var pagingController: PagingListController<RecordModel>
    
    /**
     * 其他页面新增了一条阅读记录时触发（比如用户刚打开一篇新文章）。
     * 只有阅读记录模式下 isRegisterEventBus 为 true，这个方法才会真正被调用。
     * 不在这里做任何数据拼接，统一交给 ViewModel 重新拉取。
     */
    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onReadRecordAddedEvent(event: ReadRecordAddedEvent) {
        if (isBookmark)return
        vm.refresh()
    }
    
    /**
     * 其他页面更新了某条阅读记录（阅读进度变化、标题变化，或者 lastTime 被 touch
     * 导致排序前移）时触发。同样直接交给 ViewModel 重新拉取，不在这里手动比对/
     * 替换某一项——阅读记录的排序会因为已有记录被访问而变化，手动合并无法正确
     * 处理"记录被重新排到头部"这种情况，只有整体重新拉取才能保证数据正确。
     */
    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onReadRecordUpdateEvent(event: ReadRecordUpdateEvent) {
        if (isBookmark)return
        vm.refresh()
    }
    
    override fun initViews() {
        // 页面标题按模式区分；书签/阅读记录对应各自的字符串资源
        vb.actionBar.titleTextView.setText(
            if (isBookmark) R.string.bookmark else R.string.reading_history
        )
        
        vb.actionBar.setOnRightTextClickListener {
            TipDialog.with(this).message(R.string.are_you_sure_you_want_to_delete_them_all)
                .onYes { vm.deleteAll() }.show()
        }
        
        pagingController = PagingListController(vb.msv, vb.refreshLayout, vb.rv)
        
        adapter = RecordAdapter<RecordModel>().apply {
            // 点击整行内容区域：跳转浏览器/内置页面打开这条记录对应的链接
            addOnItemChildClickListener(R.id.contentContainer) { adapter, view, position ->
                val item = adapter.getItem(position)
                UrlOpenUtils.with(item.url).title(item.title).open(this@RecordActivity)
            }
            // 点击复制按钮：把链接复制到剪贴板并提示
            addOnItemChildClickListener(R.id.copyBtn) { adapter, view, position ->
                adapter.getItem(position).url.copy()
                ToastMaker.showShort(getString(R.string.copied))
            }
            // 点击"用浏览器打开"按钮：链接为空时给出提示，避免打开一个空白页面
            addOnItemChildClickListener(R.id.openBtn) { adapter, view, position ->
                val item = adapter.getItem(position)
                if (item.url.isNotBlank()) {
                    this@RecordActivity.openBrowser(item.url)
                } else {
                    ToastMaker.showShort(getString(R.string.the_link_is_empty))
                }
            }
            // 点击删除按钮：书签/阅读记录共用同一个 vm.deleteByUrl，
            // 内部会按 isBookmark 分流到对应的 Repository 方法
            addOnItemChildClickListener(R.id.deleteBtn) { adapter, view, position ->
                vm.deleteByUrl(adapter.getItem(position).url)
            }
        }
        
        pagingController.setup(
            adapter = adapter!!,
            onRefresh = { vm.refresh() },
            onLoadMore = { vm.loadMore() },
            onRetryClick = { vm.refresh() })
    }
    
    override fun loadData() {
        super.loadData()
        // 只有当前 uiState 里完全没有数据时，才需要发起首次加载；
        // 如果已经有数据（比如旋转屏幕导致 Activity 重建），交给下面 addObserver
        // 里的 collectIn 重新订阅时拿到的既有状态直接恢复界面，不需要重复请求
        if (vm.uiState.value.data.isEmpty()) {
            vb.msv.toLoading()
            vm.refresh()
        }
    }
    
    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        
        vm.uiState.collectIn(scope) { state ->
            val lastAction = pagingController.bindState(state) { data, onCommit ->
                adapter?.submitList(data, onCommit)
            }
            
            when (lastAction) {
                DeleteAction.Failure -> ToastMaker.showShort(getString(R.string.deletion_failed))
                DeleteAction.Cleared -> {vb.msv.toEmpty()}
                
                else -> Unit
            }
            
            if (state.lastAction != null) {
                vm.consumeLastAction()
            }
        }
    }
}