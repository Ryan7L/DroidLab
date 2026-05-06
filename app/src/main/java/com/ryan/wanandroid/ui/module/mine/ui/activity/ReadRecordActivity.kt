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
import com.ryan.wanandroid.ui.module.mine.vm.ReadRecordViewModel
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.ryan.wanandroid.utils.ext.toEmpty
import com.ryan.wanandroid.widget.BravhLoadMoreView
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
    private lateinit var mAdapter: ReadRecordAdapter
    
    private var offset = 0
    private val perPageCount = 20
    private var loading = false

    override val isRegisterEventBus: Boolean
        get() = true
    
    override fun initViews() {
        // 清空所有记录
        vb.abc.setOnRightTextClickListener {
            TipDialog.with(this)
                .message(getString(R.string.are_you_sure_you_want_to_delete_them_all))
                .onYes { vm.removeAll() }.show()
        }
        
        // 下拉刷新
        mSmartRefreshUtils = SmartRefreshUtils.with(vb.srl).apply {
            pureScrollMode()
            setRefreshListener { vm.refresh() }
        }
        
        vb.rv.layoutManager = LinearLayoutManager(this)
        
        mAdapter = ReadRecordAdapter().apply {
            setLoadMoreView(BravhLoadMoreView())
            setEnableLoadMore(true)
            setOnLoadMoreListener({ vm.loadMore() }, vb.rv)
            setOnItemChildClickListener { _, view, position ->
                closeAll(null)
                val item = getItem(position) ?: return@setOnItemChildClickListener
                when (view.id) {
                    R.id.rl_top -> {
                        UrlOpenUtils.with(item.link).title(item.title).open(this@ReadRecordActivity)
                    }
                    
                    R.id.tv_copy -> {
                        CopyUtils.copyText(item.link)
                        ToastMaker.showShort(getString(R.string.copied))
                    }
                    
                    R.id.tv_open -> {
                        if (TextUtils.isEmpty(item.link)) {
                            ToastMaker.showShort(getString(R.string.the_link_is_empty))
                        } else {
                            IntentUtils.openBrowser(this@ReadRecordActivity, item.link)
                        }
                    }
                    
                    R.id.tv_delete -> vm.remove(item.link)
                }
            }
        }
        
        vb.rv.adapter = mAdapter
        
        MultiStateUtils.setEmptyAndErrorClick(vb.msv) {
            MultiStateUtils.toLoading(vb.msv)
            vm.refresh()
        }
    }
    
    override fun loadData() {
        // Room Flow 在 ViewModel 创建时已开始监听，无需主动拉取
        MultiStateUtils.toLoading(vb.msv)
    }
    
    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.readRecordUiState.collectIn(scope) {
            it.onSuccess { data ->
                getReadRecordListSuccess(data.data)
            }.onError {
                getReadRecordListFailed()
            }
        }
        // 单条删除结果（成功时列表由 Flow 自动刷新，只处理失败提示）
        vm.removeEvent.collectIn(scope) { result ->
            result.onFailure {
                ToastMaker.showShort(getString(R.string.deletion_failed))
            }
        }
        
        // 清空结果（成功时列表由 Flow 自动刷新，只处理失败提示）
        vm.removeAllEvent.collectIn(scope) { result ->
            result.onFailure {
                ToastMaker.showShort(getString(R.string.deletion_failed))
            }
        }
    }
    
    private fun getReadRecordListSuccess(list: List<ReadingRecordEntity>?) {
        
        mSmartRefreshUtils.success()
        if (list == null) {
            vb.msv.toEmpty(true)
            return
        }
        if (offset == 0) {
            mAdapter.setNewData(list)
            if (list.isEmpty()) {
                MultiStateUtils.toEmpty(vb.msv, true)
            } else {
                MultiStateUtils.toContent(vb.msv)
            }
        } else {
            mAdapter.addData(list)
            mAdapter.loadMoreComplete()
        }
        offset = mAdapter.data.size
        if (list.size < perPageCount) {
            mAdapter.loadMoreEnd()
        }
        loading = false
    }
    
    private fun getReadRecordListFailed() {
        mSmartRefreshUtils.fail()
        if (offset == 0) {
            MultiStateUtils.toError(vb.msv)
        } else {
            mAdapter.loadMoreFail()
        }
        loading = false
    }
}