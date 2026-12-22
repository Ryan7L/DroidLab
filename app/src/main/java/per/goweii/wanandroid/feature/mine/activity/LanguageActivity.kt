package per.goweii.wanandroid.feature.mine.activity

import android.content.Context
import android.content.Intent
import android.view.LayoutInflater
import androidx.recyclerview.widget.LinearLayoutManager
import per.goweii.wanandroid.core.base.BaseActivity
import per.goweii.wanandroid.core.base.BasePresenter
import per.goweii.wanandroid.core.l10n.L10nManager
import per.goweii.wanandroid.core.util.LogUtils
import per.goweii.wanandroid.core.recreate_anim.RecreateAnimation
import per.goweii.wanandroid.databinding.ActivityLanguageBinding
import per.goweii.wanandroid.feature.mine.adapter.LanguageAdapter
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