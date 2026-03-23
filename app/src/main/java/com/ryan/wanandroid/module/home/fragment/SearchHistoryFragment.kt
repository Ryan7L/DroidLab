package com.ryan.wanandroid.module.home.fragment

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.Animation
import android.view.animation.ScaleAnimation
import android.widget.ImageView
import com.chad.library.adapter.base.BaseQuickAdapter
import com.chad.library.adapter.base.BaseViewHolder
import com.google.android.flexbox.FlexboxLayoutManager
import com.ryan.droidlab.core.base.BaseFragment
import com.ryan.droidlab.ui.dialog.TipDialog
import com.ryan.droidlab.utils.listener.SimpleCallback
import com.ryan.wanandroid.R
import com.ryan.wanandroid.databinding.FragmentSearchHistoryBinding
import com.ryan.wanandroid.module.home.activity.SearchActivity
import com.ryan.wanandroid.module.home.model.HotKeyBean
import com.ryan.wanandroid.module.home.presenter.SearchHistoryPresenter
import com.ryan.wanandroid.module.home.view.SearchHistoryView
import com.ryan.wanandroid.utils.RvScrollTopUtils
import com.ryan.wanandroid.utils.SettingUtils

/**
 * @author CuiZhen
 * @date 2019/5/11
 * GitHub: https://github.com/goweii
 */
class SearchHistoryFragment : BaseFragment<SearchHistoryPresenter, FragmentSearchHistoryBinding>(), SearchHistoryView {

    companion object {
        fun create() = SearchHistoryFragment()
    }

    private lateinit var mHotAdapter: BaseQuickAdapter<HotKeyBean, BaseViewHolder>
    private lateinit var mHistoryAdapter: BaseQuickAdapter<String, BaseViewHolder>

    private var mRemoveMode = false
    private var mRemoveModeChanging = false

    override fun initViewBinding(inflater: LayoutInflater, container: ViewGroup?) =
        FragmentSearchHistoryBinding.inflate(inflater, container, false)

    override fun initPresenter() = SearchHistoryPresenter()

    override fun initView() {
        binding.tvClean.setOnClickListener(this)
        binding.tvDown.setOnClickListener(this)

        binding.rvHot.setNestedScrollingEnabled(false)
        binding.rvHot.setHasFixedSize(true)
        binding.rvHot.layoutManager = FlexboxLayoutManager(context)

        mHotAdapter = object : BaseQuickAdapter<HotKeyBean, BaseViewHolder>(R.layout.rv_item_search_hot) {
            override fun convert(helper: BaseViewHolder, item: HotKeyBean) {
                helper.setText(R.id.tv_key, item.name)
            }
        }
        mHotAdapter.setOnItemClickListener { _, _, position ->
            val item = mHotAdapter.getItem(position) ?: return@setOnItemClickListener
            search(item.name)
        }
        binding.rvHot.adapter = mHotAdapter

        binding.rvHistory.layoutManager = FlexboxLayoutManager(context)

        mHistoryAdapter = object : BaseQuickAdapter<String, BaseViewHolder>(R.layout.rv_item_search_history) {
            override fun convert(helper: BaseViewHolder, item: String) {
                helper.setText(R.id.tv_key, item)
                helper.addOnClickListener(R.id.iv_remove)
                val ivRemove = helper.getView<ImageView>(R.id.iv_remove)
                if (!mRemoveModeChanging) {
                    helper.setVisible(R.id.iv_remove, mRemoveMode)
                } else {
                    if (mRemoveMode) {
                        val scaleAnimation = ScaleAnimation(
                            0f, 1f, 0f, 1f,
                            Animation.RELATIVE_TO_SELF, 0.5f,
                            Animation.RELATIVE_TO_SELF, 0.5f
                        ).apply {
                            duration = 300
                            setAnimationListener(object : Animation.AnimationListener {
                                override fun onAnimationStart(animation: Animation) {
                                    ivRemove.visibility = View.VISIBLE
                                }
                                override fun onAnimationEnd(animation: Animation) {
                                    mRemoveModeChanging = false
                                }
                                override fun onAnimationRepeat(animation: Animation) {}
                            })
                        }
                        ivRemove.startAnimation(scaleAnimation)
                    } else {
                        val scaleAnimation = ScaleAnimation(
                            1f, 0f, 1f, 0f,
                            Animation.RELATIVE_TO_SELF, 0.5f,
                            Animation.RELATIVE_TO_SELF, 0.5f
                        ).apply {
                            duration = 300
                            setAnimationListener(object : Animation.AnimationListener {
                                override fun onAnimationStart(animation: Animation) {}
                                override fun onAnimationEnd(animation: Animation) {
                                    mRemoveModeChanging = false
                                    ivRemove.visibility = View.INVISIBLE
                                }
                                override fun onAnimationRepeat(animation: Animation) {}
                            })
                        }
                        ivRemove.startAnimation(scaleAnimation)
                    }
                }
            }
        }

        mHistoryAdapter.setOnItemLongClickListener { _, _, _ ->
            changeRemoveMode(!mRemoveMode)
            true
        }
        mHistoryAdapter.setOnItemClickListener { _, _, position ->
            if (!mRemoveMode) {
                val key = mHistoryAdapter.getItem(position) ?: return@setOnItemClickListener
                search(key)
            }
        }
        mHistoryAdapter.setOnItemChildClickListener { _, _, position ->
            mHistoryAdapter.remove(position)
            presenter.saveHistory(mHistoryAdapter.data)
        }

        binding.rvHistory.adapter = mHistoryAdapter
    }

    override fun loadData() {
        presenter.getHotKeyList()
        mHistoryAdapter.setNewData(presenter.getHistory())
        changeHistoryVisible()
    }

    private fun changeHistoryVisible() {
        binding.llHistory.visibility = if (mHistoryAdapter.data.isEmpty()) {
            View.GONE
        } else {
            View.VISIBLE
        }
    }

    private fun changeRemoveMode(removeMode: Boolean) {
        if (mRemoveMode == removeMode) return
        mRemoveModeChanging = true
        mRemoveMode = removeMode
        mHistoryAdapter.notifyDataSetChanged()
        if (removeMode) {
            binding.tvDown.visibility = View.VISIBLE
            binding.tvClean.visibility = View.GONE
        } else {
            binding.tvDown.visibility = View.GONE
            binding.tvClean.visibility = View.VISIBLE
        }
    }

    private fun search(key: String) {
        (activity as? SearchActivity)?.search(key)
    }

    override fun onClick(v: View) {
        super.onClick(v)
    }

    override fun onClick2(v: View) {
        when (v.id) {
            R.id.tv_clean -> {
                TipDialog.with(context)
                    .message(R.string.make_sure_you_want_to_clear_your_search_history)
                    .onYes(object : SimpleCallback<Void> {
                        override fun onResult(data: Void?) {
                            mHistoryAdapter.setNewData(null)
                            changeHistoryVisible()
                            presenter.saveHistory(null)
                        }
                    })
                    .show()
            }
            R.id.tv_down -> changeRemoveMode(false)
        }
    }

    fun addHistory(key: String) {
        val datas = mHistoryAdapter.data
        val index = datas.indexOf(key)
        if (index == 0) return
        if (index > 0) mHistoryAdapter.remove(index)
        mHistoryAdapter.addData(0, key)
        val max = SettingUtils.getInstance().getSearchHistoryMaxCount()
        val list = mHistoryAdapter.data
        if (list.size > max) {
            mHistoryAdapter.remove(list.size - 1)
        }
        RvScrollTopUtils.smoothScrollTop(binding.rvHistory)
        presenter.saveHistory(mHistoryAdapter.data)
        changeHistoryVisible()
    }

    override fun getHotKeyListSuccess(code: Int, data: List<HotKeyBean>) {
        mHotAdapter.setNewData(data)
    }

    override fun getHotKeyListFail(code: Int, msg: String) {}
}