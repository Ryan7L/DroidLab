package com.crayon.droidlab.feature.main

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.viewbinding.ViewBinding
import com.crayon.droidlab.common.base.BaseFragment
import com.crayon.droidlab.databinding.FragmentMainBinding

class MainFragment : BaseFragment() {
    override fun createViewBinding(
        inflater: LayoutInflater, container: ViewGroup?
    ): ViewBinding {
        return FragmentMainBinding.inflate(inflater, container, false)
    }
}