package per.goweii.wanandroid.feature.home.activity

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.ImageView
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import androidx.core.view.isInvisible
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.util.EdgeToEdgeUtils
import per.goweii.wanandroid.core.util.EditTextUtils
import per.goweii.wanandroid.core.util.InputMethodUtils
import per.goweii.wanandroid.databinding.ActivitySearchBinding
import per.goweii.wanandroid.feature.home.fragment.SearchHistoryFragment
import per.goweii.wanandroid.feature.home.fragment.SearchResultFragment
import per.goweii.wanandroid.feature.home.viewmodel.SearchCommand
import per.goweii.wanandroid.feature.home.viewmodel.SearchViewModel
import per.goweii.wanandroid.core.config.SettingUtils

/**
 * 文章搜索容器页（Kotlin + MVVM + OnBackPressedDispatcher，完整保留原版搜索顶栏与历史/结果切换交互）。
 */
class SearchActivity :
    BaseBindingActivity<ActivitySearchBinding>(ActivitySearchBinding::inflate) {

    private val searchViewModel by viewModels<SearchViewModel> {
        viewModelFactory {
            SearchViewModel(
                searchRepository = appContainer.searchRepository,
                maxHistoryCountProvider = { SettingUtils.getInstance().searchHistoryMaxCount },
            )
        }
    }

    private lateinit var searchHistoryFragment: SearchHistoryFragment
    private lateinit var searchResultFragment: SearchResultFragment
    private lateinit var etSearch: EditText
    private lateinit var aivClear: ImageView

    private var updatingInputInternally: Boolean = false
    private var showingResultInUi: Boolean = false

    override fun applyInsets() {
        EdgeToEdgeUtils.applyContentInsets(binding.root, includeIme = true)
    }

    override fun initView(savedInstanceState: Bundle?) {
        val aivBack = binding.ab.aivBack
        val aivSearch = binding.ab.aivSearch
        aivClear = binding.ab.aivClear
        etSearch = binding.ab.etSearch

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
            InputMethodUtils.hide(etSearch)
            etSearch.clearFocus()
        }

        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                val key = s?.toString().orEmpty()
                aivClear.isInvisible = key.isEmpty()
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
                    InputMethodUtils.hide(etSearch)
                    etSearch.clearFocus()
                    if (etSearch.text.toString() != command.keyword) {
                        updatingInputInternally = true
                        try {
                            EditTextUtils.setTextWithSelection(etSearch, command.keyword)
                        } finally {
                            updatingInputInternally = false
                        }
                    }
                    aivClear.visibility = View.VISIBLE
                }

                SearchCommand.ClearResult -> Unit
            }
        }
    }

    private fun triggerSearch(rawKey: String) {
        InputMethodUtils.hide(etSearch)
        etSearch.clearFocus()
        searchViewModel.submitSearch(rawKey)
    }

    private fun renderPageVisibility(showResult: Boolean) {
        if (showingResultInUi == showResult) return
        showingResultInUi = showResult
        val tx = supportFragmentManager.beginTransaction()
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
