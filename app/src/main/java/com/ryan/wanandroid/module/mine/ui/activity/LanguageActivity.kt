package com.ryan.wanandroid.module.mine.ui.activity

import android.content.Context
import android.content.Intent
import androidx.activity.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.ryan.devdroid.ui.common.recreate_anim.RecreateAnimation
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.core.utils.ext.viewBinding
import com.ryan.wanandroid.databinding.ActivityLanguageBinding
import com.ryan.wanandroid.module.mine.adapter.LanguageAdapter
import com.ryan.wanandroid.utils.L10nManager
import com.ryan.wanandroid.utils.LogUtils
import java.util.Locale

class LanguageActivity : BaseMvvmActivity() {
    override val vb: ActivityLanguageBinding by viewBinding(ActivityLanguageBinding::inflate)
    override val vm: BaseViewModel by viewModels()
    companion object {
        @JvmStatic
        fun start(context: Context) {
            val intent = Intent(context, LanguageActivity::class.java)
            context.startActivity(intent)
        }
    }

    private var adapter: LanguageAdapter? = null


    override fun initViews() {
        val appLocale = L10nManager.getApplicationLocale()
        val sysLocale = L10nManager.getSystemLocale(this)
        adapter = LanguageAdapter(appLocale, sysLocale)
        vb.rv.layoutManager = LinearLayoutManager(this)
        vb.rv.adapter = adapter

        adapter?.setOnItemClickListener { _, _, position ->
            val locale = adapter?.getItem(position)
            LogUtils.e("LanguageActivity", "old decorView is ${window.decorView}")
            RecreateAnimation(
                activity = this, trigger = { L10nManager.setApplicationLocales(locale) }).start()
        }
    }

    override fun loadData() {
        val locales = arrayListOf<Locale?>()
        locales.add(null)
        locales.addAll(L10nManager.getSupportedLocales(this))
        adapter?.setNewData(locales)
    }
}