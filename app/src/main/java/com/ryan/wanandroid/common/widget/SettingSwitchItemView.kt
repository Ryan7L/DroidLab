package com.ryan.wanandroid.common.widget

import android.content.Context
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.withStyledAttributes
import com.ryan.wanandroid.common.utils.ResUtils
import com.ryan.wanandroid.R

class SettingSwitchItemView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {
    
    private val titleView: TextView
    private val descriptionView: TextView
    private val switchView: SwitchCompat
    
    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        
        setPadding(
            dp(16), dp(14), dp(16), dp(14)
        )
        
        setBackgroundResource(
            R.drawable.selector_color_surface_state
        )
        
        val textContainer = LinearLayout(context).apply {
            orientation = VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            
            layoutParams = LayoutParams(
                0, LayoutParams.WRAP_CONTENT, 1f
            ).apply {
                marginEnd = dp(16)
            }
        }
        
        titleView = TextView(context).apply {
            isSingleLine = true
            ellipsize = android.text.TextUtils.TruncateAt.END
            
            setTextColor(
                ResUtils.getThemeColor(this, R.attr.colorTextSurface)
            )
            
           
            setTextSize(
                TypedValue.COMPLEX_UNIT_PX, resources.getDimension(
                R.dimen.text_content
            ))
        }
        
        descriptionView = TextView(context).apply {
            layoutParams = LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(5)
            }
            
            setTextColor(
                        ResUtils.getThemeColor(this,R.attr.colorTextThird)
            )
            setTextSize(
                TypedValue.COMPLEX_UNIT_PX, resources.getDimension(
                    R.dimen.text_notes
            ))
        }
        
        switchView = SwitchCompat(context).apply {
            layoutParams = LayoutParams(
                LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT
            )
        }
        
        textContainer.addView(titleView)
        textContainer.addView(descriptionView)
        
        addView(textContainer)
        addView(switchView)
        
        context.withStyledAttributes(
            attrs, R.styleable.SettingSwitchItemView
        ) {
            titleView.text = getText(
                R.styleable.SettingSwitchItemView_title
            )
            
            descriptionView.text = getText(
                R.styleable.SettingSwitchItemView_description
            )
            
            switchView.isChecked = getBoolean(
                R.styleable.SettingSwitchItemView_checked, false
            )
        }
    }
    
    var isChecked: Boolean
        get() = switchView.isChecked
        set(value) {
            switchView.isChecked = value
        }
    
    fun setOnCheckedChangeListener(
        listener: ((Boolean) -> Unit)?
    ) {
        switchView.setOnCheckedChangeListener { _, checked ->
            listener?.invoke(checked)
        }
    }
    
    fun setTitle(title: CharSequence?) {
        titleView.text = title
    }
    
    fun setDescription(description: CharSequence?) {
        descriptionView.text = description
    }
    
    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}