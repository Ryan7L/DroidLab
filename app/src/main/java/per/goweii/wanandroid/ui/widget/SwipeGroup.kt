package per.goweii.wanandroid.ui.widget

import java.util.WeakHashMap

/**
 * 列表侧滑单开协调器（无 Adapter / RecyclerView 强依赖，弱引用持有已注册行）。
 *
 * 将同一个 [SwipeGroup] 实例赋给每一行的 [NestedSwipeLayout.swipeGroup]，
 * 即可在任意一行开始拖开时自动收起其余已打开或正在展开的行。
 */
class SwipeGroup {

    private val layouts = WeakHashMap<NestedSwipeLayout, Unit>()

    internal fun register(layout: NestedSwipeLayout) {
        layouts[layout] = Unit
    }

    internal fun unregister(layout: NestedSwipeLayout) {
        layouts.remove(layout)
    }

    internal fun onOpening(opening: NestedSwipeLayout) {
        closeAll(except = opening, smooth = true)
    }

    fun closeAll(except: NestedSwipeLayout? = null, smooth: Boolean = true) {
        layouts.keys.toList().forEach { layout ->
            if ((layout !== except) && (layout.isOpen || layout.state == NestedSwipeLayout.State.DRAGGING)) {
                layout.close(smooth)
            }
        }
    }
}
