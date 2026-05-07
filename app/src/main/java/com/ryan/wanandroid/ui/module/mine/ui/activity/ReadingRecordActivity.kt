package com.ryan.wanandroid.ui.module.mine.ui.activity

import android.content.Context
import android.content.Intent
import android.text.TextUtils
import androidx.activity.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.ryan.droidlab.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.droidlab.core.base.mvvm.vm.onError
import com.ryan.droidlab.core.base.mvvm.vm.onFailure
import com.ryan.droidlab.core.base.mvvm.vm.onSuccess
import com.ryan.droidlab.core.utils.ext.collectIn
import com.ryan.droidlab.core.utils.ext.viewBinding
import com.ryan.droidlab.ui.dialog.TipDialog
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.droidlab.utils.CopyUtils
import com.ryan.droidlab.utils.IntentUtils
import com.ryan.wanandroid.R
import com.ryan.wanandroid.databinding.ActivityReadRecordBinding
import com.ryan.wanandroid.ui.adapter.ReadingRecordAdapter
import com.ryan.wanandroid.ui.module.mine.vm.ReadingRecordViewModel
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.ryan.wanandroid.utils.ext.loadMoreHelper
import com.ryan.wanandroid.utils.ext.setEmptyAndErrorClick
import com.ryan.wanandroid.utils.ext.toContent
import com.ryan.wanandroid.utils.ext.toEmpty
import com.ryan.wanandroid.utils.ext.toError
import com.ryan.wanandroid.utils.ext.toLoading
import com.ryan.wanandroid.widget.loadmore.LoadMoreHelper
import kotlinx.coroutines.CoroutineScope

class ReadingRecordActivity : BaseMvvmActivity() {
    override val vb: ActivityReadRecordBinding by viewBinding(ActivityReadRecordBinding::inflate)
    override val vm: ReadingRecordViewModel by viewModels {
        ReadingRecordViewModel.Factory
    }
    
    companion object {
        fun start(context: Context) {
            context.startActivity(Intent(context, ReadingRecordActivity::class.java))
        }
    }
    
    private lateinit var adapter: ReadingRecordAdapter
    
    override fun initViews() {
        super.initViews()
        vb.abc.setOnRightTextClickListener {
            TipDialog.with(this)
                .message(getString(R.string.are_you_sure_you_want_to_delete_them_all))
                .onYes { vm.remove(null) }.show()
        }

//        vb.srl.setRefreshListener {
//            vm.refresh()
//        }
        vb.rv.layoutManager = LinearLayoutManager(this)
        adapter = ReadingRecordAdapter().apply {
            addOnItemChildClickListener(R.id.rl_top) { adapter, _, pos ->
                val item = adapter.getItem(pos)
                UrlOpenUtils.with(item.link).title(item.title).open(this@ReadingRecordActivity)
            }
            addOnItemChildClickListener(R.id.tv_copy) { adapter, _, pos ->
                val item = adapter.getItem(pos)
                CopyUtils.copyText(item.link)
                ToastMaker.showShort(getString(R.string.copied))
            }
            addOnItemChildClickListener(R.id.tv_open) { adapter, _, pos ->
                val item = adapter.getItem(pos)
                if (TextUtils.isEmpty(item.link)) {
                    ToastMaker.showShort(getString(R.string.the_link_is_empty))
                } else {
                    IntentUtils.openBrowser(this@ReadingRecordActivity, item.link)
                }
            }
            addOnItemChildClickListener(R.id.tv_delete) { adapter, _, pos ->
                val item = adapter.getItem(pos)
                vm.remove(item.link)
            }
            
        }
        adapter.loadMoreHelper = LoadMoreHelper.Builder(adapter).onLoadMore {
            vm.loadMore()
        }.onFailRetry {
            vm.loadMore()
        }.attachTo(vb.rv)
        vb.msv.setEmptyAndErrorClick {
            vb.msv.toLoading()
            vm.refresh()
        }
    }
    
    override fun loadData() {
        super.loadData()
        vb.msv.toLoading()
        vm.refresh()
    }
    
    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.readingRecordUiState.collectIn(scope) {
            it.onSuccess { (data, _) ->
                data!!
                if (vm.isRefreshing) {
//                    vb.srl.refreshCompleted(true)
                    adapter.submitList(data)
                    if (data.isEmpty()) {
                        vb.msv.toEmpty(true)
                    } else {
                        vb.msv.toContent()
                    }
                } else {
                    adapter.addAll(data)
                    adapter.loadMoreHelper?.loadFinish(vm.isOver)
                }
            }.onError { (msg, _) ->
                if (vm.isRefreshing) {
//                    vb.srl.refreshCompleted(false)
                    if (adapter.itemCount == 0) vb.msv.toError()
                } else {
                    adapter.loadMoreHelper?.loadError(msg ?: "加载失败")
                }
            }
        }
        vm.removeEvent.collectIn(scope) {
            it.onSuccess { (data, tag) ->
                val isRemoveAll = data.isNullOrBlank()
                if (isRemoveAll) {
                    adapter.submitList(emptyList())
                    vb.msv.toEmpty(true)
                } else {
                    val newList = adapter.items.filterNot { item -> item.link == data }
                    adapter.submitList(newList)
                    if (newList.isEmpty()) vb.msv.toEmpty(true)
                }
            }.onFailure {
                ToastMaker.showShort(getString(R.string.deletion_failed))
            }
        }
    }
    
}