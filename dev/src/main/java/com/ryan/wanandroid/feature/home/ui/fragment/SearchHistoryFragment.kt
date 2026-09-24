package com.ryan.wanandroid.feature.home.ui.fragment

import android.view.View
import android.view.animation.Animation
import android.view.animation.ScaleAnimation
import android.widget.ImageView
import androidx.fragment.app.activityViewModels
import com.chad.library.adapter.base.BaseQuickAdapter
import com.chad.library.adapter.base.BaseViewHolder
import com.google.android.flexbox.FlexboxLayoutManager
import com.ryan.wanandroid.common.ext.collectIn
import com.ryan.wanandroid.common.ext.viewBinding
import com.ryan.wanandroid.common.utils.smoothScrollTop
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.dialog.TipDialog
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmFragment
import com.ryan.wanandroid.databinding.FragmentSearchHistoryBinding
import com.ryan.wanandroid.model.HotKeyBean
import com.ryan.wanandroid.feature.home.ui.activity.SearchActivity
import com.ryan.wanandroid.feature.home.vm.SearchViewModel
import com.ryan.wanandroid.common.utils.SettingUtils
import kotlinx.coroutines.CoroutineScope

/**
 * @author CuiZhen
 * @date 2019/5/11
 * GitHub: https://github.com/goweii
 */
class SearchHistoryFragment : BaseMvvmFragment() {
    override val vb: FragmentSearchHistoryBinding by viewBinding(FragmentSearchHistoryBinding::inflate)
    
    override val vm: SearchViewModel by activityViewModels()
    
    companion object {
        fun create() = SearchHistoryFragment()
    }
    
    private lateinit var mHotAdapter: BaseQuickAdapter<HotKeyBean, BaseViewHolder>
    private lateinit var mHistoryAdapter: BaseQuickAdapter<String, BaseViewHolder>
    
    private var mRemoveMode = false
    private var mRemoveModeChanging = false
    
    
    override fun initViews() {
        vb.tvClean.setOnClickListener(this)
        vb.tvDown.setOnClickListener(this)
        
        vb.rvHot.setNestedScrollingEnabled(false)
        vb.rvHot.setHasFixedSize(true)
        vb.rvHot.layoutManager = FlexboxLayoutManager(context)
        
        mHotAdapter =
            object : BaseQuickAdapter<HotKeyBean, BaseViewHolder>(R.layout.rv_item_search_hot) {
                override fun convert(helper: BaseViewHolder, item: HotKeyBean) {
                    helper.setText(R.id.tv_key, item.name)
                }
            }
        mHotAdapter.setOnItemClickListener { _, _, position ->
            val item = mHotAdapter.getItem(position) ?: return@setOnItemClickListener
            search(item.name)
        }
        vb.rvHot.adapter = mHotAdapter
        
        vb.rvHistory.layoutManager = FlexboxLayoutManager(context)
        
        mHistoryAdapter =
            object : BaseQuickAdapter<String, BaseViewHolder>(R.layout.rv_item_search_history) {
                override fun convert(helper: BaseViewHolder, item: String) {
                    helper.setText(R.id.tv_key, item)
                    helper.addOnClickListener(R.id.iv_remove)
                    val ivRemove = helper.getView<ImageView>(R.id.iv_remove)
                    if (!mRemoveModeChanging) {
                        helper.setVisible(R.id.iv_remove, mRemoveMode)
                    } else {
                        if (mRemoveMode) {
                            val scaleAnimation = ScaleAnimation(
                                0f,
                                1f,
                                0f,
                                1f,
                                Animation.RELATIVE_TO_SELF,
                                0.5f,
                                Animation.RELATIVE_TO_SELF,
                                0.5f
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
                                1f,
                                0f,
                                1f,
                                0f,
                                Animation.RELATIVE_TO_SELF,
                                0.5f,
                                Animation.RELATIVE_TO_SELF,
                                0.5f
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
            vm.saveHistory(mHistoryAdapter.data)
        }
        
        vb.rvHistory.adapter = mHistoryAdapter
    }
    
    override fun loadData() {
        vm.getHotKeyList()
        val data = vm.getHistory()
        if (data.isNotEmpty()) {
            mHistoryAdapter.setNewData(data)
        }
        
        changeHistoryVisible()
    }
    
    private fun changeHistoryVisible() {
        vb.llHistory.visibility = if (mHistoryAdapter.data.isEmpty()) {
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
            vb.tvDown.visibility = View.VISIBLE
            vb.tvClean.visibility = View.GONE
        } else {
            vb.tvDown.visibility = View.GONE
            vb.tvClean.visibility = View.VISIBLE
        }
    }
    
    private fun search(key: String) {
        (activity as? SearchActivity)?.search(key)
    }
    
    override fun onSingleClick(v: View?) {
        super.onSingleClick(v)
        when (v?.id) {
            R.id.tv_clean -> {
                TipDialog.with(context)
                    .message(R.string.make_sure_you_want_to_clear_your_search_history).onYes {
                        mHistoryAdapter.setNewData(null)
                        changeHistoryVisible()
                        vm.saveHistory(null)
                    }.show()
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
        vb.rvHistory.smoothScrollTop()
        vm.saveHistory(mHistoryAdapter.data)
        changeHistoryVisible()
    }
    
    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        
        vm.hotkeyState.collectIn(scope) {
            it?.onSuccess { data ->
                getHotKeyListSuccess(data)
            }?.onFailure { e ->
                getHotKeyListFail(e.message ?: getString(R.string.unknown_error))
            }
        }
    }
    
    private fun getHotKeyListSuccess(data: List<HotKeyBean>) {
        mHotAdapter.setNewData(data)
    }
    
    private fun getHotKeyListFail(msg: String) {}
}