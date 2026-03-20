package com.ryan.wanandroid.module.mine.activity

import android.content.Context
import android.content.Intent
import android.view.LayoutInflater
import com.ryan.droidlab.core.base.BaseActivity
import com.ryan.wanandroid.databinding.ActivityUserInfoBinding
import com.ryan.wanandroid.event.UserInfoUpdateEvent
import com.ryan.wanandroid.module.login.activity.AuthActivity
import com.ryan.wanandroid.module.login.model.UserEntity
import com.ryan.wanandroid.module.mine.contract.UserInfoPresenter
import com.ryan.wanandroid.module.mine.contract.UserInfoView
import com.ryan.wanandroid.utils.ImageLoader

/**
 * @author CuiZhen
 * @date 2020/5/27
 */
class UserInfoActivity : BaseActivity<UserInfoPresenter, ActivityUserInfoBinding>(), UserInfoView {

    companion object {
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, UserInfoActivity::class.java))
        }
    }

    override fun initViewBinding(inflater: LayoutInflater): ActivityUserInfoBinding {
        return ActivityUserInfoBinding.inflate(inflater)
    }

    override fun initPresenter(): UserInfoPresenter = UserInfoPresenter()

    override fun initView() {
    }

    override fun loadData() {
        presenter.mineInfo()
    }

    override fun gotoLogin() {
        AuthActivity.startQuickLogin(context)
        finish()
    }

    override fun mineInfoSuccess(userEntity: UserEntity) {
        UserInfoUpdateEvent().post()
        ImageLoader.userIcon(binding.civUserIcon, userEntity.avatar ?: "")
        ImageLoader.userBlur(binding.ivBlur, userEntity.cover ?: "")
        binding.tvUserName.text = userEntity.username
        binding.tvUserId.text = userEntity.wanid.toString()
    }
}