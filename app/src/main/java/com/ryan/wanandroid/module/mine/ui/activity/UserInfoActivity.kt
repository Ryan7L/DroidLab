package com.ryan.wanandroid.module.mine.ui.activity

import android.content.Context
import android.content.Intent
import androidx.activity.viewModels
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.wanandroid.core.utils.ext.collectIn
import com.ryan.wanandroid.core.utils.ext.viewBinding
import com.ryan.wanandroid.databinding.ActivityUserInfoBinding
import com.ryan.wanandroid.event.UserInfoUpdateEvent
import com.ryan.wanandroid.module.login.model.UserEntity
import com.ryan.wanandroid.module.login.ui.activity.AuthActivity
import com.ryan.wanandroid.module.mine.vm.UserInfoViewModel
import com.ryan.wanandroid.utils.ImageLoader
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
        AuthActivity.Companion.startQuickLogin(this)
        finish()
    }

    private fun mineInfoSuccess(userEntity: UserEntity?) {
        userEntity ?: return
        UserInfoUpdateEvent().post()
        ImageLoader.userIcon(vb.civUserIcon, userEntity.avatar ?: "")
        ImageLoader.userBlur(vb.ivBlur, userEntity.cover ?: "")
        vb.tvUserName.text = userEntity.username
        vb.tvUserId.text = userEntity.wanid.toString()
    }
}