package com.ryan.devdroid.ui.mine.ui.activity

import android.content.Context
import android.content.Intent
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.recyclerview.widget.LinearLayoutManager
import com.chad.library.adapter4.QuickAdapterHelper
import com.chad.library.adapter4.loadState.LoadState
import com.chad.library.adapter4.loadState.trailing.TrailingLoadStateAdapter
import com.ryan.devdroid.common.ext.collectIn
import com.ryan.devdroid.common.ext.copy
import com.ryan.devdroid.common.ext.onRefreshFailed
import com.ryan.devdroid.common.ext.onRefreshSuccess
import com.ryan.devdroid.common.ext.openBrowser
import com.ryan.devdroid.common.ext.setErrorAndEmptyClickListener
import com.ryan.devdroid.common.ext.setRefreshListener
import com.ryan.devdroid.common.ext.toContent
import com.ryan.devdroid.common.ext.toEmpty
import com.ryan.devdroid.common.ext.toError
import com.ryan.devdroid.common.ext.toLoading
import com.ryan.devdroid.common.ext.viewBinding
import com.ryan.devdroid.data.local.WanDb
import com.ryan.devdroid.data.repository.ReadingRecordRepository
import com.ryan.devdroid.domain.model.ReadingRecordModel
import com.ryan.devdroid.ui.mine.adapter.ReadingRecordAdapter
import com.ryan.devdroid.ui.mine.vm.ReadingRecordListUiState
import com.ryan.devdroid.ui.mine.vm.ReadingRecordViewModel
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.dialog.TipDialog
import com.ryan.wanandroid.common.toast.ToastMaker
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.wanandroid.databinding.ActivityReadRecordBinding
import com.ryan.wanandroid.event.ReadRecordAddedEvent
import com.ryan.wanandroid.event.ReadRecordUpdateEvent
import com.ryan.wanandroid.utils.UrlOpenUtils
import kotlinx.coroutines.CoroutineScope
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

/**
 * 阅读记录列表页。UI 交互与 BookmarkActivity 完全一致（下拉刷新/上拉加载更多/
 * 单条删除/全部删除），唯一区别是数据来源是阅读记录而非收藏，以及多了 EventBus
 * 接收外部页面的新增/更新通知。EventBus 只负责"转发通知"，不参与任何数据处理，
 * 具体怎么刷新交给 ViewModel.onExternalDataChanged() 内部决定。
 */
class ReadingRecordActivity : BaseMvvmActivity() {
    override val vb: ActivityReadRecordBinding by viewBinding(ActivityReadRecordBinding::inflate)
    
    override val vm: ReadingRecordViewModel by viewModels {
        viewModelFactory {
            initializer {
                ReadingRecordViewModel(ReadingRecordRepository(WanDb.db().readingRecordDao()))
            }
        }
    }
    
    override val isRegisterEventBus: Boolean get() = true
    
    companion object {
        fun start(context: Context) {
            context.startActivity(Intent(context, ReadingRecordActivity::class.java))
        }
    }
    
    private var adapter: ReadingRecordAdapter? = null
    private var adapterHelper: QuickAdapterHelper? = null
    
    /**
     * 其他页面新增了一条阅读记录时触发（比如用户刚打开一篇新文章）。
     * 不在这里做任何数据拼接，统一交给 ViewModel 重新拉取，避免自己在 Activity
     * 里维护一份"要不要合并/去重"的逻辑。
     */
    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onReadRecordAddedEvent(event: ReadRecordAddedEvent) {
        vm.onExternalDataChanged()
    }
    
    /**
     * 其他页面更新了某条阅读记录（比如阅读进度变化、标题变化，或者 lastTime 被 touch
     * 导致排序前移）时触发。同样直接交给 ViewModel 重新拉取，
     * 不在这里手动比对/替换某一项——见 ReadingRecordViewModel.refresh() 的详细说明，
     * 手动合并在这个模型下无法正确处理"记录被重新排到头部"这种情况。
     */
    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onReadRecordUpdateEvent(event: ReadRecordUpdateEvent) {
        vm.onExternalDataChanged()
    }
    
    override fun initViews() {
        vb.rv.isFocusable = false
        
        vb.actionBar.setOnRightTextClickListener {
            TipDialog.with(this).message(R.string.are_you_sure_you_want_to_delete_them_all)
                .onYes { vm.removeAll() }.show()
        }
        
        vb.refreshLayout.setRefreshListener {
            vm.refresh()
        }
        
        vb.rv.layoutManager = LinearLayoutManager(this)
        adapter = ReadingRecordAdapter().apply {
            addOnItemChildClickListener(R.id.contentContainer) { adapter, view, position ->
                val item = adapter.getItem(position)
                UrlOpenUtils.with(item.url).title(item.title).open(this@ReadingRecordActivity)
            }
            addOnItemChildClickListener(R.id.copyBtn) { adapter, view, position ->
                adapter.getItem(position).url.copy()
                ToastMaker.showShort(getString(R.string.copied))
            }
            addOnItemChildClickListener(R.id.openBtn) { adapter, view, position ->
                val item = adapter.getItem(position)
                if (item.url.isNotBlank()) {
                    this@ReadingRecordActivity.openBrowser(item.url)
                } else {
                    ToastMaker.showShort(getString(R.string.the_link_is_empty))
                }
            }
            addOnItemChildClickListener(R.id.deleteBtn) { adapter, view, position ->
                vm.remove(adapter.getItem(position).url)
            }
        }
        adapter?.animationEnable = false
        
        adapterHelper = QuickAdapterHelper.Builder(adapter!!)
            .setTrailingLoadStateAdapter(object : TrailingLoadStateAdapter.OnTrailingListener {
                override fun onLoad() {
                    vb.refreshLayout.setEnableRefresh(false)
                    vm.loadMore()
                }
                
                override fun onFailRetry() {
                    vb.refreshLayout.setEnableRefresh(false)
                    vm.loadMore()
                }
                
                override fun isAllowLoading(): Boolean {
                    return !vb.refreshLayout.isRefreshing
                }
            }).build()
        
        vb.rv.adapter = adapterHelper?.adapter
        
        vb.msv.setErrorAndEmptyClickListener {
            vb.msv.toLoading()
            vm.refresh()
        }
        
        vb.refreshLayout.setEnableRefresh(false)
        adapterHelper?.trailingLoadState = LoadState.NotLoading(false)
    }
    
    override fun loadData() {
        super.loadData()
        if (vm.uiState.value.data.isEmpty()) {
            vb.msv.toLoading()
            vm.refresh()
        }
    }
    
    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        
        var lastSubmittedData: List<ReadingRecordModel>? = null
        
        vm.uiState.collectIn(scope) { state ->
            if (state.data !== lastSubmittedData) {
                lastSubmittedData = state.data
                
                if (state.data.isEmpty()) {
                    vb.msv.toEmpty()
                    adapter?.submitList(state.data)
                } else {
                    vb.refreshLayout.setEnableRefresh(true)
                    adapter?.submitList(state.data) {
                        vb.msv.toContent()
                    }
                }
            }
            
            if (state.isRefreshing) {
                vb.refreshLayout.autoRefresh()
            }
            
            if (state.isLoadingMore) {
                adapterHelper?.trailingLoadState = LoadState.Loading
            }
            
            when (val action = state.lastAction) {
                is ReadingRecordListUiState.LastAction.RefreshResult -> {
                    if (action.success) {
                        vb.refreshLayout.onRefreshSuccess()
                    } else {
                        if (state.data.isEmpty()) {
                            vb.msv.toError()
                        }
                        vb.refreshLayout.onRefreshFailed()
                    }
                }
                
                is ReadingRecordListUiState.LastAction.LoadMoreResult -> {
                    adapterHelper?.trailingLoadState = if (action.success) {
                        LoadState.NotLoading(!action.hasMore)
                    } else {
                        LoadState.Error(Exception("加载更多失败"))
                    }
                }
                
                is ReadingRecordListUiState.LastAction.DeleteFailure -> {
                    ToastMaker.showShort(getString(R.string.deletion_failed))
                }
                
                ReadingRecordListUiState.LastAction.AllCleared -> {
                    adapterHelper?.trailingLoadState = LoadState.NotLoading(false)
                }
                
                null -> Unit
            }
            
            vb.refreshLayout.setEnableRefresh(!state.isLoadingMore)
            
            if (state.lastAction != null) {
                vm.consumeLastAction()
            }
        }
    }
}