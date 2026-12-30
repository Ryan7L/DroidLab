package per.goweii.wanandroid.feature.mine.adapter

import per.goweii.wanandroid.core.web.policy.InterceptHost
import android.content.Context
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.databinding.ItemHostInterceptBinding
import per.goweii.wanandroid.databinding.ItemHostInterceptFooterBinding

/**
 * 网页域名黑/白名单列表适配器（M3 视觉重构版：BRVAH 4 + ViewBinding）。
 */
class HostInterceptAdapter(
    private val onToggleEnable: (position: Int, enabled: Boolean) -> Unit,
    private val onDelete: (position: Int) -> Unit,
) : BaseQuickAdapter<InterceptHost, ViewBindingViewHolder<ItemHostInterceptBinding>>() {

    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int,
    ): ViewBindingViewHolder<ItemHostInterceptBinding> {
        val binding = ItemHostInterceptBinding.inflate(LayoutInflater.from(context), parent, false)
        return ViewBindingViewHolder(binding)
    }

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<ItemHostInterceptBinding>,
        position: Int,
        item: InterceptHost?,
    ) {
        item ?: return
        val b = holder.binding
        b.scEnable.setOnCheckedChangeListener(null)
        b.scEnable.isChecked = item.enable
        b.tvHost.text = item.host
        b.ivDelete.isVisible = item.custom

        b.scEnable.setOnCheckedChangeListener { _, isChecked ->
            val pos = holder.bindingAdapterPosition
            if (pos != RecyclerView.NO_POSITION) {
                onToggleEnable(pos, isChecked)
            }
        }
        b.root.setOnClickListener {
            val pos = holder.bindingAdapterPosition
            if (pos != RecyclerView.NO_POSITION) {
                b.scEnable.toggle()
            }
        }
        b.ivDelete.setOnClickListener {
            val pos = holder.bindingAdapterPosition
            if (pos != RecyclerView.NO_POSITION) {
                onDelete(pos)
            }
        }
    }
}

/**
 * 域名列表底部「新增域名」页脚适配器（配合 [androidx.recyclerview.widget.ConcatAdapter] 使用）。
 */
class HostInterruptFooterAdapter(
    private val onAddClick: () -> Unit,
) : RecyclerView.Adapter<ViewBindingViewHolder<ItemHostInterceptFooterBinding>>() {

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int,
    ): ViewBindingViewHolder<ItemHostInterceptFooterBinding> {
        val binding = ItemHostInterceptFooterBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false,
        )
        return ViewBindingViewHolder(binding)
    }

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<ItemHostInterceptFooterBinding>,
        position: Int,
    ) {
        holder.binding.btnAddHost.setOnClickListener { onAddClick() }
    }

    override fun getItemCount(): Int = 1
}
