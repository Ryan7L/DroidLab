package com.ryan.wanandroid.module.knowledge.activity

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.TextUtils
import android.view.LayoutInflater
import android.view.View
import com.ryan.droidlab.core.adapter.MultiFragmentPagerAdapter
import com.ryan.droidlab.core.base.BaseActivity
import com.ryan.droidlab.utils.listener.SimpleCallback
import com.ryan.wanandroid.common.Config
import com.ryan.wanandroid.databinding.ActivityKnowledgeArticleBinding
import com.ryan.wanandroid.event.ScrollTopEvent
import com.ryan.wanandroid.module.knowledge.fragment.KnowledgeArticleFragment
import com.ryan.wanandroid.module.knowledge.presenter.KnowledgePresenter
import com.ryan.wanandroid.module.knowledge.view.KnowledgeView
import com.ryan.wanandroid.module.main.model.ArticleBean
import com.ryan.wanandroid.module.main.model.ChapterBean
import com.ryan.wanandroid.utils.MagicIndicatorUtils
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.router.Router
import androidx.core.net.toUri

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
class KnowledgeArticleActivity : BaseActivity<KnowledgePresenter, ActivityKnowledgeArticleBinding>(), KnowledgeView {

    companion object {
        @JvmStatic
        fun start(context: Context, chapterBean: ChapterBean, currPos: Int) {
            val intent = Intent(context, KnowledgeArticleActivity::class.java).apply {
                putExtra("chapterBean", chapterBean)
                putExtra("currPos", currPos)
            }
            context.startActivity(intent)
        }
        @JvmStatic
        fun start(context: Context, superChapterId: Int, superChapterName: String, chapterId: Int) {
            val intent = Intent(context, KnowledgeArticleActivity::class.java).apply {
                putExtra("superChapterName", superChapterName)
                putExtra("superChapterId", superChapterId)
                putExtra("chapterId", chapterId)
            }
            context.startActivity(intent)
        }
        @JvmStatic
        fun start(context: Context, tag: ArticleBean.TagsBean?) {
            if (tag == null) return
            val url = tag.url
            if (TextUtils.isEmpty(url)) return
            val uri = Router.createUrlByPath(url).toUri()
            try {
                var cid = uri.getQueryParameter("cid")
                if (TextUtils.isEmpty(cid)) {
                    val paths = uri.pathSegments
                    if (paths != null && paths.size >= 3) {
                        cid = paths[2]
                    }
                }
                var chapterId = 0
                if (cid != null) {
                    chapterId = cid.toInt()
                }
                if (chapterId > 0) {
                    start(context, 0, "", chapterId)
                }
            } catch (e: Exception) {
                // ignore
            }
        }
    }

    private var lastClickTime = 0L
    private var lastClickPos = 0
    private lateinit var mAdapter: MultiFragmentPagerAdapter<ChapterBean, KnowledgeArticleFragment>
    private var mSuperChapterId = 0
    private var mChapterId = 0

    override fun initViewBinding(inflater: LayoutInflater) =
        ActivityKnowledgeArticleBinding.inflate(inflater)

    override fun initPresenter() = KnowledgePresenter()

    override fun initView() {
        binding.abc.titleTextView.setOnClickListener {
            notifyScrollTop(binding.vp.currentItem)
        }
        mAdapter = MultiFragmentPagerAdapter(
            supportFragmentManager,
            object : MultiFragmentPagerAdapter.FragmentCreator<ChapterBean, KnowledgeArticleFragment> {
                override fun create(data: ChapterBean, pos: Int) =
                    KnowledgeArticleFragment.create(data, pos)

                override fun getTitle(data: ChapterBean) = data.name
            }
        )
        binding.vp.adapter = mAdapter
        MagicIndicatorUtils.commonNavigator(binding.mi, binding.vp, mAdapter, object : SimpleCallback<Int> {
            override fun onResult(data: Int) {
                notifyScrollTop(data)
            }
        })
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // ignore
    }

    override fun loadData() {
        val bean = intent.getSerializableExtra("chapterBean") as? ChapterBean
        val currPos = intent.getIntExtra("currPos", 0)
        if (bean != null) {
            initVP(bean, currPos)
        } else {
            MultiStateUtils.toLoading(binding.msv)
            mSuperChapterId = intent.getIntExtra("superChapterId", -1)
            mChapterId = intent.getIntExtra("chapterId", -1)
            if (mSuperChapterId <= 0 && mChapterId <= 0) {
                MultiStateUtils.toError(binding.msv)
            } else {
                val superChapterName = intent.getStringExtra("superChapterName")
                binding.abc.titleTextView.text = superChapterName
                presenter.getKnowledgeListCacheAndNet()
            }
        }
    }

    private fun notifyScrollTop(pos: Int) {
        val currClickTime = System.currentTimeMillis()
        if (lastClickPos == pos && currClickTime - lastClickTime <= Config.SCROLL_TOP_DOUBLE_CLICK_DELAY) {
            ScrollTopEvent(KnowledgeArticleFragment::class.java, binding.vp.currentItem).post()
        }
        lastClickPos = pos
        lastClickTime = currClickTime
    }

    private fun initVP(bean: ChapterBean, currPos: Int) {
        MultiStateUtils.toContent(binding.msv)
        binding.abc.titleTextView.text = bean.name
        mAdapter.setDataList(bean.children)
        binding.mi.navigator?.let {
            (it as? net.lucode.hackware.magicindicator.buildins.commonnavigator.CommonNavigator)
                ?.adapter?.notifyDataSetChanged()
        }
        binding.vp.currentItem = currPos
    }

    override fun getKnowledgeListSuccess(code: Int, data: List<ChapterBean>) {
        var superChapterBean: ChapterBean? = null
        for (bean in data) {
            if (bean.id == mSuperChapterId) {
                superChapterBean = bean
                break
            }
        }
        var currPos = 0
        if (superChapterBean == null) {
            outer@ for (scb in data) {
                val chapters = scb.children
                for (i in chapters.indices) {
                    if (chapters[i].id == mChapterId) {
                        superChapterBean = scb
                        currPos = i
                        break@outer
                    }
                }
            }
        } else {
            val chapters = superChapterBean.children
            for (i in chapters.indices) {
                if (chapters[i].id == mChapterId) {
                    currPos = i
                    break
                }
            }
        }
        if (superChapterBean != null) {
            initVP(superChapterBean, currPos)
        } else {
            MultiStateUtils.toError(binding.msv)
        }
    }

    override fun getKnowledgeListFail(code: Int, msg: String) {
        MultiStateUtils.toError(binding.msv)
    }
}