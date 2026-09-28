package com.ryan.wanandroid.common.widget

import android.content.Context
import android.content.res.TypedArray
import android.text.InputFilter
import android.text.InputFilter.LengthFilter
import android.text.Spanned
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatEditText
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.widget.RegexEditText.Companion.REGEX_MOBILE
import java.util.regex.Pattern

/**
 * 支持正则表达式输入过滤的 EditText。
 *
 * 可通过 XML 属性 [R.styleable.RegexEditText_inputRegex] 传入自定义正则，
 * 也可通过 [R.styleable.RegexEditText_regexType] 使用内置枚举类型，
 * 或在代码中调用 [setInputRegex] 动态设置。
 *
 * 该类同时实现了 [InputFilter]，在 [filter] 中拦截每次输入/删除操作，
 * 预拼接最终字符串后与正则匹配，不匹配则阻止该次变更。
 */
open class RegexEditText @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = R.attr.editTextStyle
) : AppCompatEditText(context, attrs, defStyleAttr), InputFilter {
    
    companion object {
        /** 手机号：必须以 1 开头，最多 11 位 */
        const val REGEX_MOBILE: String = "[1]\\d{0,10}"
        
        /** 中文字符（CJK 统一汉字区间 \u4e00-\u9fa5） */
        const val REGEX_CHINESE: String = "[\\u4e00-\\u9fa5]*"
        
        /** 英文字母（大写 + 小写） */
        const val REGEX_ENGLISH: String = "[a-zA-Z]*"
        
        /** 纯数字（0-9） */
        const val REGEX_NUMBER: String = "\\d*"
        
        /** 计数值：非 0 开头的正整数 */
        const val REGEX_COUNT: String = "[1-9]\\d*"
        
        /** 用户名：中文、英文字母、数字的任意组合 */
        const val REGEX_NAME: String = "[[\\u4e00-\\u9fa5]|[a-zA-Z]|\\d]*"
        
        /** 非空格字符：禁止输入任何空白符 */
        const val REGEX_NONNULL: String = "\\S+"
        
        /**
         * 密码：仅允许 ASCII 可见字符（英文字母、数字及常用英文符号）。
         * 注：原正则中存在一些冗余的转义，此处保持原样以兼容已有数据。
         */
        const val REGEX_PASSWORD: String =
            "[a-zA-Z|\\d|,|\\.|\\|?|!|:|/|@|\"|;|'|~|\\|\\(|\\)|<|>|\\|\\[|\\]|\\{|\\}|\\*|&|\\\\||`|#|\\$|%|\\^|_|\\|\\+|\\-|=]+"
    }
    
    /**
     * 当前生效的正则表达式，由 [setInputRegex] 编译后存储。
     * 为 null 时表示不做任何正则过滤。
     */
    private var pattern: Pattern? = null
    
    init {
        // 读取 XML 自定义属性
        val array: TypedArray = context.obtainStyledAttributes(attrs, R.styleable.RegexEditText)
        try {
            when {
                // 优先使用自定义正则字符串
                array.hasValue(R.styleable.RegexEditText_inputRegex) ->
                    setInputRegex(array.getString(R.styleable.RegexEditText_inputRegex))
                
                // 其次使用内置枚举类型
                array.hasValue(R.styleable.RegexEditText_regexType) ->
                    setInputRegex(
                        when (array.getInt(R.styleable.RegexEditText_regexType, 0)) {
                            0x01 -> REGEX_MOBILE
                            0x02 -> REGEX_CHINESE
                            0x03 -> REGEX_ENGLISH
                            0x04 -> REGEX_NUMBER
                            0x05 -> REGEX_COUNT
                            0x06 -> REGEX_NAME
                            0x07 -> REGEX_NONNULL
                            0x08 -> REGEX_PASSWORD
                            else -> null
                        }
                    )
            }
        } finally {
            // 无论如何都必须回收 TypedArray，避免内存泄漏
            array.recycle()
        }
        
        // 修复 RTL 布局下因 gravity 继承导致的文字对齐异常：
        // 当对齐方式仍为默认的 GRAVITY 模式时，强制切换为 VIEW_START，
        // 确保 RTL 语言（如阿拉伯语）下光标和文字从正确方向起始。
        if (textAlignment == TEXT_ALIGNMENT_GRAVITY) {
            textAlignment = TEXT_ALIGNMENT_VIEW_START
        }
    }
    
    // ----------------------------------------------------------------
    // InputType 便捷操作
    // ----------------------------------------------------------------
    
    /**
     * 判断当前 [inputType] 是否包含指定标记位。
     *
     * 示例：`hasInputType(InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)`
     */
    fun hasInputType(type: Int): Boolean = (inputType and type) != 0
    
    /**
     * 向 [inputType] 追加指定标记位（按位 OR）。
     */
    fun addInputType(type: Int) {
        inputType = inputType or type
    }
    
    /**
     * 从 [inputType] 中移除指定标记位（按位取反后 AND）。
     */
    fun removeInputType(type: Int) {
        inputType = inputType and type.inv()
    }
    
    // ----------------------------------------------------------------
    // 正则设置 / 查询
    // ----------------------------------------------------------------
    
    /**
     * 设置输入过滤的正则表达式。
     *
     * - 传入 null 或空字符串时，不会设置 pattern，
     *   但仍会执行 [addFilters]（此时 [filter] 内无正则匹配，相当于不过滤）。
     * - 建议优先使用伴生对象中的预定义常量。
     *
     * @param regex 正则字符串，例如 [REGEX_MOBILE]
     */
    fun setInputRegex(regex: String?) {
        if (!regex.isNullOrEmpty()) {
            pattern = Pattern.compile(regex)
        }
        // 将自身（InputFilter）追加进过滤链
        addFilters(this)
    }
    
    /**
     * 获取当前正则表达式字符串。
     *
     * @return 当前正则，未设置时返回 null
     */
    fun getInputRegex(): String? = pattern?.pattern()
    
    // ----------------------------------------------------------------
    // InputFilter 链管理
    // ----------------------------------------------------------------
    
    /**
     * 将新的 [InputFilter] 追加到现有过滤器链末尾。
     *
     * Android 原生的 [setFilters] 会直接替换整个数组，调用此方法可安全叠加过滤器，
     * 例如同时使用长度限制（[LengthFilter]）和正则过滤。
     *
     * @param filter 要追加的过滤器，为 null 时直接返回
     */
    fun addFilters(filter: InputFilter?) {
        filter ?: return
        // 在原有过滤器数组末尾追加新元素，避免覆盖已有过滤器（如 LengthFilter）
        val oldFilters = filters ?: emptyArray()
        super.setFilters(oldFilters + filter)
    }
    
    /**
     * 清空所有过滤规则（包括长度限制等外部设置的过滤器）。
     */
    fun clearFilters() {
        super.setFilters(emptyArray())
    }
    
    // ----------------------------------------------------------------
    // InputFilter 实现
    // ----------------------------------------------------------------
    
    /**
     * 核心过滤逻辑，由系统在每次文本变更前回调。
     *
     * 参数说明（与系统 [InputFilter.filter] 完全一致）：
     * @param source    本次输入/粘贴的新字符序列
     * @param start     [source] 中参与变更的起始索引（含）
     * @param end       [source] 中参与变更的结束索引（不含）
     * @param dest      变更前输入框的完整内容
     * @param destStart 将被替换的 [dest] 片段的起始索引（含）
     * @param destEnd   将被替换的 [dest] 片段的结束索引（不含）
     *
     * 返回值语义：
     * - 返回 [source]（原样）：接受本次变更
     * - 返回 `""`（空串）：拒绝本次变更（对于插入操作，即不插入任何字符）
     * - 对于删除操作拒绝时，返回被删除的原始片段（恢复现场）
     *
     * 算法思路：
     * 将 dest 中 destStart..destEnd 的片段替换为 source 的 start..end 部分，
     * 预拼接出操作后的完整字符串，再用正则整体匹配，不匹配则阻止变更。
     */
    override fun filter(
        source: CharSequence,
        start: Int,
        end: Int,
        dest: Spanned,
        destStart: Int,
        destEnd: Int
    ): CharSequence {
        // 未设置正则时，放行所有输入
        val p = pattern ?: return source
        
        // 预拼接操作后的完整字符串：
        //   prefix  = dest[0, destStart)           — 被替换片段左侧内容（保持不变）
        //   middle  = source[start, end)            — 本次新输入的内容
        //   suffix  = dest[destEnd, dest.length)    — 被替换片段右侧内容（保持不变）
        val destStr = dest.toString()
        val prefix = destStr.substring(0, destStart)
        val middle = source.subSequence(start, end)
        val suffix = destStr.substring(destEnd)
        val result = "$prefix$middle$suffix"
        
        // 用正则整体匹配预拼接结果
        if (p.matcher(result).matches()) {
            // 匹配成功，放行本次变更（返回原 source 片段，不做修改）
            return source
        }
        
        // 匹配失败，需要阻止本次变更：
        return if (destStart >= destEnd) {
            // 插入操作（destStart == destEnd 表示光标处插入，无区间被替换）：
            // 返回空串，表示不插入任何字符
            ""
        } else {
            // 删除/替换操作（destStart < destEnd 表示有选区被替换）：
            // 返回原被替换片段，相当于"撤销"本次删除，恢复原内容。
            // 特殊情况：result 为空串（全选删除）时允许清空，直接返回空串。
            if (result.isEmpty()) "" else destStr.substring(destStart, destEnd)
        }
    }
}