package per.goweii.wanandroid.feature.mine.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.l10n.L10nManager
import per.goweii.wanandroid.databinding.RvItemLanguageBinding
import java.util.Locale

data class LanguageItem(
    val locale: Locale?,
)

/**
 * 应用语言选择列表适配器（BRVAH 4 + ViewBinding）。
 */
class LanguageAdapter(
    private val appLocale: Locale?,
    private val sysLocale: Locale?,
) : BaseQuickAdapter<LanguageItem, ViewBindingViewHolder<RvItemLanguageBinding>>(LanguageDiffCallback) {

    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int,
    ): ViewBindingViewHolder<RvItemLanguageBinding> {
        val binding = RvItemLanguageBinding.inflate(LayoutInflater.from(context), parent, false)
        return ViewBindingViewHolder(binding)
    }

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<RvItemLanguageBinding>,
        position: Int,
        item: LanguageItem?,
    ) {
        item ?: return
        val b = holder.binding
        val locale = item.locale
        if (locale == null) {
            b.tvTitle.setText(R.string.follow_the_system)
            if (sysLocale == null) {
                b.tvSubtitle.visibility = View.INVISIBLE
            } else {
                b.tvSubtitle.visibility = View.VISIBLE
                b.tvSubtitle.text = L10nManager.getNativeDisplayName(sysLocale)
            }
            b.ivChecked.visibility = if (appLocale == null) View.VISIBLE else View.INVISIBLE
        } else {
            b.tvTitle.text = L10nManager.getDisplayName(locale)
            b.tvSubtitle.visibility = View.VISIBLE
            b.tvSubtitle.text = L10nManager.getNativeDisplayName(locale)
            b.ivChecked.visibility =
                if (L10nManager.isSameLocale(locale, appLocale)) View.VISIBLE else View.INVISIBLE
        }
    }

    private object LanguageDiffCallback : DiffUtil.ItemCallback<LanguageItem>() {
        override fun areItemsTheSame(oldItem: LanguageItem, newItem: LanguageItem): Boolean =
            oldItem.locale?.toLanguageTag() == newItem.locale?.toLanguageTag()

        override fun areContentsTheSame(oldItem: LanguageItem, newItem: LanguageItem): Boolean =
            areItemsTheSame(oldItem, newItem)
    }
}
