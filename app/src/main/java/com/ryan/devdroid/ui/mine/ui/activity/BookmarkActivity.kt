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
import com.ryan.devdroid.domain.model.BookmarkModel
import com.ryan.devdroid.ui.mine.adapter.BookmarkAdapter
import com.ryan.devdroid.ui.mine.vm.BookmarkViewModel
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.dialog.TipDialog
import com.ryan.wanandroid.common.toast.ToastMaker
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.wanandroid.databinding.ActivityBookmarkBinding
import com.ryan.wanandroid.utils.UrlOpenUtils
import kotlinx.coroutines.CoroutineScope

/**
 * 收藏列表页。
 *
 * 下拉刷新（SmartRefreshLayout）负责拉取"比当前最新一条更新的增量数据"并追加到头部；
 * 上拉加载更多（BRVAH4 TrailingLoadStateAdapter）负责按 offset 分页向后翻页，追加到尾部。
 * 两个操作互斥：任意时刻只允许一个在进行，避免 offset/游标计算相互干扰。
 * 具体的分页游标、互斥判断、增量查询逻辑都下放在 [BookmarkViewModel] 里，
 * 这个类只负责"根据 UI 状态摆布界面"，不参与任何业务判断。
 */
class BookmarkActivity : BaseMvvmActivity() {
    override val vb: ActivityBookmarkBinding by viewBinding(ActivityBookmarkBinding::inflate)
    
    override val vm: BookmarkViewModel by viewModels {
        viewModelFactory {
            initializer {
                BookmarkViewModel(BookmarkRepository(WanDb.db().bookmarkDao()))
            }
        }
    }
    
    companion object {
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, BookmarkActivity::class.java))
        }
    }
    
    /** BRVAH4 的收藏列表适配器 */
    private var adapter: BookmarkAdapter? = null
    
    private lateinit var pagingController: PagingListController<BookmarkModel>
    
    override fun initViews() {
        // 顶部操作栏右侧"全部删除"按钮：弹二次确认对话框，确认后交给 ViewModel 处理
        vb.actionBar.setOnRightTextClickListener {
            TipDialog.with(this).message(R.string.are_you_sure_you_want_to_delete_them_all)
                .onYes { vm.deleteAll() }.show()
        }
        pagingController = PagingListController(vb.msv, vb.refreshLayout, vb.rv)
        
        adapter = BookmarkAdapter().apply {
            // 点击整行内容区域：跳转浏览器/内置页面打开这条收藏对应的链接
            addOnItemChildClickListener(R.id.contentContainer) { adapter, view, position ->
                val item = adapter.getItem(position)
                UrlOpenUtils.with(item.url).title(item.title).open(this@BookmarkActivity)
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
                    this@BookmarkActivity.openBrowser(item.url)
                } else {
                    ToastMaker.showShort(getString(R.string.the_link_is_empty))
                }
            }
            // 点击删除按钮：交给 ViewModel 按 url 删除对应收藏
            addOnItemChildClickListener(R.id.deleteBtn) { adapter, view, position ->
                vm.deleteByUrl(adapter.getItem(position).url)
            }
        }
        pagingController.setup(adapter = adapter!!, onRefresh = {
            vm.refresh()
        }, onLoadMore = {
            vm.loadMore()
        }, onRetryClick = {
            vm.refresh()
        })
    }
    
    override fun loadData() {
        super.loadData()
        // 只有当前 uiState 里完全没有数据时，才需要发起首次加载；
        // 如果已经有数据（比如旋转屏幕导致 Activity 重建、重新走一遍 loadData），
        // 说明这不是真正的"第一次打开"，交给下面 addObserver 里的 collectIn
        // 重新订阅时拿到的既有状态直接恢复界面，不需要重复请求
        if (vm.uiState.value.data.isEmpty()) {
            vb.msv.toLoading()
            vm.refresh()
        }
    }
    
    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        
        vm.uiState.collectIn(scope) { state ->
            val lastAction = pagingController.bindState(state) { data, onCommit ->
                adapter?.submitList(data,onCommit)
            }
            
            when (lastAction) {
                DeleteAction.Failure -> ToastMaker.showShort(getString(R.string.deletion_failed))
                DeleteAction.Cleared -> {
                    vb.msv.toEmpty()
                    pagingController.adapterHelper?.trailingLoadState = LoadState.NotLoading(false)
                }
                
                else -> Unit
            }
            
            if (state.lastAction != null) {
                vm.consumeLastAction()
            }
        }
    }
}