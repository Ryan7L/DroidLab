package com.ryan.wanandroid.ui.module.main.ui.activity

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.PersistableBundle
import androidx.appcompat.app.AppCompatActivity

class BringToFrontActivity: AppCompatActivity() {
    companion object{
        @JvmStatic
        fun start(context: Context){
            context.startActivity(Intent(context, BringToFrontActivity::class.java))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?, persistentState: PersistableBundle?) {
        super.onCreate(savedInstanceState, persistentState)
        finish()
    }


}