package com.ryan.wanandroid.feature.mine.adapter

import androidx.recyclerview.widget.DiffUtil
import com.ryan.wanandroid.domain.model.RecordModel

class RecordDiffCallback<T: RecordModel>: DiffUtil.ItemCallback<T>() {
    override fun areItemsTheSame(oldItem: T, newItem: T): Boolean {
        return oldItem.url == newItem.url
        
    }
    
    override fun areContentsTheSame(oldItem: T, newItem: T): Boolean {
        return oldItem == newItem
    }
}