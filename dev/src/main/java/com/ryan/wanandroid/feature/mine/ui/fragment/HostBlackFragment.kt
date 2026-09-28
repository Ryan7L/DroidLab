package com.ryan.wanandroid.feature.mine.ui.fragment

import android.view.LayoutInflater
import android.view.View
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.ext.viewBinding
import com.ryan.wanandroid.common.utils.ScrollTop
import com.ryan.wanandroid.common.utils.SettingUtils
import com.ryan.wanandroid.common.utils.listener.OnClickListener2
import com.ryan.wanandroid.common.utils.listener.SimpleCallback
import com.ryan.wanandroid.common.utils.smoothScrollTop
import com.ryan.wanandroid.common.widget.BravhLoadMoreView
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmFragment
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.databinding.FragmentHostInterruptBinding
import com.ryan.wanandroid.feature.mine.adapter.HostInterruptAdapter
import com.ryan.wanandroid.feature.mine.dialog.AddHostDialog
import com.ryan.wanandroid.model.HostEntity

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
class HostBlackFragment : BaseMvvmFragment(), ScrollTop {

    override val vb: FragmentHostInterruptBinding by viewBinding(FragmentHostInterruptBinding::inflate)

    override val vm: BaseViewModel by viewModels()

    companion object {
        fun create() = HostBlackFragment()
    }

    private lateinit var mAdapter: HostInterruptAdapter


    override fun initViews() {
        vb.rv.layoutManager = LinearLayoutManager(context)

        mAdapter = HostInterruptAdapter().apply {
            setLoadMoreView(BravhLoadMoreView())
            setOnItemChildClickListener { _, _, position ->
                remove(position)
            }
            setOnItemClickListener { _, _, position ->
                val item = data[position]
                item.setEnable(!item.isEnable)
                notifyItemChanged(position)
            }
            setOnCheckedChangeListener(object : HostInterruptAdapter.OnCheckedChangeListener {
                override fun onCheckedChanged(position: Int, isChecked: Boolean) {
                    data[position].setEnable(isChecked)
                }
            })
        }

        val footer = LayoutInflater.from(context).inflate(R.layout.rv_item_host_interrupt_footer, null)
        footer.setOnClickListener(object : OnClickListener2() {
            override fun onClick2(v: View) {
                AddHostDialog.show(context, object : SimpleCallback<String> {
                    override fun onResult(data: String) {
                        mAdapter.addData(HostEntity(data, true))
                    }
                })
            }
        })
        mAdapter.addFooterView(footer)

        vb.rv.adapter = mAdapter
    }

    override fun loadData() {
        val list = SettingUtils.getInstance().hostBlackIntercept
        mAdapter.setNewData(ArrayList(list))
    }

    override fun onDestroyView() {
        SettingUtils.getInstance().setHostBlackIntercept(mAdapter.data)
        super.onDestroyView()
    }



    override fun scrollTop() {
        if (isAdded && !isDetached) {
            vb.rv.smoothScrollTop()
        }
    }
}