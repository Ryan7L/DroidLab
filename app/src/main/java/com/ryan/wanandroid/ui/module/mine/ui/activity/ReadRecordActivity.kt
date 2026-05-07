package com.ryan.wanandroid.ui.module.mine.ui.activity

import android.content.Context
import android.content.Intent
import android.text.TextUtils
import androidx.activity.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.ryan.droidlab.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.droidlab.core.base.mvvm.vm.onError
import com.ryan.droidlab.core.base.mvvm.vm.onSuccess
import com.ryan.droidlab.core.utils.SmartRefreshUtils
import com.ryan.droidlab.core.utils.ext.collectIn
import com.ryan.droidlab.core.utils.ext.viewBinding
import com.ryan.droidlab.ui.dialog.TipDialog
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.droidlab.utils.CopyUtils
import com.ryan.droidlab.utils.IntentUtils
import com.ryan.wanandroid.R
import com.ryan.wanandroid.databinding.ActivityReadRecordBinding
import com.ryan.wanandroid.model.entity.ReadingRecordEntity
import com.ryan.wanandroid.ui.adapter.ReadRecordAdapter
import com.ryan.wanandroid.ui.adapter.ReadingRecordAdapter
import com.ryan.wanandroid.ui.module.mine.vm.ReadRecordViewModel
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.ryan.wanandroid.utils.ext.toContent
import com.ryan.wanandroid.utils.ext.toEmpty
import com.ryan.wanandroid.widget.loadmore.LoadMoreHelper
import kotlinx.coroutines.CoroutineScope

/**
 * 浏览记录页面
 */
class ReadRecordActivity : BaseMvvmActivity() {
    
    override val vb: ActivityReadRecordBinding by viewBinding(ActivityReadRecordBinding::inflate)
    override val vm: ReadRecordViewModel by viewModels {
        ReadRecordViewModel.Factory
    }
    
    companion object {
        fun start(context: Context) {
            context.startActivity(Intent(context, ReadRecordActivity::class.java))
        }
    }
    
    private lateinit var mSmartRefreshUtils: SmartRefreshUtils
    private lateinit var adapter: ReadingRecordAdapter
    private lateinit var loadMoreHelper: LoadMoreHelper
    
    override fun initViews() {
        vb.abc.setOnRightTextClickListener {
            TipDialog.with(this)
                .message(getString(R.string.are_you_sure_you_want_to_delete_them_all))
                .onYes { vm.removeAll() }.show()
        }
        
        mSmartRefreshUtils = SmartRefreshUtils.with(vb.srl).apply {
            pureScrollMode()
            setRefreshListener { vm.refresh() }
        }
        
        vb.rv.layoutManager = LinearLayoutManager(this)
        adapter = ReadingRecordAdapter().apply {
            addOnItemChildClickListener(R.id.rl_top) { adapter, _, pos ->
                val item = adapter.getItem(pos)
                UrlOpenUtils.with(item.link).title(item.title).open(this@ReadRecordActivity)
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
                    IntentUtils.openBrowser(this@ReadRecordActivity, item.link)
                }
            }
            addOnItemChildClickListener(R.id.tv_delete) { adapter, _, pos ->
                val item = adapter.getItem(pos)
                vm.remove(item.link)
            }
        }
        vb.rv.adapter = adapter
        
        loadMoreHelper = LoadMoreHelper.Builder(adapter)
            .onLoadMore { vm.loadMore() }
            .onFailRetry { vm.loadMore() }
            .attachTo(vb.rv)
        
        MultiStateUtils.setEmptyAndErrorClick(vb.msv) {
            MultiStateUtils.toLoading(vb.msv)
            vm.refresh()
        }
    }
    
    override fun loadData() {
        MultiStateUtils.toLoading(vb.msv)
    }
    
    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        
        vm.readRecordUiState.collectIn(scope) {
            it.onSuccess { data ->
                onListSuccess(data.data!!)
            }.onError {
                onListFailed()
            }
        }
        
        vm.removeEvent.collectIn(scope) { result ->
            result.onFailure {
                ToastMaker.showShort(getString(R.string.deletion_failed))
            }
        }
        
        vm.removeAllEvent.collectIn(scope) { result ->
            result.onFailure {
                ToastMaker.showShort(getString(R.string.deletion_failed))
            }
        }
    }
    
    private fun onListSuccess(list: List<ReadingRecordEntity>) {
        val isOver = list.size < vm.currentLoadCount.value
        if (vm.isRefreshing) {
            mSmartRefreshUtils.success()
            adapter.submitList(list)
            if (list.isEmpty()) {
                vb.msv.toEmpty(true)
            } else {
                vb.msv.toContent()
            }
        } else {
            adapter.submitList(list)
            loadMoreHelper.loadFinish(isOver)
        }
    }
    
    private fun onListFailed() {
        if (vm.isRefreshing) {
            mSmartRefreshUtils.fail()
            if (adapter.itemCount == 0) {
                MultiStateUtils.toError(vb.msv)
            }
        } else {
            loadMoreHelper.loadError("")
        }
    }
}