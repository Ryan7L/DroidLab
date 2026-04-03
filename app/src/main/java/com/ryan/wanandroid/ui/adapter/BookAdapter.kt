package com.ryan.wanandroid.ui.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import com.chad.library.adapter4.BaseQuickAdapter
import com.chad.library.adapter4.viewholder.QuickViewHolder
import com.ryan.wanandroid.R
import com.ryan.wanandroid.oldModel.model.BookBean
import com.ryan.wanandroid.utils.ImageLoader

class BookAdapter : BaseQuickAdapter<BookBean, QuickViewHolder>() {
    override fun onCreateViewHolder(
        context: Context, parent: ViewGroup, viewType: Int
    ): QuickViewHolder {
        return QuickViewHolder(
            LayoutInflater.from(context).inflate(R.layout.rv_item_book, parent, false)
        )
    }

    override fun onBindViewHolder(
        holder: QuickViewHolder, position: Int, item: BookBean?
    ) {
        ImageLoader.image(holder.getView(R.id.cover), item?.cover)
    }

}