package com.ryan.wanandroid.feature.mine.ui.activity

import android.content.Context
import android.content.Intent
import androidx.activity.viewModels
import com.ryan.wanandroid.common.ext.collectIn
import com.ryan.wanandroid.common.ext.viewBinding
import com.ryan.wanandroid.common.utils.ImageLoader
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.wanandroid.databinding.ActivityUserInfoBinding
import com.ryan.wanandroid.event.UserInfoUpdateEvent
import com.ryan.wanandroid.feature.login.ui.activity.AuthActivity
import com.ryan.wanandroid.feature.mine.vm.UserInfoViewModel
import com.ryan.dev.domain.model.AuthModel
import kotlinx.coroutines.CoroutineScope

/**
 * @author CuiZhen
 * @date 2020/5/27
 */
class UserInfoActivity : BaseMvvmActivity() {

    override val vb: ActivityUserInfoBinding by viewBinding(ActivityUserInfoBinding::inflate)
    override val vm: UserInfoViewModel by viewModels()

    companion object {
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, UserInfoActivity::class.java))
        }
    }


    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.loginEvent.collectIn(scope) {
            gotoLogin()
        }
        vm.userInfoState.collectIn(scope) {
            mineInfoSuccess(it)
        }
    }

    override fun loadData() {
        vm.getUserInfo()
    }

    private fun gotoLogin() {
        AuthActivity.startLogin(this)
        finish()
    }

    private fun mineInfoSuccess(user: AuthModel?) {
        user ?: return
        UserInfoUpdateEvent().post()
        ImageLoader.userIcon(vb.civUserIcon, user.avatar ?: "")
        ImageLoader.userBlur(vb.ivBlur, user.cover ?: "")
        vb.tvUserName.text = user.username
        vb.tvUserId.text = user.id.toString()
    }
}