package com.ryan.wanandroid.module.mine.activity

import android.content.Context
import android.content.Intent
import android.text.TextUtils
import android.view.LayoutInflater
import androidx.recyclerview.widget.LinearLayoutManager
import com.chad.library.adapter.base.BaseQuickAdapter
import com.ryan.droidlab.core.base.BaseActivity
import com.ryan.droidlab.core.utils.SmartRefreshUtils
import com.ryan.droidlab.ui.dialog.TipDialog
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.droidlab.utils.CopyUtils
import com.ryan.droidlab.utils.IntentUtils
import com.ryan.droidlab.utils.listener.SimpleCallback
import com.ryan.droidlab.utils.listener.SimpleListener
import com.ryan.wanandroid.R
import com.ryan.wanandroid.databinding.ActivityReadRecordBinding
import com.ryan.wanandroid.db.model.ReadRecordModel
import com.ryan.wanandroid.event.ReadRecordAddedEvent
import com.ryan.wanandroid.event.ReadRecordUpdateEvent
import com.ryan.wanandroid.module.mine.adapter.ReadRecordAdapter
import com.ryan.wanandroid.module.mine.presenter.ReadRecordPresenter
import com.ryan.wanandroid.module.mine.view.ReadRecordView
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.ryan.wanandroid.widget.BravhLoadMoreView
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
class ReadRecordActivity : BaseActivity<ReadRecordPresenter, ActivityReadRecordBinding>(), ReadRecordView {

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
        presenter.getList(offset, perPageCount)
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
                data.add(i, ReadRecordModel(
                    oldModel.link,
                    if (!TextUtils.isEmpty(event.title)) event.title else oldModel.title,
                    oldModel.time,
                    event.time ?: oldModel.lastTime,
                    event.percent ?: oldModel.percent
                ))
                mAdapter.notifyItemChanged(i)
                return
            }
        }
    }

    override fun isRegisterEventBus() = true

    override fun initViewBinding(inflater: LayoutInflater) =
        ActivityReadRecordBinding.inflate(inflater)

    override fun initPresenter() = ReadRecordPresenter()

    override fun initView() {
        binding.abc.setOnRightTextClickListener {
            TipDialog.with(context)
                .message(getString(R.string.are_you_sure_you_want_to_delete_them_all))
                .onYes { presenter.removeAll() }
                .show()
        }

        mSmartRefreshUtils = SmartRefreshUtils.with(binding.srl).apply {
            pureScrollMode()
            setRefreshListener {
                offset = 0
                getPageList()
            }
        }

        binding.rv.layoutManager = LinearLayoutManager(context)

        mAdapter = ReadRecordAdapter().apply {
            setLoadMoreView(BravhLoadMoreView())
            setEnableLoadMore(false)
            setOnLoadMoreListener({
                getPageList()
            }, binding.rv)
            setOnItemChildClickListener { _, view, position ->
                closeAll(null)
                val item = getItem(position) ?: return@setOnItemChildClickListener
                when (view.id) {
                    R.id.rl_top -> {
                        UrlOpenUtils.with(item.link)
                            .title(item.title)
                            .open(context)
                    }
                    R.id.tv_copy -> {
                        CopyUtils.copyText(item.link)
                        ToastMaker.showShort(getString(R.string.copied))
                    }
                    R.id.tv_open -> {
                        if (TextUtils.isEmpty(item.link)) {
                            ToastMaker.showShort(getString(R.string.the_link_is_empty))
                        } else {
                            IntentUtils.openBrowser(context, item.link)
                        }
                    }
                    R.id.tv_delete -> {
                        presenter.remove(item.link)
                    }
                }
            }
        }

        binding.rv.adapter = mAdapter

        MultiStateUtils.setEmptyAndErrorClick(binding.msv) {
            MultiStateUtils.toLoading(binding.msv)
            offset = 0
            getPageList()
        }
    }

    override fun loadData() {
        MultiStateUtils.toLoading(binding.msv)
        offset = 0
        getPageList()
    }

    fun getPageList() {
        loading = true
        presenter.getList(offset, perPageCount)
    }

    override fun getReadRecordListSuccess(list: List<ReadRecordModel>) {
        mSmartRefreshUtils.success()
        if (offset == 0) {
            mAdapter.setNewData(list)
            if (list.isEmpty()) {
                MultiStateUtils.toEmpty(binding.msv, true)
            } else {
                MultiStateUtils.toContent(binding.msv)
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

    override fun getReadRecordListFailed() {
        mSmartRefreshUtils.fail()
        if (offset == 0) {
            MultiStateUtils.toError(binding.msv)
        } else {
            mAdapter.loadMoreFail()
        }
        loading = false
    }

    override fun removeReadRecordSuccess(link: String) {
        val list = mAdapter.data
        val index = list.indexOfFirst { TextUtils.equals(it.link, link) }
        if (index >= 0) mAdapter.remove(index)
        offset = mAdapter.data.size
        if (mAdapter.data.isEmpty()) {
            MultiStateUtils.toEmpty(binding.msv, true)
        }
    }

    override fun removeReadRecordFailed() {
        ToastMaker.showShort(getString(R.string.deletion_failed))
    }

    override fun removeAllReadRecordSuccess() {
        mAdapter.setNewData(null)
        offset = mAdapter.data.size
        MultiStateUtils.toEmpty(binding.msv, true)
    }

    override fun removeAllReadRecordFailed() {
        ToastMaker.showShort(getString(R.string.deletion_failed))
    }
}