package com.ryan.wanandroid.module.main.activity

import android.view.LayoutInflater
import androidx.viewbinding.ViewBinding
import com.ryan.droidlab.core.base.BaseActivity
import com.ryan.droidlab.core.base.BasePresenter

class SplashActivity : BaseActivity<BasePresenter<*>, ViewBinding>(){
    override fun initViewBinding(inflater: LayoutInflater): ViewBinding? {
        return null
    }

    override fun initPresenter(): BasePresenter<*>? {
        return null
    }

    override fun initView() {
        MainActivity.start(context)
    }

    override fun loadData() {
    }
}