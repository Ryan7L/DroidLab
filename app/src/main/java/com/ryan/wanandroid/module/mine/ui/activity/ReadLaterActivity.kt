package com.ryan.wanandroid.module.mine.ui.activity

import android.content.Context
import android.content.Intent
import android.text.TextUtils
import androidx.activity.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.chad.library.adapter.base.BaseQuickAdapter
import com.ryan.devdroid.common.ext.collectIn
import com.ryan.devdroid.common.ext.copy
import com.ryan.devdroid.common.ext.openBrowser
import com.ryan.devdroid.common.ext.viewBinding
import com.ryan.devdroid.common.widget.BravhLoadMoreView
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.dialog.TipDialog
import com.ryan.wanandroid.common.toast.ToastMaker
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.wanandroid.core.utils.SmartRefreshUtils
import com.ryan.wanandroid.databinding.ActivityReadLaterBinding
import com.ryan.wanandroid.db.model.ReadLaterModel
import com.ryan.wanandroid.event.ReadLaterEvent
import com.ryan.wanandroid.module.mine.adapter.ReadLaterAdapter
import com.ryan.wanandroid.module.mine.vm.ReadLaterViewModel
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.ryan.wanandroid.utils.listener.SimpleCallback
import com.ryan.wanandroid.utils.listener.SimpleListener
import kotlinx.coroutines.CoroutineScope
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
class ReadLaterActivity : BaseMvvmActivity() {
    override val vb: ActivityReadLaterBinding by viewBinding(ActivityReadLaterBinding::inflate)
    override val vm: ReadLaterViewModel by viewModels()
    
    
    companion object {
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, ReadLaterActivity::class.java))
        }
    }
    
    private lateinit var mSmartRefreshUtils: SmartRefreshUtils
    private lateinit var mAdapter: ReadLaterAdapter
    
    private var offset = 0
    private val perPageCount = 20
    
    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onReadLaterEvent(event: ReadLaterEvent) {
        if (isDestroyed) return
        offset = 0
        vm.getList(0, perPageCount)
    }
    
    
    override val isRegisterEventBus: Boolean
        get() = true
    
    override fun initViews() {
        vb.abc.setOnRightTextClickListener {
            TipDialog.with(this).message(R.string.are_you_sure_you_want_to_delete_them_all)
                .onYes(object : SimpleCallback<Void> {
                    override fun onResult(data: Void?) {
                        vm.removeAll()
                    }
                }).show()
        }
        
        mSmartRefreshUtils = SmartRefreshUtils.with(vb.srl).apply {
            pureScrollMode()
            setRefreshListener(object : SmartRefreshUtils.RefreshListener {
                override fun onRefresh() {
                    offset = 0
                    getPageList()
                }
            })
        }
        
        vb.rv.layoutManager = LinearLayoutManager(this)
        
        mAdapter = ReadLaterAdapter().apply {
            setLoadMoreView(BravhLoadMoreView())
            setEnableLoadMore(false)
            setOnLoadMoreListener(BaseQuickAdapter.RequestLoadMoreListener {
                getPageList()
            }, vb.rv)
            setOnItemChildClickListener { _, view, position ->
                closeAll(null)
                val item = getItem(position) ?: return@setOnItemChildClickListener
                when (view.id) {
                    R.id.rl_top -> {
                        UrlOpenUtils.Companion.with(item.link).title(item.title)
                            .open(this@ReadLaterActivity)
                    }
                    
                    R.id.tv_copy -> {
                        item.link.copy()
                        ToastMaker.showShort(getString(R.string.copied))
                    }
                    
                    R.id.tv_open -> {
                        if (TextUtils.isEmpty(item.link)) {
                            ToastMaker.showShort(getString(R.string.the_link_is_empty))
                        } else {
                            this@ReadLaterActivity.openBrowser(item.link)
                        }
                    }
                    
                    R.id.tv_delete -> {
                        vm.remove(item.link)
                    }
                }
            }
        }
        
        vb.rv.adapter = mAdapter
        
        MultiStateUtils.Companion.setEmptyAndErrorClick(vb.msv, object : SimpleListener {
            override fun onResult() {
                MultiStateUtils.Companion.toLoading(vb.msv)
                offset = 0
                getPageList()
            }
        })
    }
    
    override fun loadData() {
        MultiStateUtils.Companion.toLoading(vb.msv)
        offset = 0
        getPageList()
    }
    
    fun getPageList() {
        vm.getList(offset, perPageCount)
    }
    
    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.readLaterListState.collectIn(scope) {
            it?.onSuccess { data ->
                getReadLaterListSuccess(data)
            }?.onFailure {
                getReadLaterListFailed()
            }
        }
        vm.removeReadLaterState.collectIn(scope) {
            it.onSuccess {
                removeReadLaterSuccess(it)
            }.onFailure {
                removeReadLaterFailed()
                
            }
        }
        vm.removeAllReadLaterState.collectIn(scope) {
            it.onSuccess {
                removeAllReadLaterSuccess()
            }.onFailure {
                removeAllReadLaterFailed()
            }
        }
    }
    
    private fun getReadLaterListSuccess(list: List<ReadLaterModel>) {
        mSmartRefreshUtils.success()
        if (offset == 0) {
            mAdapter.setNewData(list)
            if (list.isEmpty()) {
                MultiStateUtils.Companion.toEmpty(vb.msv, true)
            } else {
                MultiStateUtils.Companion.toContent(vb.msv)
            }
        } else {
            mAdapter.addData(list)
            mAdapter.loadMoreComplete()
        }
        offset = mAdapter.data.size
        if (list.size < perPageCount) {
            mAdapter.loadMoreEnd()
        }
    }
    
    private fun getReadLaterListFailed() {
        mSmartRefreshUtils.fail()
        if (offset == 0) {
            MultiStateUtils.Companion.toError(vb.msv)
        } else {
            mAdapter.loadMoreFail()
        }
    }
    
    private fun removeReadLaterSuccess(link: String) {
        val list = mAdapter.data
        val index = list.indexOfFirst { TextUtils.equals(it.link, link) }
        if (index >= 0) mAdapter.remove(index)
        offset = mAdapter.data.size
        if (mAdapter.data.isEmpty()) {
            MultiStateUtils.Companion.toEmpty(vb.msv, true)
        }
    }
    
    private fun removeReadLaterFailed() {
        ToastMaker.showShort(getString(R.string.deletion_failed))
    }
    
    private fun removeAllReadLaterSuccess() {
        mAdapter.setNewData(null)
        offset = mAdapter.data.size
        MultiStateUtils.Companion.toEmpty(vb.msv, true)
    }
    
    private fun removeAllReadLaterFailed() {
        ToastMaker.showShort(getString(R.string.deletion_failed))
    }
}