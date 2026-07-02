package com.ryan.wanandroid.module.mine.ui.activity

import android.content.Context
import android.content.Intent
import android.text.TextUtils
import androidx.activity.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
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
import com.ryan.wanandroid.databinding.ActivityReadRecordBinding
import com.ryan.wanandroid.db.model.ReadRecordModel
import com.ryan.wanandroid.event.ReadRecordAddedEvent
import com.ryan.wanandroid.event.ReadRecordUpdateEvent
import com.ryan.wanandroid.module.mine.adapter.ReadRecordAdapter
import com.ryan.wanandroid.module.mine.vm.ReadRecordViewModel
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.UrlOpenUtils
import kotlinx.coroutines.CoroutineScope
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
class ReadRecordActivity : BaseMvvmActivity() {
    
    override val vb: ActivityReadRecordBinding by viewBinding(ActivityReadRecordBinding::inflate)
    override val vm: ReadRecordViewModel by viewModels()
    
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
    
    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onReadRecordAddedEvent(event: ReadRecordAddedEvent) {
        if (isDestroyed) return
        if (offset == 0 && loading) return
        offset = 0
        vm.getList(offset, perPageCount)
    }
    
    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onReadRecordUpdateEvent(event: ReadRecordUpdateEvent) {
        if (isDestroyed) return
        if (offset == 0 && loading) return
        val data = mAdapter.data
        for (i in data.indices) {
            val oldModel = data[i]
            if (TextUtils.equals(oldModel.link, event.link)) {
                data.removeAt(i)
                data.add(
                    i, ReadRecordModel(
                        oldModel.link,
                        if (!TextUtils.isEmpty(event.title)) event.title else oldModel.title,
                        oldModel.time,
                        event.time ?: oldModel.lastTime,
                        event.percent ?: oldModel.percent
                    )
                )
                mAdapter.notifyItemChanged(i)
                return
            }
        }
    }
    
    override val isRegisterEventBus: Boolean
        get() = true
    
    override fun initViews() {
        vb.abc.setOnRightTextClickListener {
            TipDialog.with(this)
                .message(getString(R.string.are_you_sure_you_want_to_delete_them_all))
                .onYes { vm.removeAll() }.show()
        }
        
        mSmartRefreshUtils = SmartRefreshUtils.with(vb.srl).apply {
            pureScrollMode()
            setRefreshListener {
                offset = 0
                getPageList()
            }
        }
        
        vb.rv.layoutManager = LinearLayoutManager(this)
        
        mAdapter = ReadRecordAdapter().apply {
            setLoadMoreView(BravhLoadMoreView())
            setEnableLoadMore(false)
            setOnLoadMoreListener({
                getPageList()
            }, vb.rv)
            setOnItemChildClickListener { _, view, position ->
                closeAll(null)
                val item = getItem(position) ?: return@setOnItemChildClickListener
                when (view.id) {
                    R.id.rl_top -> {
                        UrlOpenUtils.Companion.with(item.link).title(item.title)
                            .open(this@ReadRecordActivity)
                    }
                    
                    R.id.tv_copy -> {
                        item.link.copy()
                        ToastMaker.showShort(getString(R.string.copied))
                    }
                    
                    R.id.tv_open -> {
                        if (TextUtils.isEmpty(item.link)) {
                            ToastMaker.showShort(getString(R.string.the_link_is_empty))
                        } else {
                            this@ReadRecordActivity.openBrowser(item.link)
                        }
                    }
                    
                    R.id.tv_delete -> {
                        vm.remove(item.link)
                    }
                }
            }
        }
        
        vb.rv.adapter = mAdapter
        
        MultiStateUtils.Companion.setEmptyAndErrorClick(vb.msv) {
            MultiStateUtils.Companion.toLoading(vb.msv)
            offset = 0
            getPageList()
        }
    }
    
    override fun loadData() {
        MultiStateUtils.Companion.toLoading(vb.msv)
        offset = 0
        getPageList()
    }
    
    fun getPageList() {
        loading = true
        vm.getList(offset, perPageCount)
    }
    
    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.readRecordListState.collectIn(scope) {
            it?.onSuccess { data ->
                getReadRecordListSuccess(data)
            }?.onFailure {
                getReadRecordListFailed()
            }
        }
        vm.removeReadRecordEvent.collectIn(scope) {
            it.onSuccess { link ->
                removeReadRecordSuccess(link)
            }.onFailure {
                removeReadRecordFailed()
            }
        }
        vm.removeAllEvent.collectIn(scope) {
            it.onSuccess {
                removeAllReadRecordSuccess()
            }.onFailure {
                removeAllReadRecordFailed()
            }
        }
    }
    
    private fun getReadRecordListSuccess(list: List<ReadRecordModel>) {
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
        loading = false
    }
    
    private fun getReadRecordListFailed() {
        mSmartRefreshUtils.fail()
        if (offset == 0) {
            MultiStateUtils.Companion.toError(vb.msv)
        } else {
            mAdapter.loadMoreFail()
        }
        loading = false
    }
    
    private fun removeReadRecordSuccess(link: String) {
        val list = mAdapter.data
        val index = list.indexOfFirst { TextUtils.equals(it.link, link) }
        if (index >= 0) mAdapter.remove(index)
        offset = mAdapter.data.size
        if (mAdapter.data.isEmpty()) {
            MultiStateUtils.Companion.toEmpty(vb.msv, true)
        }
    }
    
    private fun removeReadRecordFailed() {
        ToastMaker.showShort(getString(R.string.deletion_failed))
    }
    
    private fun removeAllReadRecordSuccess() {
        mAdapter.setNewData(null)
        offset = mAdapter.data.size
        MultiStateUtils.Companion.toEmpty(vb.msv, true)
    }
    
    private fun removeAllReadRecordFailed() {
        ToastMaker.showShort(getString(R.string.deletion_failed))
    }
}