package com.ryan.wanandroid.feature.mine.ui.fragment

import android.text.TextUtils
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.viewpager.widget.ViewPager
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.ext.collectIn
import com.ryan.wanandroid.common.ext.copy
import com.ryan.wanandroid.common.ext.openBrowser
import com.ryan.wanandroid.common.ext.viewBinding
import com.ryan.wanandroid.common.toast.ToastMaker
import com.ryan.wanandroid.common.utils.MultiStateUtils
import com.ryan.wanandroid.common.utils.ScrollTop
import com.ryan.wanandroid.common.utils.SmartRefreshUtils
import com.ryan.wanandroid.common.utils.UrlOpenUtils
import com.ryan.wanandroid.common.utils.listener.SimpleListener
import com.ryan.wanandroid.common.utils.smoothScrollTop
import com.ryan.wanandroid.common.widget.BravhLoadMoreView
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmFragment
import com.ryan.wanandroid.databinding.FragmentCollectionLinkBinding
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.feature.mine.adapter.CollectionLinkAdapter
import com.ryan.wanandroid.feature.mine.dialog.EditCollectLinkDialog
import com.ryan.wanandroid.feature.mine.vm.CollectionViewModel
import com.ryan.wanandroid.model.CollectionLinkBean
import kotlinx.coroutines.CoroutineScope
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

/**
 * TODO:数据调用有问题
 */
class CollectionLinkFragment : BaseMvvmFragment(), ScrollTop {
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
                        UrlOpenUtils.with(item.link).favoriteId(item.id).title(item.name)
                            .favorite(true).open(context)
                    }
                    
                    R.id.copyBtn -> {
                        item.link.copy()
                        ToastMaker.showShort(getString(R.string.copied))
                    }
                    
                    R.id.tv_open -> {
                        if (TextUtils.isEmpty(item.link)) {
                            ToastMaker.showShort(getString(R.string.the_link_is_empty))
                        } else {
                            context?.openBrowser(item.link)
                        }
                    }
                    
                    R.id.tv_edit -> {
                        EditCollectLinkDialog.show(
                            context, item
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
                getCollectLinkListFailed(e.message ?: getString(R.string.unknown_error))
            }
        }
        
    }
    
    private fun getCollectLinkListSuccess(data: List<CollectionLinkBean>) {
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
            vb.rv.smoothScrollTop()
        }
    }
}