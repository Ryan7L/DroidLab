package com.ryan.wanandroid.module.mine.activity

import android.content.Context
import android.content.Intent
import android.view.LayoutInflater
import androidx.recyclerview.widget.LinearLayoutManager
import com.ryan.droidlab.core.base.BaseActivity
import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.droidlab.l10n.L10nManager
import com.ryan.droidlab.utils.LogUtils
import com.ryan.wanandroid.utils.recreate_anim.RecreateAnimation
import com.ryan.wanandroid.databinding.ActivityLanguageBinding
import com.ryan.wanandroid.module.mine.adapter.LanguageAdapter
import java.util.Locale

class LanguageActivity : BaseActivity<BasePresenter<*>, ActivityLanguageBinding>() {
    companion object {
        @JvmStatic
        fun start(context: Context) {
            val intent = Intent(context, LanguageActivity::class.java)
            context.startActivity(intent)
        }
    }

    private var adapter: LanguageAdapter? = null

    override fun initViewBinding(inflater: LayoutInflater): ActivityLanguageBinding {
        return ActivityLanguageBinding.inflate(inflater)
    }

    override fun initPresenter(): BasePresenter<*>? {
        return null
    }

    override fun initView() {
        val appLocale = L10nManager.getApplicationLocale()
        val sysLocale = L10nManager.getSystemLocale(this)
        adapter = LanguageAdapter(appLocale, sysLocale)
        binding.rv.layoutManager = LinearLayoutManager(this)
        binding.rv.adapter = adapter

        adapter?.setOnItemClickListener { _, _, position ->
            val locale = adapter?.getItem(position)
            LogUtils.e("LanguageActivity", "old decorView is ${window.decorView}")
            RecreateAnimation(
                activity = this,
                trigger = { L10nManager.setApplicationLocales(locale) }
            ).start()
        }
    }

    override fun loadData() {
        val locales = arrayListOf<Locale?>()
        locales.add(null)
        locales.addAll(L10nManager.getSupportedLocales(this))
        adapter?.setNewData(locales)
    }
}