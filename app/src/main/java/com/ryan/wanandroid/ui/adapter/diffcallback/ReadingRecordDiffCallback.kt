package com.ryan.wanandroid.ui.adapter.diffcallback

import androidx.recyclerview.widget.DiffUtil
import com.ryan.wanandroid.model.entity.ReadingRecordEntity

class ReadingRecordDiffCallback : DiffUtil.ItemCallback<ReadingRecordEntity>() {

    override fun areItemsTheSame(
        oldItem: ReadingRecordEntity,
        newItem: ReadingRecordEntity
    ): Boolean {
        // 唯一标识
        return oldItem.link == newItem.link
    }

    override fun areContentsTheSame(
        oldItem: ReadingRecordEntity,
        newItem: ReadingRecordEntity
    ): Boolean {
        // 数据是否完全相同
        return oldItem == newItem
    }

    override fun getChangePayload(
        oldItem: ReadingRecordEntity,
        newItem: ReadingRecordEntity
    ): Any? {
        val payload = mutableSetOf<String>()

        if (oldItem.title != newItem.title) payload.add("title")
        if (oldItem.percent != newItem.percent) payload.add("progress")
        if (oldItem.lastReadTime != newItem.lastReadTime) payload.add("time")

        return if (payload.isEmpty()) null else payload
    }
}