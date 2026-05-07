package com.ryan.wanandroid.ui.adapter

import android.content.Context
import android.text.Html
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.chad.library.adapter4.BaseQuickAdapter
import com.chad.library.adapter4.viewholder.QuickViewHolder
import com.daimajia.swipe.SwipeLayout
import com.ryan.wanandroid.R
import com.ryan.wanandroid.model.entity.ReadingRecordEntity
import com.ryan.wanandroid.ui.adapter.diffcallback.ReadingRecordDiffCallback
import com.ryan.wanandroid.utils.ext.registerSwipeListener
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ReadingRecordAdapter: BaseQuickAdapter<ReadingRecordEntity, QuickViewHolder>(
    ReadingRecordDiffCallback()
) {
    
    private val simpleDateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
    
    private val openedSwipeLayoutList = mutableListOf<SwipeLayout>()
    override fun onAttachedToRecyclerView(recyclerView: RecyclerView) {
        super.onAttachedToRecyclerView(recyclerView)
        recyclerView.addOnScrollListener(object : RecyclerView.OnScrollListener(){
            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                super.onScrollStateChanged(recyclerView, newState)
                if (newState == RecyclerView.SCROLL_STATE_DRAGGING){
                    closeSwipeLayout(null)
                }
            }
        })
    }
    
    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int
    ): QuickViewHolder {
        return QuickViewHolder(R.layout.rv_item_read_record, parent)
    }
    
    override fun onBindViewHolder(
        holder: QuickViewHolder,
        position: Int,
        item: ReadingRecordEntity?
    ) {
        item?:return
        val sl = holder.getView<SwipeLayout>(R.id.sl)
        sl.registerSwipeListener(
            onOpen = {
                openedSwipeLayoutList.add(it)
            },
            onClose = {
                openedSwipeLayoutList.remove(it)
            }
        )
        holder.getView<TextView>(R.id.tv_title).text = if (item.title.isBlank()) item.link else
            Html.fromHtml(item.title, Html.FROM_HTML_MODE_LEGACY)
        val time = simpleDateFormat.format(Date(item.lastReadTime))
        holder.getView<TextView>(R.id.tv_time).text = time
        
    }
    fun closeSwipeLayout(layout: SwipeLayout?){
        openedSwipeLayoutList
            .filter { it.openStatus == SwipeLayout.Status.Open && it !== layout }
            .forEach { it.close() }
    }
}