package com.ryan.wanandroid.feature.mine.ui.activity

import android.content.Context
import android.content.Intent
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatDelegate
import com.ryan.wanandroid.core.web.wan.network.HostInterceptUtils
import com.ryan.wanandroid.common.ext.collectIn
import com.ryan.wanandroid.common.ext.viewBinding
import com.ryan.wanandroid.common.utils.L10nManager
import com.ryan.wanandroid.common.utils.ThemeManager
import com.ryan.wanandroid.common.utils.ThemeMode
import com.ryan.wanandroid.feature.recreate_anim.RecreateAnimation
import java.util.Locale
import com.ryan.wanandroid.R
import com.ryan.wanandroid.config.Constant
import com.ryan.wanandroid.common.dialog.ListDialog
import com.ryan.wanandroid.common.dialog.TipDialog
import com.ryan.wanandroid.common.toast.ToastMaker
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.wanandroid.databinding.ActivitySettingBinding
import com.ryan.wanandroid.event.LoginEvent
import com.ryan.wanandroid.event.SettingChangeEvent
import com.ryan.wanandroid.feature.mine.ui.activity.AboutActivity
import com.ryan.wanandroid.feature.mine.ui.activity.HostInterruptActivity
import com.ryan.wanandroid.feature.mine.vm.SettingViewModel
import com.ryan.wanandroid.common.utils.SettingUtils
import com.ryan.wanandroid.common.utils.UrlOpenUtils
import com.ryan.wanandroid.common.utils.UserUtils
import kotlinx.coroutines.CoroutineScope
import java.util.Objects

/**
 * 设置界面
 */
class SettingActivity : BaseMvvmActivity() {

    override val vb: ActivitySettingBinding by viewBinding(ActivitySettingBinding::inflate)

    override val vm: SettingViewModel by viewModels()

    companion object {
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, SettingActivity::class.java))
        }
    }

    private var mShowQA = false
    private var mShowBanner = false
    private var mShowTop = false
    private var mShowReadLaterNotification = false
    private var mUrlIntercept = 0

    override fun initViews() {
//        vb.sivLanguage.setOnClickListener(this)
//        vb.sivThemeMode.setOnClickListener(this)
//        vb.sivCache.setOnClickListener(this)
//        vb.sivAbout.setOnClickListener(this)
//        vb.sivPrivacyPolicy.setOnClickListener(this)
//        vb.sivLogout.setOnClickListener(this)
//        vb.sivInterceptHost.setOnClickListener(this)
//        vb.sivInterceptHost.setOnLongClickListener { v ->
//            if (v.id == R.id.siv_intercept_host) {
//                HostInterruptActivity.start(this)
//            }
//            true
//        }
//
//        updateLanguage()
//        updateThemeModeUI()
//
//        mShowQA = SettingUtils.getInstance().isShowQA
//        vb.ssivShowQa.isChecked = mShowQA
//
//        mShowTop = SettingUtils.getInstance().isShowTop
//        vb.ssivShowTop.isChecked = mShowTop
//
//        mShowBanner = SettingUtils.getInstance().isShowBanner
//        vb.ssivShowBanner.isChecked = mShowBanner
//
//        mShowReadLaterNotification = SettingUtils.getInstance().isShowReadLaterNotification
//        vb.ssivReadLaterNotification.isChecked = mShowReadLaterNotification
//
//        mUrlIntercept = SettingUtils.getInstance().urlInterceptType
//        vb.sivInterceptHost.setValue(HostInterceptUtils.getName(mUrlIntercept))
//
//        vb.ssivShowQa.setOnCheckedChangeListener { isChecked ->
//            SettingUtils.getInstance().setShowQA(isChecked)
//        }
//        vb.ssivShowTop.setOnCheckedChangeListener { isChecked ->
//            SettingUtils.getInstance().setShowTop(isChecked)
//        }
//        vb.ssivShowBanner.setOnCheckedChangeListener { isChecked ->
//            SettingUtils.getInstance().setShowBanner(isChecked)
//        }
//        vb.ssivReadLaterNotification.setOnCheckedChangeListener { isChecked ->
//            SettingUtils.getInstance().setShowReadLaterNotification(isChecked)
//        }
//
//        vb.sivLogout.visibility = if (UserUtils.getInstance().isLogin()) View.VISIBLE else View.GONE
    }

    private fun updateLanguage() {
//        val applicationLocales = AppCompatDelegate.getApplicationLocales()
//        if (!applicationLocales.isEmpty) {
//            val locale = applicationLocales[0]
//            Objects.requireNonNull(locale)
//            vb.sivLanguage.setValue(locale!!.displayLanguage)
//        } else {
//            vb.sivLanguage.setValue(getString(R.string.follow_the_system))
//        }
    }

    private fun updateThemeModeUI() {
//        when (SettingUtils.getInstance().themeMode) {
//            ThemeMode.SYSTEM -> vb.sivThemeMode.setValue(getString(R.string.follow_the_system))
//            ThemeMode.LIGHT -> vb.sivThemeMode.setValue(getString(R.string.light_mode))
//            ThemeMode.NIGHT -> vb.sivThemeMode.setValue(getString(R.string.dark_mode))
//        }
    }

    override fun loadData() {
        vm.getCacheSize()
    }

    override fun onDestroy() {
        super.onDestroy()
        postSettingChangedEvent()
    }

    private fun postSettingChangedEvent() {
        val showQAChanged = mShowQA != SettingUtils.getInstance().isShowQA
        val showTopChanged = mShowTop != SettingUtils.getInstance().isShowTop
        val showBannerChanged = mShowBanner != SettingUtils.getInstance().isShowBanner
        val urlInterceptChanged = mUrlIntercept != SettingUtils.getInstance().urlInterceptType
        if (showQAChanged || showTopChanged || showBannerChanged || urlInterceptChanged) {
            SettingChangeEvent().apply {
                isShowQAChanged = showQAChanged
                isShowTopChanged = showTopChanged
                isShowBannerChanged = showBannerChanged
            }.post()
        }
    }


    override fun onSingleClick(v: View?) {
        when (v?.id) {
//            R.id.siv_language -> {
//                val locales = mutableListOf<Locale?>(null)
//                locales.addAll(L10nManager.getSupportedLocales(this))
//
//                val nameList = locales.map { locale ->
//                    locale?.getDisplayLanguage(locale) ?: getString(R.string.follow_the_system)
//                }
//
//                val currentLocale = L10nManager.getApplicationLocale()
//                val selectedPos = locales.indexOf(currentLocale)
//
//                ListDialog.with(this).cancelable(true)
//                    .title(getString(R.string.language))
//                    .datas(nameList).currSelectPos(selectedPos)
//                    .onItemSelectedListener(object : ListDialog.OnItemSelectedListener {
//                        override fun onSelect(data: String, pos: Int) {
//                            if (pos == selectedPos) return
//                            RecreateAnimation(this@SettingActivity) {
//                                L10nManager.setApplicationLocales(locales[pos])
//                            }.start()
//                        }
//                    }).show()
//            }
//            R.id.siv_theme_mode -> {
//                val themeModes = ThemeMode.entries
//                val nameList = themeModes.map { themeMode ->
//                    when (themeMode) {
//                        ThemeMode.SYSTEM -> getString(R.string.follow_the_system)
//                        ThemeMode.LIGHT -> getString(R.string.light_mode)
//                        ThemeMode.NIGHT -> getString(R.string.dark_mode)
//                    }
//                }
//                val selectedThemeMode = SettingUtils.getInstance().themeMode
//                val selectedPos = themeModes.indexOf(selectedThemeMode)
//                ListDialog.with(this).cancelable(true).title(getString(R.string.theme_mode))
//                    .datas(nameList).currSelectPos(selectedPos)
//                    .onItemSelectedListener(object : ListDialog.OnItemSelectedListener {
//                        override fun onSelect(data: String, pos: Int) {
//                            if (selectedPos == pos) return
//                            SettingUtils.getInstance().setThemeMode(themeModes[pos])
//                        }
//                    }).onDismissListener(object : ListDialog.OnDismissListener {
//                        override fun onPreDismiss(data: String, pos: Int) {}
//                        override fun onPostDismiss(data: String, pos: Int) {
//                            if (selectedThemeMode == SettingUtils.getInstance().themeMode) return
//                            RecreateAnimation(this@SettingActivity) {
//                                ThemeManager.applyThemeMode(this@SettingActivity)
//                            }.start()
//                        }
//                    }).show()
//            }
//            R.id.siv_intercept_host -> {
//                ListDialog.with(this).cancelable(true).title(getString(R.string.web_blocking))
//                    .datas(
//                        HostInterceptUtils.getName(HostInterceptUtils.TYPE_NOTHING),
//                        HostInterceptUtils.getName(HostInterceptUtils.TYPE_ONLY_WHITE),
//                        HostInterceptUtils.getName(HostInterceptUtils.TYPE_INTERCEPT_BLACK)
//                    ).currSelectPos(SettingUtils.getInstance().urlInterceptType)
//                    .onItemSelectedListener { data, pos ->
////                        vb.sivInterceptHost.setValue(HostInterceptUtils.getName(pos))
//                        SettingUtils.getInstance().setUrlInterceptType(pos)
//                    }.show()
//            }
//            R.id.siv_cache -> {
//                TipDialog.with(this).message(R.string.are_you_sure_you_want_to_clear_your_cache)
//                    .onYes { vm.clearCache() }.show()
//            }
//            R.id.siv_about -> {
//                AboutActivity.start(this)
//            }
//            R.id.siv_privacy_policy -> {
//                UrlOpenUtils.with(Constant.PRIVACY_POLICY_URL).open(this)
//            }
//            R.id.siv_logout -> {
//                TipDialog.with(this).message(R.string.are_you_sure_you_want_to_log_out)
//                    .onYes { vm.logout() }.show()
//            }
        }
    }

    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.logoutEvent.collectIn(scope) {
            it.onSuccess { logoutSuccess() }.onFailure { e -> logoutFailed(e.message ?: "") }
        }
        vm.cacheSizeState.collectIn(scope) {
            getCacheSizeSuccess(it)
        }
    }

    private fun logoutSuccess() {
        UserUtils.getInstance().logout()
        LoginEvent(false).post()
        finish()
    }

    private fun logoutFailed(msg: String) {
        ToastMaker.showShort(msg)
    }

    private fun getCacheSizeSuccess(size: String) {
//        vb.sivCache.setValue(size)
    }
}
