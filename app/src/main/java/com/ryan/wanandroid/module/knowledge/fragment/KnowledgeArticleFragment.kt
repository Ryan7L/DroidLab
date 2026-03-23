package com.ryan.wanandroid.module.knowledge.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import com.chad.library.adapter.base.BaseQuickAdapter
import com.chad.library.adapter.base.BaseViewHolder
import com.ryan.droidlab.core.base.BaseFragment
import com.ryan.droidlab.core.utils.SmartRefreshUtils
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.droidlab.utils.listener.SimpleListener
import com.ryan.wanandroid.databinding.FragmentKnowledgeArticleBinding
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.event.LoginEvent
import com.ryan.wanandroid.event.ScrollTopEvent
import com.ryan.wanandroid.module.knowledge.presenter.KnowledgeArticlePresenter
import com.ryan.wanandroid.module.knowledge.view.KnowledgeArticleView
import com.ryan.wanandroid.module.main.adapter.ArticleAdapter
import com.ryan.wanandroid.module.main.model.ArticleBean
import com.ryan.wanandroid.module.main.model.ArticleListBean
import com.ryan.wanandroid.module.main.model.ChapterBean
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.RvScrollTopUtils
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.ryan.wanandroid.widget.CollectView
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
class KnowledgeArticleFragment : BaseFragment<KnowledgeArticlePresenter, FragmentKnowledgeArticleBinding>(), KnowledgeArticleView {

    companion object {
        private const val PAGE_START = 0

        fun create(chapterBean: ChapterBean, position: Int): KnowledgeArticleFragment {
            return KnowledgeArticleFragment().apply {
                arguments = Bundle(2).apply {
                    putSerializable("chapterBean", chapterBean)
                    putInt("position", position)
                }
            }
        }
    }

    private lateinit var mSmartRefreshUtils: SmartRefreshUtils
    private lateinit var mAdapter: ArticleAdapter

    private var mChapterBean: ChapterBean? = null
    private var mPosition = -1
    private var currPage = PAGE_START

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onCollectionEvent(event: CollectionEvent) {
        if (isDetached) return
        if (event.articleId == -1) return
        mAdapter.notifyCollectionEvent(event)
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onLoginEvent(event: LoginEvent) {
        if (isDetached) return
        if (event.isLogin) {
            currPage = PAGE_START
            getKnowledgeArticleList(true)
        } else {
            mAdapter.notifyAllUnCollect()
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onScrollTopEvent(event: ScrollTopEvent) {
        if (javaClass != event.clazz) return
        if (mPosition != event.position) return
        if (isAdded && !isDetached) {
            RvScrollTopUtils.smoothScrollTop(binding.rv)
        }
    }

    override fun isRegisterEventBus() = true

    override fun initViewBinding(inflater: LayoutInflater, container: ViewGroup?) =
        FragmentKnowledgeArticleBinding.inflate(inflater, container, false)

    override fun initPresenter() = KnowledgeArticlePresenter()

    override fun initView() {
        arguments?.let { args ->
            mChapterBean = args.getSerializable("chapterBean") as? ChapterBean
            mPosition = args.getInt("position", -1)
        }

        mSmartRefreshUtils = SmartRefreshUtils.with(binding.srl).apply {
            pureScrollMode()
            setRefreshListener(object : SmartRefreshUtils.RefreshListener {
                override fun onRefresh() {
                    currPage = PAGE_START
                    getKnowledgeArticleList(true)
                }
            })
        }

        binding.rv.layoutManager = LinearLayoutManager(context)

        mAdapter = ArticleAdapter().apply {
            setEnableLoadMore(false)
            setOnLoadMoreListener(BaseQuickAdapter.RequestLoadMoreListener {
                getKnowledgeArticleList(false)
            }, binding.rv)
            setOnItemClickListener { _, _, position ->
                val item = getArticleItem(position) ?: return@setOnItemClickListener
                UrlOpenUtils.with(item).open(context)
            }
            setOnItemChildViewClickListener(object : ArticleAdapter.OnItemChildViewClickListener {
                override fun onCollectClick(helper: BaseViewHolder, v: CollectView, position: Int) {
                    val item = getArticleItem(position) ?: return
                    if (v.isChecked) {
                        presenter.collect(item, v)
                    } else {
                        presenter.uncollect(item, v)
                    }
                }
            })
        }

        binding.rv.adapter = mAdapter

        MultiStateUtils.setEmptyAndErrorClick(binding.msv, object : SimpleListener {
            override fun onResult() {
                MultiStateUtils.toLoading(binding.msv)
                currPage = PAGE_START
                getKnowledgeArticleList(false)
            }
        })
    }

    override fun loadData() {
        if (mChapterBean != null) {
            MultiStateUtils.toLoading(binding.msv)
            presenter.getKnowledgeArticleListCache(mChapterBean!!.id, currPage)
        } else {
            MultiStateUtils.toError(binding.msv)
        }
    }

    override fun onVisible(isFirstVisible: Boolean) {
        super.onVisible(isFirstVisible)
        if (isFirstVisible) {
            currPage = PAGE_START
            getKnowledgeArticleList(false)
        }
    }

    fun getKnowledgeArticleList(refresh: Boolean) {
        mChapterBean?.let {
            presenter.getKnowledgeArticleList(it.id, currPage, true)
        }
    }

    override fun getKnowledgeArticleListSuccess(code: Int, data: ArticleListBean) {
        currPage = data.curPage + PAGE_START
        if (data.curPage == 1) {
            mAdapter.setArticleData(data.datas)
            mAdapter.setEnableLoadMore(true)
            if (data.datas.isNullOrEmpty()) {
                MultiStateUtils.toEmpty(binding.msv)
            } else {
                MultiStateUtils.toContent(binding.msv)
            }
        } else {
            mAdapter.addData(data.datas)
            mAdapter.loadMoreComplete()
        }
        if (data.isOver) mAdapter.loadMoreEnd()
        mSmartRefreshUtils.success()
    }

    override fun getKnowledgeArticleListFail(code: Int, msg: String) {
        ToastMaker.showShort(msg)
        mSmartRefreshUtils.fail()
        mAdapter.loadMoreFail()
        if (currPage == PAGE_START) MultiStateUtils.toError(binding.msv)
    }
}