package per.goweii.wanandroid.feature.home.activity

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.ImageView
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import androidx.core.view.isInvisible
import per.goweii.wanandroid.R
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.config.SettingStore
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.core.ext.hideSoftInput
import per.goweii.wanandroid.core.ext.setTextWithSelection
import per.goweii.wanandroid.core.util.EdgeToEdgeUtils
import per.goweii.wanandroid.databinding.ActivitySearchBinding
import per.goweii.wanandroid.feature.home.fragment.SearchHistoryFragment
import per.goweii.wanandroid.feature.home.fragment.SearchResultFragment
import per.goweii.wanandroid.feature.home.viewmodel.SearchCommand
import per.goweii.wanandroid.feature.home.viewmodel.SearchViewModel
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import per.goweii.wanandroid.ui.motion.MotionFraction
import per.goweii.wanandroid.ui.motion.UiMotion

/**
 * 文章搜索容器页（M3 视觉重构版：全胶囊 SearchBar + 热门/历史流式标签 + 共享 M3 文章结果页）。
 */
class SearchActivity :
    BaseBindingActivity<ActivitySearchBinding>(ActivitySearchBinding::inflate) {
    
    private val searchViewModel by viewModels<SearchViewModel> {
        viewModelFactory {
            SearchViewModel(
                searchRepository = appContainer.searchRepository,
                maxHistoryCountProvider = { SettingStore.getInstance().searchHistoryMaxCount },
            )
        }
    }
    
    private lateinit var searchHistoryFragment: SearchHistoryFragment
    private lateinit var searchResultFragment: SearchResultFragment
    private lateinit var etSearch: EditText
    private lateinit var aivClear: ImageView
    
    private val motion by lazy { UiMotion(this) }
    private val clearProgress by lazy {
        MotionFraction(motion, 0f) { p ->
            aivClear.isInvisible = p == 0f
            aivClear.alpha = 0.8f * p
        }
    }
    
    private var updatingInputInternally: Boolean = false
    private var showingResultInUi: Boolean = false
    
    override fun applyInsets() {
        EdgeToEdgeUtils.applyContentInsets(binding.root, includeIme = true)
    }
    
    override fun initView(savedInstanceState: Bundle?) {
        val aivBack = binding.aivBack
        val aivSearch = binding.aivSearch
        aivClear = binding.aivClear
        etSearch = binding.etSearch
        
        aivBack.setOnClickListener {
            if (searchViewModel.uiState.value.isShowingResult) {
                searchViewModel.showHistory()
            } else {
                finish()
            }
        }
        aivSearch.setOnClickListener {
            triggerSearch(etSearch.text.toString())
        }
        aivClear.setOnClickListener {
            etSearch.setText("")
            etSearch.hideSoftInput()
            etSearch.clearFocus()
        }
        
        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) =
                Unit
            
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                val key = s?.toString().orEmpty()
                aivClear.isEnabled = key.isNotEmpty()
                clearProgress.moveTo(if (key.isEmpty()) 0f else 1f, animate = etSearch.isLaidOut)
                if (!updatingInputInternally && key.isEmpty()) {
                    searchViewModel.clearQuery()
                }
            }
        })
        etSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                triggerSearch(etSearch.text.toString())
                true
            } else {
                false
            }
        }
        
        val fm = supportFragmentManager
        val tx = fm.beginTransaction()
        searchHistoryFragment = (fm.findFragmentByTag(TAG_HISTORY) as? SearchHistoryFragment)
            ?: SearchHistoryFragment.create().also { tx.add(R.id.fl, it, TAG_HISTORY) }
        searchResultFragment = (fm.findFragmentByTag(TAG_RESULT) as? SearchResultFragment)
            ?: SearchResultFragment.create().also { tx.add(R.id.fl, it, TAG_RESULT) }
        if (searchViewModel.uiState.value.isShowingResult) {
            showingResultInUi = true
            tx.hide(searchHistoryFragment).show(searchResultFragment)
        } else {
            showingResultInUi = false
            tx.show(searchHistoryFragment).hide(searchResultFragment)
        }
        tx.commit()
        
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (searchViewModel.uiState.value.isShowingResult) {
                    searchViewModel.showHistory()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }
    
    override fun observeState() {
        collectWhenStarted(searchViewModel.uiState) { state ->
            renderPageVisibility(state.isShowingResult)
        }
        collectWhenStarted(searchViewModel.commands) { command ->
            when (command) {
                is SearchCommand.ExecuteSearch -> {
                    etSearch.hideSoftInput()
                    etSearch.clearFocus()
                    if (etSearch.text.toString() != command.keyword) {
                        updatingInputInternally = true
                        try {
                            etSearch.setTextWithSelection(command.keyword)
                        } finally {
                            updatingInputInternally = false
                        }
                    }
                }
                
                SearchCommand.ClearResult -> Unit
            }
        }
    }
    
    override fun onStop() {
        clearProgress.finish()
        super.onStop()
    }
    
    private fun triggerSearch(rawKey: String) {
        etSearch.hideSoftInput()
        etSearch.clearFocus()
        searchViewModel.submitSearch(rawKey)
    }
    
    private fun renderPageVisibility(showResult: Boolean) {
        if (showingResultInUi == showResult) return
        showingResultInUi = showResult
        val tx = supportFragmentManager.beginTransaction()
        if (motion.enabled && binding.fl.isLaidOut) {
            tx.setCustomAnimations(R.animator.content_in, R.animator.content_out)
        }
        if (showResult) {
            tx.hide(searchHistoryFragment).show(searchResultFragment)
        } else {
            tx.hide(searchResultFragment).show(searchHistoryFragment)
        }
        tx.commitAllowingStateLoss()
    }
    
    companion object {
        private const val TAG_HISTORY = "SearchHistoryFragment"
        private const val TAG_RESULT = "SearchResultFragment"
        
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, SearchActivity::class.java))
        }
    }
}
