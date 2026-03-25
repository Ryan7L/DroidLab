package com.ryan.wanandroid.module.login.ui.activity

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.view.LayoutInflater
import androidx.activity.viewModels
import androidx.viewbinding.ViewBinding
import com.ryan.droidlab.core.adapter.FixedFragmentPagerAdapter
import com.ryan.droidlab.core.base.BaseActivity
import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.droidlab.core.base.BaseView
import com.ryan.droidlab.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.droidlab.core.base.mvvm.vm.BaseViewModel
import com.ryan.droidlab.core.utils.ext.viewBinding
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.droidlab.utils.SoftInputHelper
import com.ryan.droidlab.utils.display.DisplayInfoUtils
import com.ryan.wanandroid.R
import com.ryan.wanandroid.databinding.ActivityAuthBinding
import com.ryan.wanandroid.module.login.ui.fragment.LoginFragment
import com.ryan.wanandroid.module.login.ui.fragment.RegisterFragment
import com.ryan.wanandroid.module.login.model.LoginInfoEntity
import com.ryan.wanandroid.module.login.vm.AuthViewModel
import per.goweii.swipeback.SwipeBackAbility
import per.goweii.swipeback.SwipeBackDirection

/**
 * @author CuiZhen
 * @date 2019/5/15
 * GitHub: https://github.com/goweii
 */
class AuthActivity : BaseMvvmActivity(), SwipeBackAbility.Direction {
    override val vb: ActivityAuthBinding by viewBinding(ActivityAuthBinding::inflate)
    override val vm: AuthViewModel by viewModels()

    companion object {
        private const val REQ_CODE_OPEN_QUICK_LOGIN = 1
        private const val REQ_CODE_USE_QUICK_LOGIN = 2
        @JvmStatic
        fun startPasswordLogin(context: Context) {
            context.startActivity(Intent(context, AuthActivity::class.java))
            if (context is Activity) {
                context.overridePendingTransition(
                    R.anim.swipeback_activity_open_bottom_in,
                    R.anim.swipeback_activity_open_alpha_out
                )
            }
        }
        @JvmStatic
        fun startQuickLogin(context: Context) {
            QuickLoginActivity.startForUse(context, true)
        }
    }

    private lateinit var mSoftInputHelper: SoftInputHelper

    private var loginFragment: LoginFragment? = null
    private var registerFragment: RegisterFragment? = null

    @SwipeBackDirection
    override fun swipeBackDirection() = SwipeBackDirection.BOTTOM

    override fun initViews() {
        val pt = DisplayInfoUtils.getInstance().statusBarHeight +
                resources.getDimensionPixelSize(R.dimen.action_bar_height)
        vb.rlInput.setPadding(0, pt, 0, 0)

        mSoftInputHelper = SoftInputHelper.attach(this).moveBy(vb.rlInput).moveWithScroll()

        val adapter = FixedFragmentPagerAdapter(supportFragmentManager)
        vb.vp.adapter = adapter
        loginFragment = LoginFragment.create()
        registerFragment = RegisterFragment.create()
        adapter.setFragmentList(loginFragment, registerFragment)
    }

    override fun loadData() {
        // tryUseLoginByBiometric()
    }

    override fun finish() {
        super.finish()
        overridePendingTransition(
            R.anim.swipeback_activity_close_alpha_in,
            R.anim.swipeback_activity_close_bottom_out
        )
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        when (requestCode) {
            REQ_CODE_OPEN_QUICK_LOGIN -> {
                if (resultCode == RESULT_OK) {
                    ToastMaker.showShort(getString(R.string.enabled_quick_sign_in_successfully))
                }
                finish()
            }
            REQ_CODE_USE_QUICK_LOGIN -> {
                if (resultCode == RESULT_OK) {
                    ToastMaker.showShort(getString(R.string.quick_sign_in_successful))
                    finish()
                } else {
                    ToastMaker.showShort(getString(R.string.quick_sign_in_failed))
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        vb.lav.randomBlink()
    }

    fun getSoftInputHelper() = mSoftInputHelper

    fun changeToRegister() {
        vb.vp.currentItem = 1
    }

    fun changeToLogin() {
        vb.vp.currentItem = 0
    }

    fun tryOpenLoginByBiometric(username: String, password: String) {
        QuickLoginActivity.startForOpen(this, LoginInfoEntity(username, password), REQ_CODE_OPEN_QUICK_LOGIN)
    }

    fun tryUseLoginByBiometric() {
        QuickLoginActivity.startForUse(this, false, REQ_CODE_USE_QUICK_LOGIN)
    }

    fun doEyeAnim(close: Boolean) {
        if (close) {
            vb.lav.close(null)
        } else {
            vb.lav.open {
                vb.lav.randomBlink()
            }
        }
    }
}