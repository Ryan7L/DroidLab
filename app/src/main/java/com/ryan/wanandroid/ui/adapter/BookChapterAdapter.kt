package com.ryan.wanandroid.ui.adapter

import android.content.Context
import android.text.Html
import android.view.LayoutInflater
import android.view.ViewGroup
import com.chad.library.adapter4.BaseQuickAdapter
import com.chad.library.adapter4.viewholder.QuickViewHolder
import com.ryan.devdroid.common.utils.ResUtils
import com.ryan.wanandroid.R
import com.ryan.wanandroid.databinding.RvItemBookChapterBinding
import com.ryan.wanandroid.model.model.BookChapterModel
import com.ryan.wanandroid.utils.utils.ext.invisible
import com.ryan.wanandroid.utils.utils.ext.visible
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BookChapterAdapter :
    BaseQuickAdapter<BookChapterModel, BookChapterAdapter.BookChapterViewModel>() {
    private val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
    override fun onCreateViewHolder(
        context: Context, parent: ViewGroup, viewType: Int
    ): BookChapterViewModel {
        return BookChapterViewModel(RvItemBookChapterBinding.inflate(LayoutInflater.from(context)))
    }
    
    override fun onBindViewHolder(
        holder: BookChapterViewModel, position: Int, item: BookChapterModel?
    ) {
        item ?: return
        holder.bindItem(item)
    }
    
    inner class BookChapterViewModel(val binding: RvItemBookChapterBinding) :
        QuickViewHolder(binding.root) {
        fun bindItem(item: BookChapterModel) {
            binding.title.text = "${bindingAdapterPosition + 1}. ${
                Html.fromHtml(
                    item.articleModel.title, Html.FROM_HTML_MODE_LEGACY
                )
            }"
            if (item.time == 0L) {
                binding.state.apply {
                    visible()
                    setText(R.string.not_learned)
                    setTextColor(ResUtils.getThemeColor(binding.state, R.attr.colorTextThird))
                }
                binding.progress.progress = 0
                binding.progress.invisible()
                binding.time.invisible()
            } else {
                binding.state.visible()
                binding.time.visible()
                binding.time.text = sdf.format(Date(item.time))
                if (item.percent >= 0.98) {
                    binding.state.setText(R.string.already_learned)
                    binding.state.setTextColor(
                        ResUtils.getThemeColor(
                            binding.state,
                            R.attr.colorTextAccent
                        )
                    )
                    binding.progress.invisible()
                } else {
                    binding.state.visible()
                    val progress = (item.percent * 100).toInt()
                    binding.state.text =
                        binding.root.context.getString(R.string.learned_n_percent, progress)
                    binding.state.setTextColor(
                        ResUtils.getThemeColor(
                            binding.state,
                            R.attr.colorTextMain
                        )
                    )
                    binding.progress.visible()
                }
                binding.progress.max = 10000
                binding.progress.progress = (item.percent * binding.progress.max).toInt()
            }
        }
    }
}