package com.ryan.devdroid.ui.mine.adapter

import androidx.recyclerview.widget.DiffUtil
import com.ryan.devdroid.domain.model.BookmarkModel

class BookmarkDiffCallback: DiffUtil.ItemCallback<BookmarkModel>() {
    override fun areItemsTheSame(
        oldItem: BookmarkModel,
        newItem: BookmarkModel
    ): Boolean {
        return oldItem.url == newItem.url
    }
    
    override fun areContentsTheSame(
        oldItem: BookmarkModel,
        newItem: BookmarkModel
    ): Boolean {
       return oldItem == newItem
    }
}