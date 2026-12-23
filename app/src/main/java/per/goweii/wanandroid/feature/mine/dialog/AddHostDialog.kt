package per.goweii.wanandroid.feature.mine.dialog

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.EditText
import per.goweii.anylayer.AnyLayer
import per.goweii.anylayer.Layer
import per.goweii.anylayer.widget.SwipeLayout
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.util.InputMethodUtils

/**
 * 添加域名拦截规则底部弹窗。
 */
object AddHostDialog {

    fun show(context: Context, onConfirm: (String) -> Unit) {
        AnyLayer.dialog(context)
            .setContentView(R.layout.dialog_add_host)
            .addSoftInputCompat(true, R.id.dialog_add_host_et_host)
            .setSwipeDismiss(SwipeLayout.Direction.BOTTOM)
            .setBackgroundDimDefault()
            .setCancelableOnClickKeyBack(true)
            .setCancelableOnTouchOutside(true)
            .setGravity(Gravity.BOTTOM)
            .addOnVisibleChangeListener(object : Layer.OnVisibleChangedListener {
                override fun onShow(layer: Layer) {
                    val etHost = layer.requireView<EditText>(R.id.dialog_add_host_et_host)
                    etHost.onFocusChangeListener = View.OnFocusChangeListener { _, _ ->
                        if (!etHost.isFocused) {
                            InputMethodUtils.hide(etHost)
                        }
                    }
                }

                override fun onDismiss(layer: Layer) {
                    val etHost = layer.requireView<EditText>(R.id.dialog_add_host_et_host)
                    InputMethodUtils.hide(etHost)
                }
            })
            .addOnClickToDismissListener(R.id.dialog_add_host_tv_no)
            .addOnClickToDismissListener({ layer, _ ->
                val etHost = layer.requireView<EditText>(R.id.dialog_add_host_et_host)
                onConfirm(etHost.text.toString())
            }, R.id.dialog_add_host_tv_yes)
            .show()
    }
}
