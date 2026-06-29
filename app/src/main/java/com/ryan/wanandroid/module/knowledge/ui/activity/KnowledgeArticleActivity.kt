package com.ryan.wanandroid.module.knowledge.ui.activity

import android.content.Context
import android.content.Intent
import android.text.TextUtils
import androidx.activity.viewModels
import androidx.core.net.toUri
import com.ryan.wanandroid.core.adapter.MultiFragmentPagerAdapter
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.wanandroid.core.utils.ext.collectIn
import com.ryan.wanandroid.core.utils.ext.viewBinding
import com.ryan.wanandroid.utils.listener.SimpleCallback
import com.ryan.wanandroid.common.Config
import com.ryan.wanandroid.databinding.ActivityKnowledgeArticleBinding
import com.ryan.wanandroid.event.ScrollTopEvent
import com.ryan.wanandroid.module.knowledge.ui.fragment.KnowledgeArticleFragment
import com.ryan.wanandroid.module.knowledge.vm.KnowledgeViewModel
import com.ryan.wanandroid.module.main.model.ArticleBean
import com.ryan.wanandroid.module.main.model.ChapterBean
import com.ryan.wanandroid.utils.MagicIndicatorUtils
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.devdroid.common.core.router.Router
import kotlinx.coroutines.CoroutineScope
import net.lucode.hackware.magicindicator.buildins.commonnavigator.CommonNavigator

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
class KnowledgeArticleActivity : BaseMvvmActivity() {
    override val vb: ActivityKnowledgeArticleBinding by viewBinding(ActivityKnowledgeArticleBinding::inflate)
    override val vm: KnowledgeViewModel by viewModels()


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


    override fun initViews() {
        vb.abc.titleTextView.setOnClickListener {
            notifyScrollTop(vb.vp.currentItem)
        }
        mAdapter = MultiFragmentPagerAdapter(
            supportFragmentManager,
            object :
                MultiFragmentPagerAdapter.FragmentCreator<ChapterBean, KnowledgeArticleFragment> {
                override fun create(data: ChapterBean, pos: Int) =
                    KnowledgeArticleFragment.Companion.create(data, pos)

                override fun getTitle(data: ChapterBean) = data.name
            })
        vb.vp.adapter = mAdapter
        MagicIndicatorUtils.commonNavigator(vb.mi, vb.vp, mAdapter, object : SimpleCallback<Int> {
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
            MultiStateUtils.Companion.toLoading(vb.msv)
            mSuperChapterId = intent.getIntExtra("superChapterId", -1)
            mChapterId = intent.getIntExtra("chapterId", -1)
            if (mSuperChapterId <= 0 && mChapterId <= 0) {
                MultiStateUtils.Companion.toError(vb.msv)
            } else {
                val superChapterName = intent.getStringExtra("superChapterName")
                vb.abc.titleTextView.text = superChapterName
                vm.getKnowledgeListCacheAndNet()
            }
        }
    }

    private fun notifyScrollTop(pos: Int) {
        val currClickTime = System.currentTimeMillis()
        if (lastClickPos == pos && currClickTime - lastClickTime <= Config.SCROLL_TOP_DOUBLE_CLICK_DELAY) {
            ScrollTopEvent(KnowledgeArticleFragment::class.java, vb.vp.currentItem).post()
        }
        lastClickPos = pos
        lastClickTime = currClickTime
    }

    private fun initVP(bean: ChapterBean, currPos: Int) {
        MultiStateUtils.Companion.toContent(vb.msv)
        vb.abc.titleTextView.text = bean.name
        mAdapter.setDataList(bean.children)
        vb.mi.navigator?.let {
            (it as? CommonNavigator)?.adapter?.notifyDataSetChanged()
        }
        vb.vp.currentItem = currPos
    }

    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.knowledgeState.collectIn(scope) {
            it?.onSuccess { data ->
                getKnowledgeListSuccess(data)
            }?.onFailure {
                getKnowledgeListFail()
            }
        }
    }

    private fun getKnowledgeListSuccess(data: List<ChapterBean>) {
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
            MultiStateUtils.Companion.toError(vb.msv)
        }
    }

    private fun getKnowledgeListFail() {
        MultiStateUtils.Companion.toError(vb.msv)
    }
}