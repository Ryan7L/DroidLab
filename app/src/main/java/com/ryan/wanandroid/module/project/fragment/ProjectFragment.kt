package com.ryan.wanandroid.module.project.fragment

import android.view.LayoutInflater
import android.view.ViewGroup
import com.ryan.droidlab.core.adapter.MultiFragmentPagerAdapter
import com.ryan.droidlab.core.base.BaseFragment
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.Config
import com.ryan.wanandroid.databinding.FragmentProjectBinding
import com.ryan.wanandroid.event.ScrollTopEvent
import com.ryan.wanandroid.module.main.model.ChapterBean
import com.ryan.wanandroid.module.project.presenter.ProjectPresenter
import com.ryan.wanandroid.module.project.view.ProjectView
import com.ryan.wanandroid.utils.MagicIndicatorUtils
import com.ryan.wanandroid.utils.RvScrollTopUtils
import net.lucode.hackware.magicindicator.MagicIndicator
import net.lucode.hackware.magicindicator.buildins.commonnavigator.CommonNavigator

class ProjectFragment :
    BaseFragment<ProjectPresenter, FragmentProjectBinding>(),
    RvScrollTopUtils.ScrollTop,
    ProjectView {

    private lateinit var adapter: MultiFragmentPagerAdapter<ChapterBean, ProjectArticleFragment>
    private lateinit var commonNavigator: CommonNavigator

    private var lastClickTime = 0L
    private var lastClickPos = 0

    companion object {
        @JvmStatic
        fun create() = ProjectFragment()
    }

    override fun initViewBinding(
        inflater: LayoutInflater,
        container: ViewGroup?
    ): FragmentProjectBinding {
        return FragmentProjectBinding.inflate(inflater, container, false)
    }

    override fun initPresenter(): ProjectPresenter {
        return ProjectPresenter()
    }

    override fun initView() {
        adapter = MultiFragmentPagerAdapter(
            childFragmentManager,
            object : MultiFragmentPagerAdapter.FragmentCreator<ChapterBean, ProjectArticleFragment> {

                override fun create(data: ChapterBean?, pos: Int): ProjectArticleFragment {
                    return ProjectArticleFragment.create(data, pos)
                }

                override fun getTitle(data: ChapterBean): String {
                    return data.name
                }
            })

        binding.vp.adapter = adapter

        commonNavigator = MagicIndicatorUtils.commonNavigator(
            binding.ab.getView<MagicIndicator>(R.id.mi),
            binding.vp,
            adapter
        ) {
            notifyScrollTop(it)
        }
    }

    override fun loadData() {
        presenter.getProjectChapters()
    }

    override fun onVisible(isFirstVisible: Boolean) {
        super.onVisible(isFirstVisible)
    }

    override fun scrollTop() {
        if (isAdded && !isDetached) {
            ScrollTopEvent(
                ProjectArticleFragment::class.java,
                binding.vp.currentItem
            ).post()
        }
    }

    private fun notifyScrollTop(pos: Int) {
        val currClickTime = System.currentTimeMillis()
        if (lastClickPos == pos &&
            currClickTime - lastClickTime <= Config.SCROLL_TOP_DOUBLE_CLICK_DELAY
        ) {
            ScrollTopEvent(
                ProjectArticleFragment::class.java,
                binding.vp.currentItem
            ).post()
        }
        lastClickPos = pos
        lastClickTime = currClickTime
    }

    override fun getProjectChaptersSuccess(code: Int, data: List<ChapterBean>?) {
        adapter.dataList = data ?: emptyList()
        commonNavigator.notifyDataSetChanged()
    }

    override fun getProjectChaptersFailed(code: Int, msg: String?) {
        ToastMaker.showShort(msg)
    }
}