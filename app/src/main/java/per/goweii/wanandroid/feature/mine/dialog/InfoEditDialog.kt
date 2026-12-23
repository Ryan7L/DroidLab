package per.goweii.wanandroid.feature.mine.dialog

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.TextView
import per.goweii.anylayer.AnyLayer
import per.goweii.anylayer.Layer
import per.goweii.anylayer.widget.SwipeLayout
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.util.InputMethodUtils

/**
 * 通用单/多行文本输入底部弹窗（用于 AI API Key 等配置编辑）。
 */
class InfoEditDialog private constructor(
    private val context: Context,
) {
    private var title: String? = null
    private var hint: String? = null
    private var text: String? = null
    private var lines: Int = 1

    fun title(title: String?): InfoEditDialog = apply { this.title = title }

    fun hint(hint: String?): InfoEditDialog = apply { this.hint = hint }

    fun text(text: String?): InfoEditDialog = apply { this.text = text }

    fun lines(lines: Int): InfoEditDialog = apply { this.lines = lines }

    fun show(onConfirm: (String) -> Unit) {
        AnyLayer.dialog(context)
            .setContentView(R.layout.dialog_info_edit)
            .setSwipeDismiss(SwipeLayout.Direction.BOTTOM)
            .addSoftInputCompat(true)
            .setBackgroundDimDefault()
            .setCancelableOnClickKeyBack(true)
            .setCancelableOnTouchOutside(true)
            .setGravity(Gravity.BOTTOM)
            .addOnBindDataListener { layer ->
                if (!title.isNullOrEmpty()) {
                    layer.requireView<TextView>(R.id.dialog_info_edit_tv_title).text = title
                }
                val etInput = layer.requireView<EditText>(R.id.dialog_info_edit_et_input)
                if (lines > 0) {
                    etInput.setLines(lines)
                }
                if (!hint.isNullOrEmpty() || !text.isNullOrEmpty()) {
                    etInput.setText(text)
                    etInput.hint = hint
                }
            }
            .addOnVisibleChangeListener(object : Layer.OnVisibleChangedListener {
                override fun onShow(layer: Layer) {
                    val etInput = layer.requireView<EditText>(R.id.dialog_info_edit_et_input)
                    etInput.onFocusChangeListener = View.OnFocusChangeListener { _, _ ->
                        if (!etInput.isFocused) {
                            InputMethodUtils.hide(etInput)
                        }
                    }
                }

                override fun onDismiss(layer: Layer) {
                    val etInput = layer.requireView<EditText>(R.id.dialog_info_edit_et_input)
                    InputMethodUtils.hide(etInput)
                }
            })
            .addOnClickToDismissListener(R.id.dialog_info_edit_tv_no)
            .addOnClickToDismissListener({ layer, _ ->
                val etInput = layer.requireView<EditText>(R.id.dialog_info_edit_et_input)
                onConfirm(etInput.text.toString())
            }, R.id.dialog_info_edit_tv_yes)
            .show()
    }

    companion object {
        fun with(context: Context): InfoEditDialog = InfoEditDialog(context)
    }
}
