package com.ryan.wanandroid.module.mine.fragment

import android.text.TextUtils
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.viewpager.widget.ViewPager
import com.chad.library.adapter.base.BaseQuickAdapter
import com.ryan.droidlab.core.base.BaseFragment
import com.ryan.droidlab.core.utils.SmartRefreshUtils
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.droidlab.utils.CopyUtils
import com.ryan.droidlab.utils.IntentUtils
import com.ryan.droidlab.utils.listener.SimpleCallback
import com.ryan.droidlab.utils.listener.SimpleListener
import com.ryan.wanandroid.R
import com.ryan.wanandroid.databinding.FragmentCollectionLinkBinding
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.module.main.model.CollectionLinkBean
import com.ryan.wanandroid.module.mine.adapter.CollectionLinkAdapter
import com.ryan.wanandroid.module.mine.dialog.EditCollectLinkDialog
import com.ryan.wanandroid.module.mine.presenter.CollectionLinkPresenter
import com.ryan.wanandroid.module.mine.view.CollectionLinkView
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.RvScrollTopUtils
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.ryan.wanandroid.widget.BravhLoadMoreView
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode
import java.util.Collections

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
class CollectionLinkFragment :
    BaseFragment<CollectionLinkPresenter, FragmentCollectionLinkBinding>(),
    RvScrollTopUtils.ScrollTop,
    CollectionLinkView {

    companion object {
        fun create() = CollectionLinkFragment()
    }

    private lateinit var mSmartRefreshUtils: SmartRefreshUtils
    private lateinit var mAdapter: CollectionLinkAdapter

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onCollectionEvent(event: CollectionEvent) {
        if (isDetached) return
        if (event.isCollect) {
            presenter.getCollectLinkList(true)
        } else {
            presenter.updateCollectLinkList()
            if (event.collectId != -1) {
                val list = mAdapter.data
                val index = list.indexOfFirst { it.id == event.collectId }
                if (index >= 0) mAdapter.remove(index)
            }
        }
    }

    override fun isRegisterEventBus() = true

    override fun initViewBinding(inflater: LayoutInflater, container: ViewGroup?) =
        FragmentCollectionLinkBinding.inflate(inflater, container, false)

    override fun initPresenter() = CollectionLinkPresenter()

    override fun initView() {
        mSmartRefreshUtils = SmartRefreshUtils.with(binding.srl).apply {
            pureScrollMode()
            setRefreshListener(object : SmartRefreshUtils.RefreshListener {
                override fun onRefresh() {
                    presenter.getCollectLinkList(true)
                }
            })
        }

        binding.rv.layoutManager = LinearLayoutManager(context)

        mAdapter = CollectionLinkAdapter().apply {
            setLoadMoreView(BravhLoadMoreView())
            setOnItemChildClickListener { _, view, position ->
                closeAll(null)
                val item = getItem(position) ?: return@setOnItemChildClickListener
                when (view.id) {
                    R.id.rl_top -> {
                        UrlOpenUtils.with(item.link)
                            .collectId(item.id)
                            .title(item.name)
                            .collected(true)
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
                    R.id.tv_edit -> {
                        EditCollectLinkDialog.show(context, item, object : SimpleCallback<CollectionLinkBean> {
                            override fun onResult(data: CollectionLinkBean) {
                                presenter.updateCollectLink(data)
                            }
                        })
                    }
                    R.id.tv_delete -> {
                        presenter.uncollectLink(item)
                    }
                }
            }
        }

        binding.rv.adapter = mAdapter

        MultiStateUtils.setEmptyAndErrorClick(binding.msv, object : SimpleListener {
            override fun onResult() {
                MultiStateUtils.toLoading(binding.msv)
                presenter.getCollectLinkList(true)
            }
        })

        rootView?.parent?.let { parent ->
            if (parent is ViewPager) {
                parent.addOnPageChangeListener(object : ViewPager.OnPageChangeListener {
                    override fun onPageScrolled(i: Int, v: Float, i1: Int) {}
                    override fun onPageSelected(i: Int) {}
                    override fun onPageScrollStateChanged(i: Int) {
                        if (i != ViewPager.SCROLL_STATE_IDLE) {
                            mAdapter.closeAll(null)
                        }
                    }
                })
            }
        }
    }

    override fun loadData() {
        MultiStateUtils.toLoading(binding.msv)
        presenter.getCollectLinkListCache()
    }

    override fun onVisible(isFirstVisible: Boolean) {
        super.onVisible(isFirstVisible)
        if (isFirstVisible) {
            presenter.getCollectLinkList(true)
        }
    }

    override fun getCollectLinkListSuccess(code: Int, data: List<CollectionLinkBean>) {
        val copyList = if (data != null) ArrayList(data) else ArrayList(0)
        Collections.reverse(copyList)
        mAdapter.setNewData(copyList)
        mSmartRefreshUtils.success()
        if (copyList.isEmpty()) {
            MultiStateUtils.toEmpty(binding.msv)
        } else {
            MultiStateUtils.toContent(binding.msv)
        }
    }

    override fun getCollectLinkListFailed(code: Int, msg: String) {
        ToastMaker.showShort(msg)
        mSmartRefreshUtils.fail()
        MultiStateUtils.toError(binding.msv)
    }

    override fun updateCollectLinkSuccess(code: Int, data: CollectionLinkBean) {
        val list = mAdapter.data
        val index = list.indexOfFirst { it.id == data.id }
        if (index >= 0) {
            list[index].apply {
                setName(data.name)
                setLink(data.link)
            }
            mAdapter.notifyItemChanged(index)
        }
    }

    override fun scrollTop() {
        if (isAdded && !isDetached) {
            RvScrollTopUtils.smoothScrollTop(binding.rv)
        }
    }
}