package per.goweii.wanandroid.feature.mine.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import per.goweii.wanandroid.databinding.RvItemHostInterruptBinding
import per.goweii.wanandroid.databinding.RvItemHostInterruptFooterBinding
import per.goweii.wanandroid.feature.mine.model.InterceptHost

/**
 * 网页域名黑/白名单列表适配器（BRVAH 4 + ViewBinding）。
 */
class HostInterruptAdapter(
    private val onToggleEnable: (position: Int, enabled: Boolean) -> Unit,
    private val onDelete: (position: Int) -> Unit,
) : BaseQuickAdapter<InterceptHost, ViewBindingViewHolder<RvItemHostInterruptBinding>>() {

    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int,
    ): ViewBindingViewHolder<RvItemHostInterruptBinding> {
        val binding = RvItemHostInterruptBinding.inflate(LayoutInflater.from(context), parent, false)
        return ViewBindingViewHolder(binding)
    }

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<RvItemHostInterruptBinding>,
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
                b.scEnable.isChecked = !b.scEnable.isChecked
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
) : RecyclerView.Adapter<ViewBindingViewHolder<RvItemHostInterruptFooterBinding>>() {

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int,
    ): ViewBindingViewHolder<RvItemHostInterruptFooterBinding> {
        val binding = RvItemHostInterruptFooterBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false,
        )
        return ViewBindingViewHolder(binding)
    }

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<RvItemHostInterruptFooterBinding>,
        position: Int,
    ) {
        holder.binding.root.setOnClickListener { onAddClick() }
    }

    override fun getItemCount(): Int = 1
}
