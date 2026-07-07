package com.ryan.devdroid.ui.mine.ui.activity

import android.content.Context
import android.content.Intent
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.recyclerview.widget.LinearLayoutManager
import com.chad.library.adapter4.BaseQuickAdapter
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
import com.ryan.devdroid.data.repository.BookmarkRepository
import com.ryan.devdroid.domain.model.BookmarkModel
import com.ryan.devdroid.ui.mine.adapter.BookmarkAdapter
import com.ryan.devdroid.ui.mine.vm.BookmarkListUiState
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
    
    /** 包装了 adapter，额外附加了"加载更多"这一末尾状态项的 Helper */
    private var adapterHelper: QuickAdapterHelper? = null
    
    override fun initViews() {
        vb.rv.isFocusable = false
        // 顶部操作栏右侧"全部删除"按钮：弹二次确认对话框，确认后交给 ViewModel 处理
        vb.actionBar.setOnRightTextClickListener {
            TipDialog.with(this).message(R.string.are_you_sure_you_want_to_delete_them_all)
                .onYes { vm.deleteAll() }.show()
        }
        
        // 下拉刷新的触发入口：只负责发起请求，具体是否被互斥拦截、
        // 拦截时该怎么结束动画，都由 vm.refresh() 内部处理，这里不需要关心
        vb.refreshLayout.setRefreshListener {
            vm.refresh()
        }
        
        vb.rv.layoutManager = LinearLayoutManager(this)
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
        adapter?.setItemAnimation(BaseQuickAdapter.AnimationType.SlideInRight)
        adapter?.animationEnable = false
        adapterHelper = QuickAdapterHelper.Builder(adapter!!)
            .setTrailingLoadStateAdapter(object : TrailingLoadStateAdapter.OnTrailingListener {
                override fun onLoad() {
                    // 加载更多开始时，禁用下拉刷新手势：因为 SmartRefreshLayout
                    // 是"手指松开下拉手势后就先进入视觉上的刷新状态，再回调 listener"，
                    // 如果不提前禁用，用户在加载更多期间下拉，会触发一次被互斥拦截、
                    // 进而需要额外处理"转圈动画卡死"的刷新请求——直接禁用手势能从源头避免这个问题
                    vb.refreshLayout.setEnableRefresh(false)
                    vm.loadMore()
                }
                
                override fun onFailRetry() {
                    // 失败重试走同样的流程；ViewModel 内部的 offset 在上次失败时未被推进，
                    // 所以这次重试请求的是同一页，不会漏页
                    vb.refreshLayout.setEnableRefresh(false)
                    vm.loadMore()
                }
                
                override fun isAllowLoading(): Boolean {
                    // 反过来的互斥保护：如果下拉刷新正在进行，不允许触发加载更多，
                    // 避免两个操作同时读写 ViewModel 里的分页游标/ 列表状态
                    return !vb.refreshLayout.isRefreshing
                }
            }).build()
        
        vb.rv.adapter = adapterHelper?.adapter
        
        // 点击"错误/空状态"页面时的重试入口：切回 loading 态并重新发起一次刷新
        vb.msv.setErrorAndEmptyClickListener {
            vb.msv.toLoading()
            vm.refresh()
        }
        // 首次进入时先禁用下拉刷新手势：这时候 MultiStateView 处于 loading 态，
        // content 区域（含 refreshLayout）不可见，不需要用户此刻能对它下拉操作，
        // 等首次数据加载完成、真正切到 content 态时再重新启用
        vb.refreshLayout.setEnableRefresh(false)
        // 初始状态：还没有加载过任何一页，明确告知 adapterHelper 当前"没有更多数据"，
        // 避免末尾状态项在数据为空时显示出不必要的"加载中/加载更多"占位视图
        adapterHelper?.trailingLoadState = LoadState.NotLoading(false)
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
        
        // 记录"上一次真正提交给 adapter 的列表引用"，用于识别并跳过
        // 因为 vm.consumeLastAction() 清空 lastAction 而触发的重复回调
        // （data 字段本身没有变化，只是 lastAction 变了）。
        //
        // 这里没有把 uiState 拆分成多个独立的 .map{}.collectIn{} 订阅来做过滤，
        // 是为了保留"提交列表数据"和"处理 lastAction 触发动画"这两件事
        // 发生在同一个 collectIn 回调、同一个执行栈里的顺序保证——
        // 如果拆成多条独立协程各自订阅，虽然能用 distinctUntilChanged 过滤重复，
        // 但 submitList 内部走异步 DiffUtil 计算，不保证在动画结束前真正渲染完成，
        // 会重新引入"动画已经停了，但列表内容还没刷出来"的时序竞争问题。
        var lastSubmittedData: List<BookmarkModel>? = null
        
        vm.uiState.collectIn(scope) { state ->
            // 引用比较（===）而非内容比较：data class 的 copy() 在没有显式修改
            // data 字段时，会直接复用原来的 List 引用，不会重新创建一份新列表，
            // 所以可以用简单高效的引用比较来判断"这次的 data 是否和上次完全相同"
            if (state.data !== lastSubmittedData) {
                lastSubmittedData = state.data
                
                if (state.data.isEmpty()) {
                    vb.msv.toEmpty()
                    adapter?.submitList(state.data)
                } else {
                    // 首次真正有内容展示出来后，才允许用户下拉刷新；
                    // 这里不用担心和 isLoadingMore 期间的 setEnableRefresh(false) 冲突，
                    // 因为下面 vb.refreshLayout.setEnableRefresh(!state.isLoadingMore)
                    // 每次都会根据最新的 isLoadingMore 重新计算，天然覆盖了这一行的效果
                    vb.refreshLayout.setEnableRefresh(true)
                    adapter?.submitList(state.data){
                        // commitCallback 会在 AsyncListDiffer 后台 diff 计算完成、
                        // notifyItemRangeInserted 等回调真正执行完毕之后，在主线程被调用。
                        // 只有到了这一刻，RecyclerView 的 adapter 才真正持有完整的 N 条数据，
                        // 这时候再让 RecyclerView 从 GONE 变 VISIBLE，才会是"一次性按最终数据布局"，
                        // 不会经历"先以 0 条布局一次，再插入 N 条"这个会导致滚动位置调整的中间状态
                        vb.msv.toContent()
                    }
                    
                }
            }
            
            // isRefreshing 为 true：说明刷新请求仍在进行中——
            // 可能是用户刚触发的，也可能是 Activity 在请求完成前被重建、
            // 现在需要把动画状态恢复出来（因为 viewModelScope 不会因重建而取消，
            // 请求本身仍在正常进行，只是负责展示动画的 View 层被重新创建了）。
            // autoRefresh() 是 SmartRefreshLayout 提供的、不经过手势下拉、
            // 用代码方式让布局进入"正在刷新"视觉状态的方法，不会重复触发 setRefreshListener
            if (state.isRefreshing) {
                vb.refreshLayout.autoRefresh()
            }
            
            // isLoadingMore 同理：让加载更多的转圈动画在 Activity 重建后能重新显示出来
            if (state.isLoadingMore) {
                adapterHelper?.trailingLoadState = LoadState.Loading
            }
            
            // lastAction 记录的是"最近一次操作刚完成时"的结果，
            // 只应该在这里被处理一次（结束动画/提示错误），处理完就要调用
            // consumeLastAction() 清空，避免重建后被同一个结果重放一遍
            when (val action = state.lastAction) {
                is BookmarkListUiState.LastAction.RefreshResult -> {
                    if (action.success) {
                        vb.refreshLayout.onRefreshSuccess()
                    } else {
                        // 只有当前列表本来就是空的、这次刷新又失败了，
                        // 才需要展示整页错误态；如果列表已经有内容，
                        // 只需要提示"这次刷新失败"，保留原有内容继续展示
                        if (state.data.isEmpty()) {
                            vb.msv.toError()
                        }
                        vb.refreshLayout.onRefreshFailed()
                    }
                }
                
                is BookmarkListUiState.LastAction.LoadMoreResult -> {
                    adapterHelper?.trailingLoadState = if (action.success) {
                        // hasMore 语义是"数据源里还有没有更多"，
                        // NotLoading(Boolean) 构造参数语义是"是否已经没有更多了"，
                        // 两者刚好相反，所以这里需要取反（!action.hasMore）
                        LoadState.NotLoading(!action.hasMore)
                    } else {
                        LoadState.Error(Exception("加载更多失败"))
                    }
                }
                is BookmarkListUiState.LastAction.DeleteFailure -> {
                    ToastMaker.showShort("删除失败")
                }
                // 列表被清空后，把末尾状态重置为"没有更多数据"，
                // 和 initViews() 里首次进入时设置的初始值保持一致语义
                BookmarkListUiState.LastAction.AllCleared -> {
                    vb.msv.toEmpty()
                    adapterHelper?.trailingLoadState = LoadState.NotLoading(false)
                }
                null -> Unit
            }
            
            // 加载更多期间禁用下拉刷新；一旦不再处于加载更多状态
            // （无论是成功、失败，还是因为跟刷新互斥而被跳过），立刻恢复。
            // 交由 isLoadingMore 这个可恢复的状态统一驱动开关，
            // 而不是分散在 onLoad/成功/失败三处各自手动 setEnableRefresh，容易漏掉某个分支
            vb.refreshLayout.setEnableRefresh(!state.isLoadingMore)
            
            // 处理完这次 lastAction 后立即消费掉，避免下一次因为其他字段变化
            // 触发的 collectIn 回调里，重复执行同一个 lastAction 对应的动画反馈
            if (state.lastAction != null) {
                vm.consumeLastAction()
            }
        }
    }
}