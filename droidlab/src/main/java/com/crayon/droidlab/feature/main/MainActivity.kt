package com.crayon.droidlab.feature.main

import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.viewbinding.ViewBinding
import com.crayon.droidlab.common.base.BaseActivity
import com.crayon.droidlab.databinding.ActivityMainBinding

class MainActivity : BaseActivity() {
    override val vb: ViewBinding? by lazy { ActivityMainBinding.inflate(layoutInflater) }

    override fun onPreCreate() {
        installSplashScreen()
    }
}