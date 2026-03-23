package com.ryan.wanandroid.module.home.activity

import android.content.Context
import android.content.Intent
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.fragment.app.Fragment
import com.ryan.droidlab.core.base.BaseActivity
import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.droidlab.utils.EditTextUtils
import com.ryan.droidlab.utils.InputMethodUtils
import com.ryan.wanandroid.R
import com.ryan.wanandroid.databinding.ActivitySearchBinding
import com.ryan.wanandroid.module.home.fragment.SearchHistoryFragment
import com.ryan.wanandroid.module.home.fragment.SearchResultFragment

/**
 * @author CuiZhen
 * @date 2019/5/18
 * GitHub: https://github.com/goweii
 */
class SearchActivity : BaseActivity<BasePresenter<*>, ActivitySearchBinding>() {

    companion object {
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, SearchActivity::class.java))
        }
    }

    private lateinit var mSearchHistoryFragment: SearchHistoryFragment
    private lateinit var mSearchResultFragment: SearchResultFragment

    private var mIsResultPage = false

    override fun initViewBinding(inflater: LayoutInflater) =
        ActivitySearchBinding.inflate(inflater)

    override fun initPresenter(): BasePresenter<*>? = null

    override fun initView() {
        val aivBack = binding.ab.getView<per.goweii.actionbarex.common.ActionIconView>(R.id.aiv_back)
        val aivClear = binding.ab.getView<per.goweii.actionbarex.common.ActionIconView>(R.id.aiv_clear)
        val aivSearch = binding.ab.getView<per.goweii.actionbarex.common.ActionIconView>(R.id.aiv_search)
        val etSearch = binding.ab.getView<android.widget.EditText>(R.id.et_search)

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
                val key = etSearch.text.toString()
                if (TextUtils.isEmpty(key)) {
                    aivClear.visibility = View.INVISIBLE
                    showHistoryFragment()
                    mSearchResultFragment.clear()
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

        val fm = supportFragmentManager
        val transaction = fm.beginTransaction()

        val existingHistory = fm.findFragmentByTag(SearchHistoryFragment::class.java.name)
        mSearchHistoryFragment = if (existingHistory == null) {
            SearchHistoryFragment.create().also {
                transaction.add(R.id.fl, it, SearchHistoryFragment::class.java.name)
            }
        } else {
            existingHistory as SearchHistoryFragment
        }

        val existingResult = fm.findFragmentByTag(SearchResultFragment::class.java.name)
        mSearchResultFragment = if (existingResult == null) {
            SearchResultFragment.create().also {
                transaction.add(R.id.fl, it, SearchResultFragment::class.java.name)
            }
        } else {
            existingResult as SearchResultFragment
        }

        transaction.show(mSearchHistoryFragment)
        transaction.hide(mSearchResultFragment)
        transaction.commit()
    }

    override fun loadData() {}

    override fun onBackPressed() {
        if (mIsResultPage) {
            showHistoryFragment()
        } else {
            super.onBackPressed()
        }
    }

    fun search(key: String) {
        val etSearch = binding.ab.getView<android.widget.EditText>(R.id.et_search)
        InputMethodUtils.hide(etSearch)
        etSearch.clearFocus()
        if (TextUtils.isEmpty(key)) {
            showHistoryFragment()
            mSearchResultFragment.clear()
        } else {
            EditTextUtils.setTextWithSelection(etSearch, key)
            showResultFragment()
            mSearchHistoryFragment.addHistory(key)
            mSearchResultFragment.search(key)
        }
    }

    private fun showHistoryFragment() {
        if (!mIsResultPage) return
        mIsResultPage = false
        supportFragmentManager.beginTransaction()
            .hide(mSearchResultFragment)
            .show(mSearchHistoryFragment)
            .commit()
    }

    private fun showResultFragment() {
        if (mIsResultPage) return
        mIsResultPage = true
        supportFragmentManager.beginTransaction()
            .hide(mSearchHistoryFragment)
            .show(mSearchResultFragment)
            .commit()
    }
}