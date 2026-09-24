package com.crayon.droidlab.feature.home

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.viewbinding.ViewBinding
import com.crayon.droidlab.common.base.BaseFragment
import com.crayon.droidlab.databinding.FragmentHomeBinding

class HomeFragment : BaseFragment() {
    override fun createViewBinding(
        inflater: LayoutInflater,
        container: ViewGroup?
    ): ViewBinding {
        return FragmentHomeBinding.inflate(inflater, container, false)
    }
}