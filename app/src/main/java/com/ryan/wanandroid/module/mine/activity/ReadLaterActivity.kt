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
import com.ryan.wanandroid.databinding.ActivityReadLaterBinding
import com.ryan.wanandroid.db.model.ReadLaterModel
import com.ryan.wanandroid.event.ReadLaterEvent
import com.ryan.wanandroid.module.mine.adapter.ReadLaterAdapter
import com.ryan.wanandroid.module.mine.presenter.ReadLaterPresenter
import com.ryan.wanandroid.module.mine.view.ReadLaterView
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
class ReadLaterActivity : BaseActivity<ReadLaterPresenter, ActivityReadLaterBinding>(), ReadLaterView {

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
        presenter.getList(0, perPageCount)
    }

    override fun isRegisterEventBus() = true

    override fun initViewBinding(inflater: LayoutInflater) =
        ActivityReadLaterBinding.inflate(inflater)

    override fun initPresenter() = ReadLaterPresenter()

    override fun initView() {
        binding.abc.setOnRightTextClickListener {
            TipDialog.with(context)
                .message(R.string.are_you_sure_you_want_to_delete_them_all)
                .onYes(object : SimpleCallback<Void> {
                    override fun onResult(data: Void?) {
                        presenter.removeAll()
                    }
                })
                .show()
        }

        mSmartRefreshUtils = SmartRefreshUtils.with(binding.srl).apply {
            pureScrollMode()
            setRefreshListener(object : SmartRefreshUtils.RefreshListener {
                override fun onRefresh() {
                    offset = 0
                    getPageList()
                }
            })
        }

        binding.rv.layoutManager = LinearLayoutManager(context)

        mAdapter = ReadLaterAdapter().apply {
            setLoadMoreView(BravhLoadMoreView())
            setEnableLoadMore(false)
            setOnLoadMoreListener(BaseQuickAdapter.RequestLoadMoreListener {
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

        MultiStateUtils.setEmptyAndErrorClick(binding.msv, object : SimpleListener {
            override fun onResult() {
                MultiStateUtils.toLoading(binding.msv)
                offset = 0
                getPageList()
            }
        })
    }

    override fun loadData() {
        MultiStateUtils.toLoading(binding.msv)
        offset = 0
        getPageList()
    }

    fun getPageList() {
        presenter.getList(offset, perPageCount)
    }

    override fun getReadLaterListSuccess(list: List<ReadLaterModel>) {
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
    }

    override fun getReadLaterListFailed() {
        mSmartRefreshUtils.fail()
        if (offset == 0) {
            MultiStateUtils.toError(binding.msv)
        } else {
            mAdapter.loadMoreFail()
        }
    }

    override fun removeReadLaterSuccess(link: String) {
        val list = mAdapter.data
        val index = list.indexOfFirst { TextUtils.equals(it.link, link) }
        if (index >= 0) mAdapter.remove(index)
        offset = mAdapter.data.size
        if (mAdapter.data.isEmpty()) {
            MultiStateUtils.toEmpty(binding.msv, true)
        }
    }

    override fun removeReadLaterFailed() {
        ToastMaker.showShort(getString(R.string.deletion_failed))
    }

    override fun removeAllReadLaterSuccess() {
        mAdapter.setNewData(null)
        offset = mAdapter.data.size
        MultiStateUtils.toEmpty(binding.msv, true)
    }

    override fun removeAllReadLaterFailed() {
        ToastMaker.showShort(getString(R.string.deletion_failed))
    }
}