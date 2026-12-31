package per.goweii.wanandroid.feature.home.fragment

import android.os.Bundle
import androidx.core.view.isVisible
import androidx.fragment.app.activityViewModels
import com.google.android.flexbox.FlexboxLayoutManager
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.databinding.FragmentSearchHistoryBinding
import per.goweii.wanandroid.feature.home.adapter.HotKeyAdapter
import per.goweii.wanandroid.feature.home.adapter.SearchHistoryAdapter
import per.goweii.wanandroid.feature.home.viewmodel.SearchViewModel
import per.goweii.wanandroid.ui.base.BaseBindingFragment
import per.goweii.wanandroid.ui.dialog.TipDialog
import per.goweii.wanandroid.ui.util.ScrollTopHelper

/**
 * 搜索热词与历史记录 Fragment（M3 流式标签 + 前两条暖色高亮 + 长按删除模式动效）。
 */
class SearchHistoryFragment :
    BaseBindingFragment<FragmentSearchHistoryBinding>(FragmentSearchHistoryBinding::inflate) {
    
    private val searchViewModel by activityViewModels<SearchViewModel>()
    
    private var lastHistoryTop: String? = null
    
    override fun initView(savedInstanceState: Bundle?) {
        binding.tvClean.setOnClickListener {
            TipDialog.with(requireContext())
                .message(R.string.make_sure_you_want_to_clear_your_search_history)
                .onYes {
                    searchViewModel.clearAllHistory()
                }
                .show()
        }
        binding.tvDown.setOnClickListener {
            searchViewModel.setRemoveMode(false)
        }
        
        binding.rvHot.isNestedScrollingEnabled = false
        binding.rvHot.layoutManager = FlexboxLayoutManager(requireContext())
        binding.rvHot.adapter = HotKeyAdapter { hotKey ->
            searchViewModel.submitSearch(hotKey.name)
        }
        
        binding.rvHistory.layoutManager = FlexboxLayoutManager(requireContext())
        binding.rvHistory.adapter = SearchHistoryAdapter(
            onItemClick = { key -> searchViewModel.submitSearch(key) },
            onItemLongClick = { searchViewModel.toggleRemoveMode() },
            onRemoveClick = { key -> searchViewModel.removeHistoryItem(key) },
        )
    }
    
    override fun observeState() {
        val hotAdapter = binding.rvHot.adapter as HotKeyAdapter
        val historyAdapter = binding.rvHistory.adapter as SearchHistoryAdapter
        
        collectWhenStarted(searchViewModel.uiState) { state ->
            hotAdapter.submitList(state.hotKeys)
            
            val newTop = state.history.firstOrNull()
            val shouldScrollTop =
                newTop != null && lastHistoryTop != null && newTop != lastHistoryTop
            lastHistoryTop = newTop
            historyAdapter.submitList(state.history) {
                if (shouldScrollTop && view != null) {
                    ScrollTopHelper.smoothScrollTop(binding.rvHistory)
                }
            }
            historyAdapter.updateRemoveMode(state.isRemoveMode)
            
            binding.llHistory.isVisible = state.history.isNotEmpty()
            binding.tvDown.isVisible = state.isRemoveMode
            binding.tvClean.isVisible = !state.isRemoveMode
        }
    }
    
    override fun loadData() {
        searchViewModel.loadHotKeysIfNeeded()
    }
    
    override fun onDestroyView() {
        binding.rvHot.adapter = null
        binding.rvHistory.adapter = null
        super.onDestroyView()
    }
    
    companion object {
        @JvmStatic
        fun create(): SearchHistoryFragment = SearchHistoryFragment()
    }
}
