package com.ryan.wanandroid.ui.module.main.ui.activity

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.ryan.wanandroid.ui.module.main.ui.activity.MainActivity

class SplashActivity : AppCompatActivity(){
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MainActivity.start(this)
    }
}