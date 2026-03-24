package com.ryan.wanandroid.module.mine.activity

import android.content.Context
import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import androidx.appcompat.app.AppCompatDelegate
import com.ryan.droidlab.core.base.BaseActivity
import com.ryan.droidlab.ui.dialog.ListDialog
import com.ryan.droidlab.ui.dialog.TipDialog
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.droidlab.utils.listener.SimpleCallback
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.Constant
import com.ryan.wanandroid.databinding.ActivitySettingBinding
import com.ryan.wanandroid.event.LoginEvent
import com.ryan.wanandroid.event.SettingChangeEvent
import com.ryan.wanandroid.module.mine.presenter.SettingPresenter
import com.ryan.wanandroid.module.mine.ui.activity.AboutActivity
import com.ryan.wanandroid.module.mine.view.SettingView
import com.ryan.wanandroid.utils.DarkModeUtils
import com.ryan.wanandroid.utils.SettingUtils
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.ryan.wanandroid.utils.UserUtils
import com.ryan.wanandroid.utils.recreate_anim.RecreateAnimation
import com.ryan.wanandroid.utils.web.HostInterceptUtils
import per.goweii.rxhttp.request.base.BaseBean
import java.util.Objects

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
class SettingActivity : BaseActivity<SettingPresenter, ActivitySettingBinding>(), SettingView {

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

    override fun initViewBinding(inflater: LayoutInflater) =
        ActivitySettingBinding.inflate(inflater)

    override fun initPresenter() = SettingPresenter()

    override fun initView() {
        binding.llLanguage.setOnClickListener(this)
        binding.llThemeMode.setOnClickListener(this)
        binding.llCache.setOnClickListener(this)
        binding.llAbout.setOnClickListener(this)
        binding.llPrivacyPolicy.setOnClickListener(this)
        binding.llLogout.setOnClickListener(this)
        binding.rlInterceptHost.setOnClickListener(this)
        binding.rlInterceptHost.setOnLongClickListener { v ->
            if (v.id == R.id.rl_intercept_host) {
                HostInterruptActivity.start(context)
            }
            true
        }

        updateLanguage()
        updateThemeModeUI()

        mShowQA = SettingUtils.getInstance().isShowQA()
        binding.scShowQa.isChecked = mShowQA

        mShowTop = SettingUtils.getInstance().isShowTop()
        binding.scShowTop.isChecked = mShowTop

        mShowBanner = SettingUtils.getInstance().isShowBanner()
        binding.scShowBanner.isChecked = mShowBanner

        mShowReadLaterNotification = SettingUtils.getInstance().isShowReadLaterNotification()
        binding.scShowReadLaterNotification.isChecked = mShowReadLaterNotification

        mUrlIntercept = SettingUtils.getInstance().getUrlInterceptType()
        binding.tvInterceptHost.text = HostInterceptUtils.getName(mUrlIntercept)

        binding.scShowQa.setOnCheckedChangeListener { _, isChecked ->
            SettingUtils.getInstance().setShowQA(isChecked)
        }
        binding.scShowTop.setOnCheckedChangeListener { _, isChecked ->
            SettingUtils.getInstance().setShowTop(isChecked)
        }
        binding.scShowBanner.setOnCheckedChangeListener { _, isChecked ->
            SettingUtils.getInstance().setShowBanner(isChecked)
        }
        binding.scShowReadLaterNotification.setOnCheckedChangeListener { _, isChecked ->
            SettingUtils.getInstance().setShowReadLaterNotification(isChecked)
        }

        binding.llLogout.visibility =
            if (UserUtils.getInstance().isLogin()) View.VISIBLE else View.GONE
    }

    private fun updateLanguage() {
        val applicationLocales = AppCompatDelegate.getApplicationLocales()
        if (!applicationLocales.isEmpty) {
            val locale = applicationLocales[0]
            Objects.requireNonNull(locale)
            binding.tvLanguage.text = locale!!.displayLanguage
        } else {
            binding.tvLanguage.setText(R.string.follow_the_system)
        }
    }

    private fun updateThemeModeUI() {
        when (SettingUtils.getInstance().getThemeMode()) {
            SettingUtils.ThemeMode.FOLLOW_SYSTEM ->
                binding.tvThemeMode.setText(R.string.follow_the_system)
            SettingUtils.ThemeMode.LIGHT ->
                binding.tvThemeMode.setText(R.string.light_mode)
            SettingUtils.ThemeMode.DARK ->
                binding.tvThemeMode.setText(R.string.dark_mode)
        }
    }

    override fun loadData() {
        presenter.getCacheSize()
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

    override fun onClick(v: View) {
        super.onClick(v)
    }

    override fun onClick2(v: View) {
        when (v.id) {
            R.id.ll_language -> {
                LanguageActivity.start(context)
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

                ListDialog.with(context)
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
                ListDialog.with(context)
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
                            binding.tvInterceptHost.text = HostInterceptUtils.getName(pos)
                            SettingUtils.getInstance().setUrlInterceptType(pos)
                        }
                    })
                    .show()
            }
            R.id.ll_cache -> {
                TipDialog.with(context)
                    .message(R.string.are_you_sure_you_want_to_clear_your_cache)
                    .onYes(object : SimpleCallback<Void> {
                        override fun onResult(data: Void?) {
                            presenter.clearCache()
                        }
                    })
                    .show()
            }
            R.id.ll_about -> {
                AboutActivity.start(context)
            }
            R.id.ll_privacy_policy -> {
                UrlOpenUtils.with(Constant.PRIVACY_POLICY_URL)
                    .open(context)
            }
            R.id.ll_logout -> {
                TipDialog.with(context)
                    .message(R.string.are_you_sure_you_want_to_log_out)
                    .onYes(object : SimpleCallback<Void> {
                        override fun onResult(data: Void?) {
                            presenter.logout()
                        }
                    })
                    .show()
            }
        }
    }

    override fun logoutSuccess(code: Int, data: BaseBean) {
        UserUtils.getInstance().logout()
        LoginEvent(false).post()
        finish()
    }

    override fun logoutFailed(code: Int, msg: String) {
        ToastMaker.showShort(msg)
    }

    override fun getCacheSizeSuccess(size: String) {
        binding.tvCache.text = size
    }
}