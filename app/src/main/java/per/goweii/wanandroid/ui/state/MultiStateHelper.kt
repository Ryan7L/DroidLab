package per.goweii.wanandroid.ui.state

import android.graphics.Color
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.core.graphics.drawable.toDrawable
import androidx.core.view.isGone
import androidx.core.view.isVisible
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.ext.setOnDebouncedClickListener

/**
 * 多状态缺省页工具类：兼容旧版状态布局与 M3 隔离状态布局（自动识别 M3 布局插画与重试按钮）。
 */
class MultiStateHelper {
    companion object {

        @JvmStatic
        fun isContent(view: MultiStateView): Boolean {
            return view.viewState == MultiStateView.ViewState.CONTENT
        }

        @JvmStatic
        fun toLoading(view: MultiStateView) {
            view.viewState = MultiStateView.ViewState.LOADING
        }

        @JvmStatic
        @JvmOverloads
        fun toEmpty(
            view: MultiStateView,
            force: Boolean = false,
            icon: Int? = R.drawable.ic_empty,
            text: String? = view.context.getString(R.string.nothing),
        ) {
            if (force || view.viewState != MultiStateView.ViewState.CONTENT) {
                view.viewState = MultiStateView.ViewState.EMPTY
            }
            view.getView(MultiStateView.ViewState.EMPTY)?.apply {
                val iv = findViewById<ImageView>(R.id.iv_empty)
                if (icon == null || icon <= 0) {
                    iv.setImageDrawable(Color.TRANSPARENT.toDrawable())
                    iv.isGone = true
                } else {
                    iv.setImageResource(icon)
                    iv.isVisible = true
                }
                val tv = findViewById<TextView>(R.id.tv_empty)
                if (text.isNullOrEmpty()) {
                    tv.text = ""
                    tv.isGone = true
                } else {
                    tv.text = text
                    tv.isVisible = true
                }
            }
        }

        @JvmStatic
        @JvmOverloads
        fun toError(
            view: MultiStateView,
            force: Boolean = false,
            icon: Int? = R.drawable.ic_error,
            text: String? = view.context.getString(R.string.how_did_it_go_wrong_again),
        ) {
            if (force || view.viewState != MultiStateView.ViewState.CONTENT) {
                view.viewState = MultiStateView.ViewState.ERROR
            }
            view.getView(MultiStateView.ViewState.ERROR)?.apply {
                val iv = findViewById<ImageView>(R.id.iv_error)
                if (icon == null || icon <= 0) {
                    iv.setImageDrawable(Color.TRANSPARENT.toDrawable())
                    iv.isGone = true
                } else {
                    iv.setImageResource(icon)
                    iv.isVisible = true
                }
                val tv = findViewById<TextView>(R.id.tv_error)
                if (text.isNullOrEmpty()) {
                    tv.text = ""
                    tv.isGone = true
                } else {
                    tv.text = text
                    tv.isVisible = true
                }
            }
        }

        @JvmStatic
        fun toContent(view: MultiStateView) {
            view.viewState = MultiStateView.ViewState.CONTENT
        }

        @JvmStatic
        fun setEmptyAndErrorClick(view: MultiStateView, listener: () -> Unit) {
            setEmptyClick(view, listener)
            setErrorClick(view, listener)
        }

        @JvmStatic
        fun setEmptyClick(view: MultiStateView, listener: () -> Unit) {
            bindStateClick(view.getView(MultiStateView.ViewState.EMPTY), listener)
        }

        @JvmStatic
        fun setErrorClick(view: MultiStateView, listener: () -> Unit) {
            bindStateClick(view.getView(MultiStateView.ViewState.ERROR), listener)
        }

        private fun bindStateClick(stateRoot: View?, listener: () -> Unit) {
            stateRoot ?: return
            stateRoot.setOnDebouncedClickListener { listener() }
            stateRoot.findViewById<View>(R.id.btn_state_action)
                ?.setOnDebouncedClickListener { listener() }
        }
    }
}
