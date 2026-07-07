package com.ryan.devdroid.ui.mine.adapter

import android.content.Context
import android.text.Html
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.chad.library.adapter4.BaseQuickAdapter
import com.chad.library.adapter4.viewholder.QuickViewHolder
import com.daimajia.swipe.SwipeLayout
import com.ryan.devdroid.common.ext.setSwipeListener
import com.ryan.devdroid.domain.model.ReadingRecordModel
import com.ryan.wanandroid.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ReadingRecordAdapter : BaseQuickAdapter<ReadingRecordModel, QuickViewHolder>(
    ReadingRecordDiffCallback()
) {
    /**
     * 用于格式化收藏时间的显示文案。
     * 作为 Adapter 的成员属性只创建一次，避免每次 onBindViewHolder 都重新分配实例；
     * SimpleDateFormat 本身线程不安全，但这里只在主线程（RecyclerView 绑定视图）调用，
     * 不存在跨线程共享的问题，无需额外加锁。
     */
    private val dateFormatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA)
    
    /**
     * 当前处于展开状态的侧滑项列表，用于实现"同一时刻只允许一项展开"的交互效果。
     */
    private val openedSwipeLayoutList = arrayListOf<SwipeLayout>()
    
    override fun onCreateViewHolder(
        context: Context, parent: ViewGroup, viewType: Int
    ): QuickViewHolder {
        val inflater = LayoutInflater.from(context)
        return QuickViewHolder(inflater.inflate(R.layout.rv_item_bookmark, parent, false))
    }
    
    override fun onBindViewHolder(
        holder: QuickViewHolder, position: Int, item: ReadingRecordModel?
    ) {
        item ?: return
        
        bindSwipeInteraction(holder)
        bindContent(holder, item)
    }
    
    /**
     * 绑定侧滑交互：展开时关闭其它已展开项，维护 openedSwipeLayoutList 的增删。
     */
    private fun bindSwipeInteraction(holder: QuickViewHolder) {
        val swipeLayout = holder.getView<SwipeLayout>(R.id.swipeLayout)
        swipeLayout.setSwipeListener(
            onStartOpen = { closeAllExcept(it) },
            onOpen = { openedSwipeLayoutList.add(it) },
            onClose = { openedSwipeLayoutList.remove(it) })
    }
    
    /**
     * 绑定标题和时间文案。
     *
     * 标题统一走 Html.fromHtml 解析一次，把可能存在的 HTML 转义字符
     * （比如接口返回里常见的 &amp;、&lt; 等）还原成对应的实际字符再展示，
     * 而不是原样显示转义后的文本。
     */
    private fun bindContent(holder: QuickViewHolder, item: ReadingRecordModel) {
        val title = Html.fromHtml(item.title, Html.FROM_HTML_MODE_LEGACY)
        holder.getView<TextView>(R.id.titleTv).text = title
        
        val time = dateFormatter.format(Date(item.time))
        holder.getView<TextView>(R.id.timeTv).text = time
    }
    
    /**
     * 关闭除 except 之外所有已展开的侧滑项。
     * except 为 null 时表示关闭全部（比如列表开始滚动时的场景）。
     */
    fun closeAllExcept(except: SwipeLayout?) {
        for (swipeLayout in openedSwipeLayoutList) {
            if (swipeLayout == except) {
                continue
            }
            if (swipeLayout.getOpenStatus() != SwipeLayout.Status.Open) {
                continue
            }
            swipeLayout.close()
        }
    }
    
    override fun onAttachedToRecyclerView(recyclerView: RecyclerView) {
        super.onAttachedToRecyclerView(recyclerView)
        recyclerView.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                super.onScrollStateChanged(recyclerView, newState)
                // 列表开始被手指拖动滚动时，主动收起所有展开项，
                // 避免滑动列表的同时侧滑菜单还停留在展开状态造成误触/视觉干扰
                if (newState == RecyclerView.SCROLL_STATE_DRAGGING) {
                    closeAllExcept(null)
                }
            }
        })
    }
}