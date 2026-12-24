package per.goweii.wanandroid.ui.state

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import per.goweii.wanandroid.core.ext.gone
import per.goweii.wanandroid.core.ext.visible
import per.goweii.wanandroid.core.util.listener.OnClickListener2
import per.goweii.wanandroid.core.util.listener.SimpleListener
import per.goweii.wanandroid.R

/**
 * @author CuiZhen
 * @date 2019/5/25
 * GitHub: https://github.com/goweii
 */
class MultiStateUtils {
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
        fun toEmpty(view: MultiStateView, force: Boolean = false, icon: Int? = R.drawable.ic_empty, text: String? = view.context.getString(R.string.nothing)) {
            if (force || view.viewState != MultiStateView.ViewState.CONTENT) {
                view.viewState = MultiStateView.ViewState.EMPTY
            }
            view.getView(MultiStateView.ViewState.EMPTY)?.apply {
                val iv = findViewById<ImageView>(R.id.iv_empty)
                if (icon == null || icon <= 0) {
                    iv.setImageDrawable(ColorDrawable(Color.TRANSPARENT))
                    iv.gone()
                } else {
                    iv.setImageResource(icon)
                    iv.visible()
                }
                val tv = findViewById<TextView>(R.id.tv_empty)
                if (text.isNullOrEmpty()) {
                    tv.text = ""
                    tv.gone()
                } else {
                    tv.text = text
                    tv.visible()
                }
            }
        }

        @JvmStatic
        @JvmOverloads
        fun toError(view: MultiStateView, force: Boolean = false, icon: Int? = R.drawable.ic_error, text: String? = view.context.getString(R.string.how_did_it_go_wrong_again)) {
            if (force || view.viewState != MultiStateView.ViewState.CONTENT) {
                view.viewState = MultiStateView.ViewState.ERROR
            }
            view.getView(MultiStateView.ViewState.ERROR)?.apply {
                val iv = findViewById<ImageView>(R.id.iv_error)
                if (icon == null || icon <= 0) {
                    iv.setImageDrawable(ColorDrawable(Color.TRANSPARENT))
                    iv.gone()
                } else {
                    iv.setImageResource(icon)
                    iv.visible()
                }
                val tv = findViewById<TextView>(R.id.tv_error)
                if (text.isNullOrEmpty()) {
                    tv.text = ""
                    tv.gone()
                } else {
                    tv.text = text
                    tv.visible()
                }
            }
        }

        @JvmStatic
        fun toContent(view: MultiStateView) {
            view.viewState = MultiStateView.ViewState.CONTENT
        }

        @JvmStatic
        fun setEmptyAndErrorClick(view: MultiStateView, listener: SimpleListener) {
            setEmptyClick(view, listener)
            setErrorClick(view, listener)
        }

        @JvmStatic
        fun setEmptyClick(view: MultiStateView, listener: SimpleListener) {
            val empty = view.getView(MultiStateView.ViewState.EMPTY)
            empty?.setOnClickListener(object : OnClickListener2() {
                override fun onClick2(v: View) {
                    listener.onResult()
                }
            })
        }

        @JvmStatic
        fun setErrorClick(view: MultiStateView, listener: SimpleListener) {
            val error = view.getView(MultiStateView.ViewState.ERROR)
            error?.setOnClickListener(object : OnClickListener2() {
                override fun onClick2(v: View) {
                    listener.onResult()
                }
            })
        }

    }
}