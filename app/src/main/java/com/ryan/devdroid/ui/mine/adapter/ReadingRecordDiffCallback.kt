package com.ryan.devdroid.ui.mine.adapter

import androidx.recyclerview.widget.DiffUtil
import com.ryan.devdroid.domain.model.ReadingRecordModel

class ReadingRecordDiffCallback : DiffUtil.ItemCallback<ReadingRecordModel>() {
    override fun areItemsTheSame(
        oldItem: ReadingRecordModel,
        newItem: ReadingRecordModel
    ): Boolean {
        return oldItem.url == newItem.url
    }

    override fun areContentsTheSame(
        oldItem: ReadingRecordModel,
        newItem: ReadingRecordModel
    ): Boolean {
        return oldItem == newItem
    }
}