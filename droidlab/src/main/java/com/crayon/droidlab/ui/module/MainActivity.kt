package com.crayon.droidlab.ui.module

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.viewbinding.ViewBinding
import com.crayon.droidlab.R
import com.crayon.droidlab.common.core.base.BaseActivity
import com.crayon.droidlab.databinding.ActivityMainBinding

class MainActivity : BaseActivity() {
    override val vb: ViewBinding? by lazy { ActivityMainBinding.inflate(layoutInflater) }
    
    
}