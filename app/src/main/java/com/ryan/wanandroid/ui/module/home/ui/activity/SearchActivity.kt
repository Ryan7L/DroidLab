package com.ryan.wanandroid.ui.module.home.ui.activity

import android.content.Context
import android.content.Intent
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import com.ryan.wanandroid.common.base.mvvm.ui.BaseMvvmActivity
import com.ryan.wanandroid.common.utils.ext.viewBinding
import com.ryan.wanandroid.R
import com.ryan.wanandroid.databinding.ActivitySearchBinding
import com.ryan.wanandroid.ui.module.home.ui.fragment.SearchHistoryFragment
import com.ryan.wanandroid.ui.module.home.ui.fragment.SearchResultFragment
import com.ryan.wanandroid.ui.module.home.vm.SearchViewModel
import com.ryan.wanandroid.utils.utils.EditTextUtils
import com.ryan.wanandroid.utils.utils.InputMethodUtils
import per.goweii.actionbarex.common.ActionIconView

/**
 * 搜索界面，包含搜索历史和搜索结果两个子页面。
 *
 * ## 页面结构
 * - [SearchHistoryFragment]：默认展示，显示历史搜索记录
 * - [SearchResultFragment]：输入关键词并确认后展示，显示搜索结果
 *
 * ## 页面切换逻辑
 * - 输入框为空 → 展示历史页
 * - 触发搜索（键盘确认 / 点击搜索图标）→ 展示结果页
 * - 在结果页按返回键 → 回到历史页
 * - 在历史页按返回键 → 关闭 Activity
 */
class SearchActivity : BaseMvvmActivity() {
    
    override val vb: ActivitySearchBinding by viewBinding(ActivitySearchBinding::inflate)
    override val vm: SearchViewModel by viewModels()
    
    companion object {
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, SearchActivity::class.java))
        }
    }
    
    private lateinit var searchHistoryFragment: SearchHistoryFragment
    private lateinit var searchResultFragment: SearchResultFragment
    
    /** 当前是否处于搜索结果页，用于控制返回键行为与 Fragment 切换 */
    private var mIsResultPage = false
    
    override fun initViews() {
        initBackPressedCallback()
        initSearchBar()
        initFragments()
    }
    
    override fun loadData() {}
    
    // ==================== 初始化 ====================
    
    /**
     * 注册返回键回调，替代已废弃的 [onBackPressed]。
     *
     * - 结果页：返回历史页
     * - 历史页：禁用回调后触发系统默认返回（关闭 Activity）
     *
     * 绑定 [this] 作为 [androidx.lifecycle.LifecycleOwner]，页面销毁时自动解除注册。
     */
    private fun initBackPressedCallback() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (mIsResultPage) {
                    showHistoryFragment()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }
    
    /**
     * 初始化搜索栏各控件的交互逻辑：
     * - 返回按钮：结果页返回历史页，历史页关闭 Activity
     * - 搜索按钮：触发搜索
     * - 清空按钮：清空输入框并隐藏软键盘
     * - 输入框监听：实时控制清空按钮可见性，输入为空时切回历史页
     * - 软键盘搜索键：触发搜索
     */
    private fun initSearchBar() {
        val aivBack = vb.ab.getView<ActionIconView>(R.id.aiv_back)
        val aivClear = vb.ab.getView<ActionIconView>(R.id.aiv_clear)
        val aivSearch = vb.ab.getView<ActionIconView>(R.id.aiv_search)
        val etSearch = vb.ab.getView<EditText>(R.id.et_search)
        
        aivBack.setOnClickListener {
            if (mIsResultPage) showHistoryFragment() else finish()
        }
        
        aivSearch.setOnClickListener {
            search(etSearch.text.toString())
        }
        
        aivClear.setOnClickListener {
            etSearch.setText("")
            InputMethodUtils.hide(etSearch)
            etSearch.clearFocus()
        }
        
        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable) {
                if (etSearch.text.isEmpty()) {
                    aivClear.visibility = View.INVISIBLE
                    showHistoryFragment()
                    searchResultFragment.clear()
                } else {
                    aivClear.visibility = View.VISIBLE
                }
            }
        })
        
        etSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                search(etSearch.text.toString())
                true
            } else {
                false
            }
        }
    }
    
    /**
     * 初始化 [SearchHistoryFragment] 与 [SearchResultFragment]。
     *
     * 优先复用 FragmentManager 中已存在的实例（应对 Activity 重建场景），
     * 不存在时才新建并加入回退栈。
     * 初始状态展示历史页，隐藏结果页。
     */
    private fun initFragments() {
        val fm = supportFragmentManager
        val transaction = fm.beginTransaction()
        
        searchHistoryFragment = fm.findFragmentByTag(SearchHistoryFragment::class.java.name)
            ?.let { it as SearchHistoryFragment }
            ?: SearchHistoryFragment.create().also {
                transaction.add(R.id.fl, it, SearchHistoryFragment::class.java.name)
            }
        
        searchResultFragment = fm.findFragmentByTag(SearchResultFragment::class.java.name)
            ?.let { it as SearchResultFragment }
            ?: SearchResultFragment.create().also {
                transaction.add(R.id.fl, it, SearchResultFragment::class.java.name)
            }
        
        transaction
            .show(searchHistoryFragment)
            .hide(searchResultFragment)
            .commit()
    }
    
    // ==================== 搜索逻辑 ====================
    
    /**
     * 执行搜索操作。
     *
     * - [key] 为空：切回历史页并清空结果
     * - [key] 非空：保存历史记录、切换到结果页并发起搜索请求
     *
     * @param key 搜索关键词
     */
    fun search(key: String) {
        val etSearch = vb.ab.getView<EditText>(R.id.et_search)
        InputMethodUtils.hide(etSearch)
        etSearch.clearFocus()
        if (key.isEmpty()) {
            showHistoryFragment()
            searchResultFragment.clear()
        } else {
            EditTextUtils.setTextWithSelection(etSearch, key)
            showResultFragment()
            searchHistoryFragment.addHistory(key)
            searchResultFragment.search(key)
        }
    }
    
    // ==================== Fragment 切换 ====================
    
    /**
     * 切换到搜索历史页。
     *
     * 已在历史页时直接返回，避免重复提交 Transaction。
     */
    private fun showHistoryFragment() {
        if (!mIsResultPage) return
        mIsResultPage = false
        supportFragmentManager.beginTransaction()
            .hide(searchResultFragment)
            .show(searchHistoryFragment)
            .commit()
    }
    
    /**
     * 切换到搜索结果页。
     *
     * 已在结果页时直接返回，避免重复提交 Transaction。
     */
    private fun showResultFragment() {
        if (mIsResultPage) return
        mIsResultPage = true
        supportFragmentManager.beginTransaction()
            .hide(searchHistoryFragment)
            .show(searchResultFragment)
            .commit()
    }
}