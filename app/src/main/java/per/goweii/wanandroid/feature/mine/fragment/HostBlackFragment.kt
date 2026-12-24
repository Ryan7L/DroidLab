package per.goweii.wanandroid.feature.mine.fragment

import android.os.Bundle
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.LinearLayoutManager
import per.goweii.wanandroid.ui.base.BaseBindingFragment
import per.goweii.wanandroid.databinding.FragmentHostInterruptBinding
import per.goweii.wanandroid.feature.mine.adapter.HostInterruptAdapter
import per.goweii.wanandroid.feature.mine.adapter.HostInterruptFooterAdapter
import per.goweii.wanandroid.feature.mine.dialog.AddHostDialog
import per.goweii.wanandroid.feature.mine.model.InterceptHost
import per.goweii.wanandroid.ui.util.RvScrollTopUtils
import per.goweii.wanandroid.core.config.SettingUtils

/**
 * 网页域名黑名单配置页（BRVAH 4 + ConcatAdapter 底部新增入口）。
 */
class HostBlackFragment :
    BaseBindingFragment<FragmentHostInterruptBinding>(FragmentHostInterruptBinding::inflate),
    RvScrollTopUtils.ScrollTop {

    private lateinit var adapter: HostInterruptAdapter

    override fun initView(savedInstanceState: Bundle?) {
        adapter = HostInterruptAdapter(
            onToggleEnable = { pos, enabled ->
                adapter.getItem(pos).enable = enabled
            },
            onDelete = { pos ->
                if (pos in 0 until adapter.items.size) {
                    adapter.removeAt(pos)
                }
            },
        )
        val footerAdapter = HostInterruptFooterAdapter {
            AddHostDialog.show(requireContext()) { host ->
                val trimmed = host.trim()
                if (trimmed.isNotEmpty()) {
                    adapter.add(InterceptHost(trimmed, true))
                }
            }
        }
        binding.rv.layoutManager = LinearLayoutManager(requireContext())
        binding.rv.adapter = ConcatAdapter(adapter, footerAdapter)
        adapter.submitList(SettingUtils.getInstance().hostBlackIntercept.toMutableList())
    }

    override fun onPause() {
        super.onPause()
        if (::adapter.isInitialized) {
            SettingUtils.getInstance().hostBlackIntercept = adapter.items.toList()
        }
    }

    override fun scrollTop() {
        if (isAdded && !isDetached) {
            RvScrollTopUtils.smoothScrollTop(binding.rv)
        }
    }

    companion object {
        @JvmStatic
        fun create(): HostBlackFragment = HostBlackFragment()
    }
}
