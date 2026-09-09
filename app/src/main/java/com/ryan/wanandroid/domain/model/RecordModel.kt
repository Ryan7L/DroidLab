package com.ryan.wanandroid.domain.model

/**
 * 阅读记录和书签的公共基类
 */
open class RecordModel(
    open val url: String,
    open val title: String,
    open val time: Long
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is RecordModel) return false
        return url == other.url && title == other.title && time == other.time
    }
    
    override fun hashCode(): Int {
        var result = url.hashCode()
        result = 31 * result + title.hashCode()
        result = 31 * result + time.hashCode()
        return result
    }
    
    override fun toString(): String = "RecordModel(url='$url', title='$title', time=$time)"
}