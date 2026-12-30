package per.goweii.wanandroid.feature.mine.adapter

import java.util.Locale
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import android.content.Context
import android.view.View
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.l10n.L10nManager
import per.goweii.wanandroid.databinding.ItemLanguageBinding

data class LanguageItem(
    val locale: Locale?,
)

/**
 * 应用语言选择列表适配器（M3 视觉重构版：BRVAH 4 + ViewBinding）。
 */
class LanguageAdapter(
    private val appLocale: Locale?,
    private val sysLocale: Locale?,
) : BaseQuickAdapter<LanguageItem, ViewBindingViewHolder<ItemLanguageBinding>>(LanguageDiffCallback) {

    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int,
    ): ViewBindingViewHolder<ItemLanguageBinding> {
        val binding = ItemLanguageBinding.inflate(LayoutInflater.from(context), parent, false)
        return ViewBindingViewHolder(binding)
    }

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<ItemLanguageBinding>,
        position: Int,
        item: LanguageItem?,
    ) {
        item ?: return
        val b = holder.binding
        val locale = item.locale
        if (locale == null) {
            b.tvTitle.setText(R.string.follow_the_system)
            if (sysLocale == null) {
                b.tvSubtitle.isVisible = false
            } else {
                b.tvSubtitle.isVisible = true
                b.tvSubtitle.text = L10nManager.getNativeDisplayName(sysLocale)
            }
            b.rbChecked.isChecked = appLocale == null
        } else {
            b.tvTitle.text = L10nManager.getDisplayName(locale)
            b.tvSubtitle.isVisible = true
            b.tvSubtitle.text = L10nManager.getNativeDisplayName(locale)
            b.rbChecked.isChecked = L10nManager.isSameLocale(locale, appLocale)
        }
        b.vDivider.isVisible = position < items.lastIndex
    }

    private object LanguageDiffCallback : DiffUtil.ItemCallback<LanguageItem>() {
        override fun areItemsTheSame(oldItem: LanguageItem, newItem: LanguageItem): Boolean =
            oldItem.locale?.toLanguageTag() == newItem.locale?.toLanguageTag()

        override fun areContentsTheSame(oldItem: LanguageItem, newItem: LanguageItem): Boolean =
            areItemsTheSame(oldItem, newItem)
    }
}
