package com.ryan.wanandroid.module.main.activity

import android.content.Context
import android.content.Intent
import android.view.LayoutInflater
import androidx.viewbinding.ViewBinding
import com.ryan.droidlab.core.base.BaseActivity
import com.ryan.droidlab.core.base.BasePresenter

class BringToFrontActivity: BaseActivity<BasePresenter<*>, ViewBinding>() {
    companion object{
        @JvmStatic
        fun start(context: Context){
            context.startActivity(Intent(context, BringToFrontActivity::class.java))
        }
    }
    override fun initViewBinding(inflater: LayoutInflater): ViewBinding? {
        return null
    }

    override fun initPresenter(): BasePresenter<*>? {
        return null
    }

    override fun initView() {
        finish()
    }

    override fun loadData() {
    }

}