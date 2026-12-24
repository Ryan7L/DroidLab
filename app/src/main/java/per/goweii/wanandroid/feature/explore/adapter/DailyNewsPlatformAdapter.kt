package per.goweii.wanandroid.feature.explore.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isInvisible
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import per.goweii.wanandroid.databinding.RvItemChoiceDailyNewsPlatformBinding
import per.goweii.wanandroid.feature.explore.DailyNewsPlatform

/**
 * 发现页平台选择弹窗列表适配器（BRVAH 4 + ViewBinding）。
 */
class DailyNewsPlatformAdapter(
    platforms: List<DailyNewsPlatform>,
    private val selectedPlatform: DailyNewsPlatform,
    private val onPlatformClick: (DailyNewsPlatform) -> Unit,
) : BaseQuickAdapter<DailyNewsPlatform, ViewBindingViewHolder<RvItemChoiceDailyNewsPlatformBinding>>(platforms) {

    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int,
    ): ViewBindingViewHolder<RvItemChoiceDailyNewsPlatformBinding> =
        ViewBindingViewHolder(
            RvItemChoiceDailyNewsPlatformBinding.inflate(LayoutInflater.from(context), parent, false),
        )

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<RvItemChoiceDailyNewsPlatformBinding>,
        position: Int,
        item: DailyNewsPlatform?,
    ) {
        item ?: return
        val b = holder.binding
        b.rvItemChoiceDailyNewsPlatformTvTitle.text = item.platformName
        b.rvItemChoiceDailyNewsPlatformTvSubtitle.text = item.contentCategory
        b.rvItemChoiceDailyNewsPlatformIcCheck.isInvisible = item != selectedPlatform
        holder.itemView.setOnClickListener { onPlatformClick(item) }
    }
}
