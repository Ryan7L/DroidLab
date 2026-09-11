package com.ryan.devdroid.ui.common.dialog

import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.chad.library.adapter4.BaseQuickAdapter
import com.chad.library.adapter4.viewholder.QuickViewHolder
import com.ryan.devdroid.common.utils.DevResUtils
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.ext.gone
import com.ryan.wanandroid.common.ext.visible
import per.goweii.layer.core.Layer
import per.goweii.layer.core.ktx.cancelableOnClickKeyBack
import per.goweii.layer.core.ktx.onBindData
import per.goweii.layer.core.ktx.onClickToDismiss
import per.goweii.layer.core.ktx.onPostDismiss
import per.goweii.layer.core.ktx.onPreDismiss
import per.goweii.layer.core.widget.SwipeLayout
import per.goweii.layer.dialog.DialogLayer
import per.goweii.layer.dialog.ktx.backgroundDimDefault
import per.goweii.layer.dialog.ktx.cancelableOnTouchOutside
import per.goweii.layer.dialog.ktx.contentView
import per.goweii.layer.dialog.ktx.gravity
import per.goweii.layer.dialog.ktx.swipeDismiss

class DevListDialog private constructor(private val context: Context) {
    
    private var title: String? = null
    
    private var positiveText: String? = null
    
    private var negativeText: String? = null
    
    private var hideButtons = false
    
    private var onlyPositiveBtn = false
    
    private var cancelable = true
    
    private var onItemSelected: ((data: String, pos: Int) -> Unit)? = null
    
    private var onPreDismiss: ((data: String, pos: Int) -> Unit)? = null
    
    private var onPostDismiss: ((data: String, pos: Int) -> Unit)? = null
    
    private var dataList: List<String>? = null
    
    private var curSelectedPos = -1
    
    companion object {
        fun with(context: Context) = DevListDialog(context)
    }
    
    fun title(title: String) = apply {
        this.title = title
    }
    
    fun positiveText(str: String) = apply {
        this.positiveText = str
    }
    
    fun negativeText(str: String) = apply {
        this.negativeText = str
    }
    
    fun hideButtons(enable: Boolean) = apply {
        this.hideButtons = enable
    }
    
    fun onlyPositiveBtn(enable: Boolean) = apply {
        this.onlyPositiveBtn = enable
    }
    
    fun cancelable(enable: Boolean) = apply {
        this.cancelable = enable
    }
    
    fun data(list: List<String>) = apply {
        dataList = list
    }
    
    fun curSelectedPos(pos: Int) = apply {
        this.curSelectedPos = pos
    }
    
    fun onItemSelected(listener: (data: String, pos: Int) -> Unit) = apply {
        this.onItemSelected = listener
    }
    
    fun onPreDismiss(listener: (data: String, pos: Int) -> Unit) = apply {
        this.onPreDismiss = listener
    }
    
    fun onPostDismiss(listener: (data: String, pos: Int) -> Unit) = apply {
        this.onPostDismiss = listener
    }
    
    private fun getSelectedPair(): Pair<String, Int>? {
        val list = dataList ?: return null
        if (curSelectedPos !in list.indices) return null
        return list[curSelectedPos] to curSelectedPos
    }
    
    fun show() {
        DialogLayer(context).contentView(R.layout.dialog_dev_list).gravity(Gravity.BOTTOM)
            .backgroundDimDefault().swipeDismiss(SwipeLayout.Direction.BOTTOM)
            .cancelableOnTouchOutside(cancelable).cancelableOnClickKeyBack(cancelable).onBindData {
                initViews(this)
            }.onClickToDismiss(R.id.positiveBtn) {
                getSelectedPair()?.let { (data, pos) -> onItemSelected?.invoke(data, pos) }
            }.onClickToDismiss(R.id.negativeBtn).onPreDismiss {
                getSelectedPair()?.let { (data, pos) -> onPreDismiss?.invoke(data, pos) }
            }.onPostDismiss {
                getSelectedPair()?.let { (data, pos) -> onPostDismiss?.invoke(data, pos) }
            }.show()
    }
    
    private fun initViews(layer: Layer) {
        setupTitle(layer)
        setupButtons(layer)
        setupList(layer)
    }
    
    private fun setupTitle(layer: Layer) {
        val titleView = layer.requireViewById<TextView>(R.id.title)
        val divider1 = layer.requireViewById<View>(R.id.divider1)
        if (this.title.isNullOrBlank()) {
            titleView.gone()
            divider1.gone()
        } else {
            titleView.visible()
            titleView.text = this.title
            divider1.visible()
        }
    }
    
    private fun setupButtons(layer: Layer) {
        val btnContainer = layer.requireViewById<ViewGroup>(R.id.btnContainer)
        val positiveBtn = layer.requireViewById<TextView>(R.id.positiveBtn)
        val negativeBtn = layer.requireViewById<TextView>(R.id.negativeBtn)
        val divider2 = layer.requireViewById<View>(R.id.divider2)
        val divider3 = layer.requireViewById<View>(R.id.divider3)
        if (hideButtons) {
            divider2.gone()
            btnContainer.gone()
        } else {
            divider2.visible()
            btnContainer.visible()
            positiveBtn.visible()
            negativeBtn.isVisible = !onlyPositiveBtn
            divider3.isVisible = !onlyPositiveBtn
            positiveBtn.text = positiveText ?: context.getString(R.string.dialog_btn_yes)
            negativeBtn.text = negativeText ?: context.getString(R.string.dialog_btn_no)
        }
    }
    
    private fun setupList(layer: Layer) {
        val rv = layer.requireViewById<RecyclerView>(R.id.rv)
        rv.layoutManager = LinearLayoutManager(rv.context)
        val adapter = object : BaseQuickAdapter<String, TitleViewHolder>() {
            override fun onCreateViewHolder(
                context: Context, parent: ViewGroup, viewType: Int
            ): TitleViewHolder {
                return TitleViewHolder(parent)
            }
            
            override fun onBindViewHolder(holder: TitleViewHolder, position: Int, item: String?) {
                item ?: return
                holder.titleView.setTextColor(
                    DevResUtils.getThemeColor(
                        holder.itemView.context,
                        if (position == curSelectedPos) R.attr.colorTextMain
                        else R.attr.colorTextSurface
                    )
                )
                holder.titleView.text = item
            }
        }
        adapter.setOnItemClickListener { a, _, i ->
            curSelectedPos = i
            if (hideButtons) {
                getSelectedPair()?.let { (data, pos) -> onItemSelected?.invoke(data, pos) }
                layer.dismiss()
            }
        }
        adapter.submitList(dataList)
        rv.adapter = adapter
    }
    
    private class TitleViewHolder(parent: ViewGroup) :
        QuickViewHolder(R.layout.item_dev_list, parent) {
        val titleView: TextView = getView(R.id.title)
    }
}