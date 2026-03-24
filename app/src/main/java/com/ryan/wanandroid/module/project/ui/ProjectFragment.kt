package com.ryan.wanandroid.module.project.ui

import androidx.fragment.app.viewModels
import com.ryan.droidlab.core.adapter.MultiFragmentPagerAdapter
import com.ryan.droidlab.core.base.mvvm.ui.BaseMvvmFragment
import com.ryan.droidlab.core.utils.ext.collectIn
import com.ryan.droidlab.core.utils.ext.viewBinding
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.Config
import com.ryan.wanandroid.databinding.FragmentProjectBinding
import com.ryan.wanandroid.event.ScrollTopEvent
import com.ryan.wanandroid.module.main.model.ChapterBean
import com.ryan.wanandroid.module.project.vm.ProjectViewModel
import com.ryan.wanandroid.utils.MagicIndicatorUtils
import com.ryan.wanandroid.utils.RvScrollTopUtils
import kotlinx.coroutines.CoroutineScope
import net.lucode.hackware.magicindicator.MagicIndicator
import net.lucode.hackware.magicindicator.buildins.commonnavigator.CommonNavigator

class ProjectFragment : BaseMvvmFragment(), RvScrollTopUtils.ScrollTop {

    override val vb: FragmentProjectBinding by viewBinding(FragmentProjectBinding::inflate)

    override val vm: ProjectViewModel by viewModels()

    private lateinit var adapter: MultiFragmentPagerAdapter<ChapterBean, ProjectArticleFragment>
    private lateinit var commonNavigator: CommonNavigator

    private var lastClickTime = 0L
    private var lastClickPos = 0

    companion object {
        @JvmStatic
        fun create() = ProjectFragment()
    }


    override fun initViews() {
        adapter = MultiFragmentPagerAdapter(
            childFragmentManager,
            object :
                MultiFragmentPagerAdapter.FragmentCreator<ChapterBean, ProjectArticleFragment> {

                override fun create(data: ChapterBean?, pos: Int): ProjectArticleFragment {
                    return ProjectArticleFragment.create(data, pos)
                }

                override fun getTitle(data: ChapterBean): String {
                    return data.name
                }
            })

        vb.vp.adapter = adapter

        commonNavigator = MagicIndicatorUtils.commonNavigator(
            vb.ab.getView<MagicIndicator>(R.id.mi), vb.vp, adapter
        ) {
            notifyScrollTop(it)
        }
    }

    override fun loadData() {
        vm.getProjectChapters()
    }


    override fun scrollTop() {
        if (isAdded && !isDetached) {
            ScrollTopEvent(
                ProjectArticleFragment::class.java, vb.vp.currentItem
            ).post()
        }
    }

    private fun notifyScrollTop(pos: Int) {
        val currClickTime = System.currentTimeMillis()
        if (lastClickPos == pos && currClickTime - lastClickTime <= Config.SCROLL_TOP_DOUBLE_CLICK_DELAY) {
            ScrollTopEvent(
                ProjectArticleFragment::class.java, vb.vp.currentItem
            ).post()
        }
        lastClickPos = pos
        lastClickTime = currClickTime
    }

    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.projectState.collectIn(scope) {
            it?.onSuccess { data ->
                getProjectChaptersSuccess(data)
            }?.onFailure { e ->
                getProjectChaptersFailed(e.message ?: "未知错误")
            }
        }
    }

    private fun getProjectChaptersSuccess(data: List<ChapterBean>?) {
        adapter.dataList = data ?: emptyList()
        commonNavigator.notifyDataSetChanged()
    }

    private fun getProjectChaptersFailed(msg: String?) {
        ToastMaker.showShort(msg)
    }
}