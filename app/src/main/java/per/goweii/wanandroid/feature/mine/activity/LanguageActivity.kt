package per.goweii.wanandroid.feature.mine.activity

import android.content.Context
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import android.content.Intent
import android.os.Bundle
import androidx.recyclerview.widget.LinearLayoutManager
import per.goweii.wanandroid.core.l10n.L10nManager
import per.goweii.wanandroid.core.theme.recreate.RecreateAnimation
import per.goweii.wanandroid.databinding.ActivityLanguageBinding
import per.goweii.wanandroid.feature.mine.adapter.LanguageAdapter
import per.goweii.wanandroid.feature.mine.adapter.LanguageItem

/**
 * 应用内多语言切换页面（M3 视觉重构版：BRVAH 4 + ViewBinding + 重建动画）。
 */
class LanguageActivity :
    BaseBindingActivity<ActivityLanguageBinding>(ActivityLanguageBinding::inflate) {

    override fun initView(savedInstanceState: Bundle?) {
        binding.btnBack.setOnClickListener { onBackPressedDispatcher.onBackPressed() }

        val appLocale = L10nManager.getApplicationLocale()
        val sysLocale = L10nManager.getSystemLocale(this)
        val adapter = LanguageAdapter(appLocale, sysLocale)
        binding.rv.layoutManager = LinearLayoutManager(this)
        binding.rv.adapter = adapter

        adapter.setOnItemClickListener { _, _, position ->
            val item = adapter.getItem(position)
            RecreateAnimation(
                activity = this,
                trigger = { L10nManager.setApplicationLocales(item.locale) },
            ).start()
        }

        val items = buildList {
            add(LanguageItem(null))
            L10nManager.getSupportedLocales(this@LanguageActivity).forEach { locale ->
                add(LanguageItem(locale))
            }
        }
        adapter.submitList(items)
    }

    companion object {
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, LanguageActivity::class.java))
        }
    }
}
