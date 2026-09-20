package com.crayon.droidlab.ui.module.trending

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.viewbinding.ViewBinding
import com.crayon.droidlab.common.core.base.BaseFragment
import com.crayon.droidlab.databinding.FragmentTrendingBinding

class TrendingFragment : BaseFragment() {
    override fun createViewBinding(
        inflater: LayoutInflater, container: ViewGroup?
    ): ViewBinding {
        return FragmentTrendingBinding.inflate(inflater, container, false)
    }
    
}