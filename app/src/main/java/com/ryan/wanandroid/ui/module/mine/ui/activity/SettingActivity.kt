package com.ryan.wanandroid.ui.module.mine.ui.activity

import android.content.Context
import android.content.Intent
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatDelegate
import com.ryan.droidlab.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.droidlab.core.base.mvvm.vm.onError
import com.ryan.droidlab.core.base.mvvm.vm.onLoading
import com.ryan.droidlab.core.base.mvvm.vm.onSuccess
import com.ryan.droidlab.core.utils.ext.collectIn
import com.ryan.droidlab.core.utils.ext.viewBinding
import com.ryan.droidlab.ui.dialog.ListDialog
import com.ryan.droidlab.ui.dialog.TipDialog
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.droidlab.utils.listener.SimpleCallback
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.Constant
import com.ryan.wanandroid.databinding.ActivitySettingBinding
import com.ryan.wanandroid.event.LoginEvent
import com.ryan.wanandroid.event.SettingChangeEvent
import com.ryan.wanandroid.ui.module.mine.vm.SettingViewModel
import com.ryan.wanandroid.utils.DarkModeUtils
import com.ryan.wanandroid.utils.SettingUtils
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.ryan.wanandroid.utils.UserUtils
import com.ryan.wanandroid.utils.recreate_anim.RecreateAnimation
import com.ryan.wanandroid.utils.web.HostInterceptUtils
import kotlinx.coroutines.CoroutineScope
import java.util.Objects

/**
 * 设置页面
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
        vb.llLanguage.setOnClickListener(this)
        vb.llThemeMode.setOnClickListener(this)
        vb.llCache.setOnClickListener(this)
        vb.llAbout.setOnClickListener(this)
        vb.llPrivacyPolicy.setOnClickListener(this)
        vb.llLogout.setOnClickListener(this)
        vb.rlInterceptHost.setOnClickListener(this)
        vb.rlInterceptHost.setOnLongClickListener { v ->
            if (v.id == R.id.rl_intercept_host) {
                HostInterruptActivity.start(this)
            }
            true
        }

        updateLanguage()
        updateThemeModeUI()

        mShowQA = SettingUtils.getInstance().isShowQA()
        vb.scShowQa.isChecked = mShowQA

        mShowTop = SettingUtils.getInstance().isShowTop()
        vb.scShowTop.isChecked = mShowTop

        mShowBanner = SettingUtils.getInstance().isShowBanner()
        vb.scShowBanner.isChecked = mShowBanner

        mShowReadLaterNotification = SettingUtils.getInstance().isShowReadLaterNotification()
        vb.scShowReadLaterNotification.isChecked = mShowReadLaterNotification

        mUrlIntercept = SettingUtils.getInstance().getUrlInterceptType()
        vb.tvInterceptHost.text = HostInterceptUtils.getName(mUrlIntercept)

        vb.scShowQa.setOnCheckedChangeListener { _, isChecked ->
            SettingUtils.getInstance().setShowQA(isChecked)
        }
        vb.scShowTop.setOnCheckedChangeListener { _, isChecked ->
            SettingUtils.getInstance().setShowTop(isChecked)
        }
        vb.scShowBanner.setOnCheckedChangeListener { _, isChecked ->
            SettingUtils.getInstance().setShowBanner(isChecked)
        }
        vb.scShowReadLaterNotification.setOnCheckedChangeListener { _, isChecked ->
            SettingUtils.getInstance().setShowReadLaterNotification(isChecked)
        }

        vb.llLogout.visibility =
            if (UserUtils.getInstance().isLogin()) View.VISIBLE else View.GONE
    }

    private fun updateLanguage() {
        val applicationLocales = AppCompatDelegate.getApplicationLocales()
        if (!applicationLocales.isEmpty) {
            val locale = applicationLocales[0]
            Objects.requireNonNull(locale)
            vb.tvLanguage.text = locale!!.displayLanguage
        } else {
            vb.tvLanguage.setText(R.string.follow_the_system)
        }
    }

    private fun updateThemeModeUI() {
        when (SettingUtils.getInstance().getThemeMode()) {
            SettingUtils.ThemeMode.FOLLOW_SYSTEM ->
                vb.tvThemeMode.setText(R.string.follow_the_system)
            SettingUtils.ThemeMode.LIGHT ->
                vb.tvThemeMode.setText(R.string.light_mode)
            SettingUtils.ThemeMode.DARK ->
                vb.tvThemeMode.setText(R.string.dark_mode)
        }
    }

    override fun loadData() {
        vm.getCacheSize()
    }

    override fun onDestroy() {
        super.onDestroy()
        postSettingChangedEvent()
    }

    private fun postSettingChangedEvent() {
        val showQAChanged = mShowQA != SettingUtils.getInstance().isShowQA()
        val showTopChanged = mShowTop != SettingUtils.getInstance().isShowTop()
        val showBannerChanged = mShowBanner != SettingUtils.getInstance().isShowBanner()
        val urlInterceptChanged = mUrlIntercept != SettingUtils.getInstance().getUrlInterceptType()
        if (showQAChanged || showTopChanged || showBannerChanged || urlInterceptChanged) {
            SettingChangeEvent().apply {
                setShowQAChanged(showQAChanged)
                setShowTopChanged(showTopChanged)
                setShowBannerChanged(showBannerChanged)
            }.post()
        }
    }


    override fun onSingleClick(v: View?) {
        when (v?.id) {
            R.id.ll_language -> {
                LanguageActivity.start(this)
            }
            R.id.ll_theme_mode -> {
                val themeModes = SettingUtils.ThemeMode.values().toList()
                val nameList = themeModes.map { themeMode ->
                    when (themeMode) {
                        SettingUtils.ThemeMode.FOLLOW_SYSTEM -> getString(R.string.follow_the_system)
                        SettingUtils.ThemeMode.LIGHT -> getString(R.string.light_mode)
                        SettingUtils.ThemeMode.DARK -> getString(R.string.dark_mode)
                    }
                }
                val selectedThemeMode = SettingUtils.getInstance().getThemeMode()
                val selectedPos = themeModes.indexOf(selectedThemeMode)

                ListDialog.with(this)
                    .cancelable(true)
                    .title(getString(R.string.theme_mode))
                    .datas(nameList)
                    .currSelectPos(selectedPos)
                    .onItemSelectedListener(object : ListDialog.OnItemSelectedListener {
                        override fun onSelect(data: String, pos: Int) {
                            if (selectedPos == pos) return
                            SettingUtils.getInstance().setThemeMode(themeModes[pos])
                        }
                    })
                    .onDismissListener(object : ListDialog.OnDismissListener {
                        override fun onPreDismiss(data: String, pos: Int) {}
                        override fun onPostDismiss(data: String, pos: Int) {
                            if (selectedThemeMode == SettingUtils.getInstance().getThemeMode()) return
                            RecreateAnimation(this@SettingActivity) {
                                DarkModeUtils.initDarkMode(this@SettingActivity)
                            }.start()
                        }
                    })
                    .show()
            }
            R.id.rl_intercept_host -> {
                ListDialog.with(this)
                    .cancelable(true)
                    .title(getString(R.string.web_blocking))
                    .datas(
                        HostInterceptUtils.getName(HostInterceptUtils.TYPE_NOTHING),
                        HostInterceptUtils.getName(HostInterceptUtils.TYPE_ONLY_WHITE),
                        HostInterceptUtils.getName(HostInterceptUtils.TYPE_INTERCEPT_BLACK)
                    )
                    .currSelectPos(SettingUtils.getInstance().getUrlInterceptType())
                    .onItemSelectedListener(object : ListDialog.OnItemSelectedListener {
                        override fun onSelect(data: String, pos: Int) {
                            vb.tvInterceptHost.text = HostInterceptUtils.getName(pos)
                            SettingUtils.getInstance().setUrlInterceptType(pos)
                        }
                    })
                    .show()
            }
            R.id.ll_cache -> {
                TipDialog.with(this)
                    .message(R.string.are_you_sure_you_want_to_clear_your_cache)
                    .onYes(object : SimpleCallback<Void> {
                        override fun onResult(data: Void?) {
                            vm.clearCache()
                        }
                    })
                    .show()
            }
            R.id.ll_about -> {
                AboutActivity.start(this)
            }
            R.id.ll_privacy_policy -> {
                UrlOpenUtils.Companion.with(Constant.PRIVACY_POLICY_URL)
                    .open(this)
            }
            R.id.ll_logout -> {
                TipDialog.with(this)
                    .message(R.string.are_you_sure_you_want_to_log_out)
                    .onYes(object : SimpleCallback<Void> {
                        override fun onResult(data: Void?) {
                            vm.logout()
                        }
                    })
                    .show()
            }
        }
    }

    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
//        vm.logoutEvent.collectIn(scope){
//            it.onLoading {
//                showLoadingBar()
//            }.onSuccess {
//                dismissLoadingBar()
//                logoutSuccess()
//            }.onError {e->
//                dismissLoadingBar()
//                logoutFailed(e.message?:"")
//            }
//        }
        vm.cacheSizeState.collectIn(scope){
            getCacheSizeSuccess(it)
        }
    }

    private fun logoutSuccess() {
        UserUtils.getInstance().logout()
        LoginEvent(false).post()
        finish()
    }

    private fun logoutFailed( msg: String) {
        ToastMaker.showShort(msg)
    }

    private fun getCacheSizeSuccess(size: String) {
        vb.tvCache.text = size
    }
}