package com.ryan.devdroid.ui.common.widget

import android.content.Context
import android.util.AttributeSet
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.withStyledAttributes
import androidx.core.view.isVisible
import com.ryan.wanandroid.R

class SettingItemView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : ConstraintLayout(context, attrs) {
    
    private val titleTv: TextView
    private val descTv: TextView
    private val valueTv: TextView
    
    private val switch: SwitchCompat
    private val enterBtn: ImageView
    
    private var onItemClickListener: (() -> Unit)? = null
    private var onItemLongClickListener: (() -> Unit)? = null
    private var onSwitchCheckedChangeListener: ((Boolean) -> Unit)? = null
    
    init {
        inflate(context, R.layout.item_setting, this)
        
        titleTv = findViewById(R.id.title)
        descTv = findViewById(R.id.desc)
        valueTv = findViewById(R.id.value)
        
        switch = findViewById(R.id.switchView)
        enterBtn = findViewById(R.id.enter)
        
        context.withStyledAttributes(
            attrs,
            R.styleable.SettingItemView
        ) {
            
            // --------------------------------------------------
            // Mode
            // --------------------------------------------------
            
            val enterMode = getBoolean(
                R.styleable.SettingItemView_enterMode,
                false
            )
            
            val switchMode = getBoolean(
                R.styleable.SettingItemView_switchMode,
                false
            )
            
            require(enterMode.xor(switchMode)) {
                "SettingItemView: enterMode and switchMode " +
                        "must have exactly one true"
            }
            
            // --------------------------------------------------
            // Title
            // --------------------------------------------------
            
            val title = getText(
                R.styleable.SettingItemView_title
            )
            
            require(!title.isNullOrBlank()) {
                "SettingItemView: title must not be null or empty"
            }
            
            titleTv.text = title

            valueTv.text = getText(
                R.styleable.SettingItemView_value
            ) ?: ""
            val desc = getText(
                R.styleable.SettingItemView_desc
            )
            descTv.isVisible = !desc.isNullOrBlank()
            if (!desc.isNullOrBlank()) {
                descTv.text = desc
            }

            if (enterMode) {
                // Enter 模式下默认显示 Enter
                val showEnter = getBoolean(
                    R.styleable.SettingItemView_showEnter,
                    true
                )
                enterBtn.isVisible = showEnter
                switch.isVisible = false
            } else {
                // Switch 模式
                enterBtn.isVisible = false
                switch.isVisible = true
                switch.isChecked = getBoolean(
                    R.styleable.SettingItemView_checked,
                    false
                )
            }
        }

        setOnClickListener {
            onItemClickListener?.invoke()
        }

        setOnLongClickListener {
            onItemLongClickListener?.invoke()
            true
        }
        switch.setOnCheckedChangeListener { _, checked ->
            onSwitchCheckedChangeListener?.invoke(checked)
        }
    }
    
    fun setOnItemClickListener(listener: (() -> Unit)?) {
        onItemClickListener = listener
    }
    fun setOnItemLongClickListener(listener: (() -> Unit)?) {
        onItemLongClickListener = listener
    }
    fun setOnSwitchCheckedChangeListener(
        listener: ((Boolean) -> Unit)?
    ) {
        onSwitchCheckedChangeListener = listener
    }
}