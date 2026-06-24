package com.ryan.wanandroid.ui.module.mine.ui.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.ryan.wanandroid.common.base.mvvm.ui.BaseMvvmFragment
import com.ryan.wanandroid.common.base.mvvm.vm.BaseViewModel
import com.ryan.devdroid.common.ext.viewBinding
import com.ryan.wanandroid.R
import com.ryan.wanandroid.databinding.FragmentHostInterruptBinding
import com.ryan.wanandroid.model.model.HostModel
import com.ryan.wanandroid.ui.adapter.HostInterruptAdapter
import com.ryan.devdroid.common.ui.dialog.AddHostDialog
import com.ryan.wanandroid.utils.RvScrollTopUtils
import com.ryan.wanandroid.utils.SettingUtils
import com.ryan.wanandroid.utils.utils.listener.OnClickListener2
import com.ryan.devdroid.common.ui.widget.BravhLoadMoreView

/**
 * 网址黑/白名单页面
 */
class HostInterruptFragment : BaseMvvmFragment(), RvScrollTopUtils.ScrollTop {

    enum class Mode { BLACK, WHITE }

    companion object {
        private const val ARG_MODE = "arg_mode"

        fun create(mode: Mode) = HostInterruptFragment().apply {
            arguments = Bundle().apply { putSerializable(ARG_MODE, mode) }
        }
    }

    override val vb: FragmentHostInterruptBinding by viewBinding(FragmentHostInterruptBinding::inflate)
    override val vm: BaseViewModel by viewModels()

    private val mode: Mode by lazy {
        @Suppress("DEPRECATION")
        arguments?.getSerializable(ARG_MODE) as? Mode ?: Mode.BLACK
    }

    private lateinit var mAdapter: HostInterruptAdapter

    override fun initViews() {
        vb.rv.layoutManager = LinearLayoutManager(context)

        mAdapter = HostInterruptAdapter().apply {
            setLoadMoreView(BravhLoadMoreView())
            setOnItemChildClickListener { _, _, position -> remove(position) }
            setOnItemClickListener { _, _, position ->
                val item = data[position]
                item.enable = !item.enable
                notifyItemChanged(position)
            }
            setOnCheckedChangeListener { position, isChecked ->
                data[position].enable = isChecked
            }
        }

        val footer = LayoutInflater.from(context)
            .inflate(R.layout.rv_item_host_interrupt_footer, null)
        footer.setOnClickListener(object : OnClickListener2() {
            override fun onClick2(v: View) {
                AddHostDialog.show(context) { data ->
                    mAdapter.addData(HostModel(data, true))
                }
            }
        })
        mAdapter.addFooterView(footer)
        vb.rv.adapter = mAdapter
    }

    override fun loadData() {
        val list = when (mode) {
            Mode.BLACK -> SettingUtils.getInstance().hostBlackIntercept
            Mode.WHITE -> SettingUtils.getInstance().hostWhiteIntercept
        }
        mAdapter.setNewData(ArrayList(list))
    }

    override fun onDestroyView() {
        when (mode) {
            Mode.BLACK -> SettingUtils.getInstance().setHostBlackIntercept(mAdapter.data)
            Mode.WHITE -> SettingUtils.getInstance().setHostWhiteIntercept(mAdapter.data)
        }
        super.onDestroyView()
    }

    override fun scrollTop() {
        if (isAdded && !isDetached) RvScrollTopUtils.smoothScrollTop(vb.rv)
    }
}