package com.ryan.wanandroid.feature.trending.ui

import androidx.fragment.app.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.recyclerview.widget.LinearLayoutManager
import com.ryan.wanandroid.common.ext.collectIn
import com.ryan.wanandroid.common.ext.onRefreshFailed
import com.ryan.wanandroid.common.ext.onRefreshSuccess
import com.ryan.wanandroid.common.ext.setErrorAndEmptyClickListener
import com.ryan.wanandroid.common.ext.setRefreshListener
import com.ryan.wanandroid.common.ext.toContent
import com.ryan.wanandroid.common.ext.toEmpty
import com.ryan.wanandroid.common.ext.toError
import com.ryan.wanandroid.common.ext.toLoading
import com.ryan.wanandroid.common.ext.viewBinding
import com.ryan.wanandroid.common.utils.smoothScrollTop
import com.ryan.wanandroid.data.repository.TrendingRepository
import com.ryan.wanandroid.domain.model.WebModel
import com.ryan.wanandroid.feature.trending.adapter.TrendingAdapter
import com.ryan.wanandroid.feature.trending.vm.TrendingUiState
import com.ryan.wanandroid.feature.trending.vm.TrendingViewModel
import com.ryan.wanandroid.config.Config
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmFragment
import com.ryan.wanandroid.databinding.FragmentTrendingBinding
import com.ryan.wanandroid.feature.main.ui.activity.ArticleActivity
import kotlinx.coroutines.CoroutineScope

class TrendingFragment : BaseMvvmFragment() {
    override val vb: FragmentTrendingBinding by viewBinding(FragmentTrendingBinding::inflate)
    override val vm: TrendingViewModel by viewModels {
        viewModelFactory {
            initializer {
                TrendingViewModel(TrendingRepository())
            }
        }
    }
    private var adapter: TrendingAdapter? = null
    
    private var lastClickTime: Long = -1L
    
    override fun initViews() {
        super.initViews()
        vb.actionBar.titleTextView.setOnClickListener {
            val curClickTime = System.currentTimeMillis()
            if (curClickTime - lastClickTime <= Config.SCROLL_TOP_DOUBLE_CLICK_DELAY) {
                vb.rv.smoothScrollTop()
            }
        }
        vb.refreshLayout.setRefreshListener {
            vm.getTrending()
        }
        adapter = TrendingAdapter().apply {
            setOnItemClickListener { adapter, view, i ->
                val data = adapter.getItem(i)
                ArticleActivity.start(requireActivity(), WebModel(url = data.url, title = data.title))
            }
        }
        vb.rv.layoutManager = LinearLayoutManager(requireContext())
        vb.rv.adapter = adapter
        vb.msv.setErrorAndEmptyClickListener {
            vb.msv.toLoading()
            vm.getTrending()
        }
        
    }
    
    override fun loadData() {
        super.loadData()
        vb.msv.toLoading()
        vm.getTrending()
    }
    
    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.trendingState.collectIn(scope) { state ->
            when (state) {
                // 初始占位态：还没有发起过请求，不需要动 MultiStateView 或 adapter，
                // 通常这个状态会在 Fragment/Activity 创建时紧接着触发一次 getTrending()，
                // 不需要在这里额外处理什么（如果需要显示 loading 骨架图，可以在这里切 loading 态）
                is TrendingUiState.Idle -> Unit
                
                is TrendingUiState.Success -> {
                    adapter?.submitList(state.data)
                    if (state.data.isEmpty()) {
                        vb.msv.toEmpty()
                    } else {
                        vb.msv.toContent()
                    }
                    vb.refreshLayout.onRefreshSuccess()
                }
                
                is TrendingUiState.Failure -> {
                    // lastData 由 ViewModel 在失败时一并带出，
                    // 不再需要靠 adapter?.items.isNullOrEmpty() 去猜"之前有没有内容"，
                    // 状态本身就自带了这个信息，UI 只需要照着展示即可
                    if (state.lastData.isNullOrEmpty()) {
                        vb.msv.toError()
                    }
                    // lastData 非空时，保持当前内容展示不变，只提示这次刷新失败
                    vb.refreshLayout.onRefreshFailed()
                }
            }
        }
    }
}