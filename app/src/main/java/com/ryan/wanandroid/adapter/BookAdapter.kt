package com.ryan.wanandroid.adapter

import android.content.Context
import android.view.ViewGroup
import com.chad.library.adapter4.BaseQuickAdapter
import com.chad.library.adapter4.viewholder.QuickViewHolder
import com.ryan.wanandroid.R
import com.ryan.wanandroid.model.model.BookModel
import com.ryan.wanandroid.utils.ImageLoader

class BookAdapter: BaseQuickAdapter<BookModel, QuickViewHolder>() {
    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int
    ): QuickViewHolder {
        return QuickViewHolder(R.layout.rv_item_book,parent)
    }

    override fun onBindViewHolder(
        holder: QuickViewHolder,
        position: Int,
        item: BookModel?
    ) {
        ImageLoader.image(holder.getView(R.id.piv_img),item?.cover)
    }

}