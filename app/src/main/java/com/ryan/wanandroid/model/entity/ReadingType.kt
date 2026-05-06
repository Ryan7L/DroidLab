package com.ryan.wanandroid.model.entity

/**
 * 阅读类型
 *
 */
enum class ReadingType(val code: Int) {
    /**
     * 书籍的章节
     *
     */
    BOOK_CHAPTER(1),
    
    /**
     * 文章
     *
     */
    ARTICLE(2);
    companion object {
        
        fun fromCode(code: Int): ReadingType? {
            return entries.firstOrNull { it.code == code }
        }
    }
}