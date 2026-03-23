package com.ryan.wanandroid.module.mine.fragment

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import com.chad.library.adapter.base.BaseQuickAdapter
import com.ryan.droidlab.core.base.BaseFragment
import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.droidlab.utils.listener.OnClickListener2
import com.ryan.droidlab.utils.listener.SimpleCallback
import com.ryan.wanandroid.R
import com.ryan.wanandroid.databinding.FragmentHostInterruptBinding
import com.ryan.wanandroid.module.mine.adapter.HostInterruptAdapter
import com.ryan.wanandroid.module.mine.dialog.AddHostDialog
import com.ryan.wanandroid.module.mine.model.HostEntity
import com.ryan.wanandroid.utils.RvScrollTopUtils
import com.ryan.wanandroid.utils.SettingUtils
import com.ryan.wanandroid.widget.BravhLoadMoreView

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
class HostBlackFragment : BaseFragment<BasePresenter<*>, FragmentHostInterruptBinding>(), RvScrollTopUtils.ScrollTop {

    companion object {
        fun create() = HostBlackFragment()
    }

    private lateinit var mAdapter: HostInterruptAdapter

    override fun initViewBinding(inflater: LayoutInflater, container: ViewGroup?) =
        FragmentHostInterruptBinding.inflate(inflater, container, false)

    override fun initPresenter(): BasePresenter<*>? = null

    override fun initView() {
        binding.rv.layoutManager = LinearLayoutManager(context)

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
            override fun onClick2(v: android.view.View) {
                AddHostDialog.show(context, object : SimpleCallback<String> {
                    override fun onResult(data: String) {
                        mAdapter.addData(HostEntity(data, true))
                    }
                })
            }
        })
        mAdapter.addFooterView(footer)

        binding.rv.adapter = mAdapter
    }

    override fun loadData() {
        val list = SettingUtils.getInstance().getHostBlackIntercept()
        mAdapter.setNewData(ArrayList(list))
    }

    override fun onVisible(isFirstVisible: Boolean) {
        super.onVisible(isFirstVisible)
    }

    override fun onInvisible() {
        super.onInvisible()
        SettingUtils.getInstance().setHostBlackIntercept(mAdapter.data)
    }

    override fun scrollTop() {
        if (isAdded && !isDetached) {
            RvScrollTopUtils.smoothScrollTop(binding.rv)
        }
    }
}