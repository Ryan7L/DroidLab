package com.ryan.wanandroid.ui.module.mine.ui.fragment

import android.text.TextUtils
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.viewpager.widget.ViewPager
import com.ryan.wanandroid.common.base.mvvm.ui.BaseMvvmFragment
import com.ryan.wanandroid.common.utils.SmartRefreshUtils
import com.ryan.wanandroid.common.utils.ext.collectIn
import com.ryan.wanandroid.common.utils.ext.viewBinding
import com.ryan.devdroid.common.ui.widget.ToastMaker
import com.ryan.wanandroid.R
import com.ryan.wanandroid.databinding.FragmentCollectionLinkBinding
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.model.model.CollectedLinkModel
import com.ryan.wanandroid.ui.adapter.CollectionLinkAdapter
import com.ryan.wanandroid.ui.dialog.EditCollectLinkDialog
import com.ryan.wanandroid.ui.module.mine.vm.CollectionViewModel
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.RvScrollTopUtils
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.ryan.wanandroid.utils.utils.CopyUtils
import com.ryan.wanandroid.utils.utils.IntentUtils
import com.ryan.wanandroid.utils.utils.listener.SimpleListener
import com.ryan.wanandroid.widget.BravhLoadMoreView
import kotlinx.coroutines.CoroutineScope
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

/**
 * TODO:数据调用有问题
 * 网址收藏界面
 */
class CollectionLinkFragment : BaseMvvmFragment(), RvScrollTopUtils.ScrollTop {
    override val vb: FragmentCollectionLinkBinding by viewBinding(FragmentCollectionLinkBinding::inflate)

    override val vm: CollectionViewModel by activityViewModels()


    companion object {
        fun create() = CollectionLinkFragment()
    }

    private lateinit var mSmartRefreshUtils: SmartRefreshUtils
    private lateinit var mAdapter: CollectionLinkAdapter

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onCollectionEvent(event: CollectionEvent) {
        if (isDetached) return
        if (event.isCollect) {
            vm.getCollectLinkList(true)
        } else {
            vm.updateCollectLinkList()
            if (event.collectId != -1) {
                val list = mAdapter.data
                val index = list.indexOfFirst { it.id == event.collectId }
                if (index >= 0) mAdapter.remove(index)
            }
        }
    }

    override val isRegisterEventBus: Boolean
        get() = true

    override fun initViews() {
        mSmartRefreshUtils = SmartRefreshUtils.with(vb.srl).apply {
            pureScrollMode()
            setRefreshListener { vm.getCollectLinkList(true) }
        }

        vb.rv.layoutManager = LinearLayoutManager(context)

        mAdapter = CollectionLinkAdapter().apply {
            setLoadMoreView(BravhLoadMoreView())
            setOnItemChildClickListener { _, view, position ->
                closeAll(null)
                val item = getItem(position) ?: return@setOnItemChildClickListener
                when (view.id) {
                    R.id.rl_top -> {
                        UrlOpenUtils.with(item.link).collectId(item.id).title(item.name)
                            .collected(true).open(context)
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
                        EditCollectLinkDialog.show(
                            context,
                            item
                        ) { data -> vm.updateCollectLink(data) }
                    }

                    R.id.tv_delete -> {
                        vm.uncollectLink(item)
                    }
                }
            }
        }

        vb.rv.adapter = mAdapter

        MultiStateUtils.setEmptyAndErrorClick(vb.msv, object : SimpleListener {
            override fun onResult() {
                MultiStateUtils.toLoading(vb.msv)
                vm.getCollectLinkList(true)
            }
        })

        vb.root.parent?.let { parent ->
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
        MultiStateUtils.toLoading(vb.msv)
        vm.getCollectLinkList(true)
    }


    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.getCollectLinkList(true)
        vm.linkState.collectIn(scope) {
            it?.onSuccess { data ->
                getCollectLinkListSuccess(data)
            }?.onFailure { e ->
                getCollectLinkListFailed(e.message ?: "未知错误")
            }
        }

    }

    private fun getCollectLinkListSuccess(data: List<CollectedLinkModel>) {
        val copyList = ArrayList(data)
        copyList.reverse()
        // setNewData 替换为 updateWithDiff
        mAdapter.updateWithDiff(copyList)
        mSmartRefreshUtils.success()
        if (copyList.isEmpty()) {
            MultiStateUtils.toEmpty(vb.msv)
        } else {
            MultiStateUtils.toContent(vb.msv)
        }
    }

    private fun getCollectLinkListFailed(msg: String) {
        ToastMaker.showShort(msg)
        mSmartRefreshUtils.fail()
        MultiStateUtils.toError(vb.msv)
    }


    override fun scrollTop() {
        if (isAdded && !isDetached) {
            RvScrollTopUtils.smoothScrollTop(vb.rv)
        }
    }
}