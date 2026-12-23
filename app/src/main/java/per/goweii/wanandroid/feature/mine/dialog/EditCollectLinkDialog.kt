package per.goweii.wanandroid.feature.mine.dialog

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.EditText
import per.goweii.anylayer.AnyLayer
import per.goweii.anylayer.Layer
import per.goweii.anylayer.widget.SwipeLayout
import per.goweii.refactory.domain.model.wan.CollectWebsiteModel
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.util.EditTextUtils
import per.goweii.wanandroid.core.util.InputMethodUtils

/**
 * 编辑收藏网址底部弹窗（完整保留 `dialog_edit_collect_link.xml` 样式与软键盘适配）。
 */
object EditCollectLinkDialog {

    fun show(
        context: Context,
        data: CollectWebsiteModel,
        onConfirm: (name: String, link: String) -> Unit,
    ) {
        AnyLayer.dialog(context)
            .setContentView(R.layout.dialog_edit_collect_link)
            .setSwipeDismiss(SwipeLayout.Direction.BOTTOM)
            .addSoftInputCompat(true, R.id.dialog_edit_collect_link_et_title)
            .addSoftInputCompat(true, R.id.dialog_edit_collect_link_et_link)
            .setBackgroundDimDefault()
            .setCancelableOnClickKeyBack(true)
            .setCancelableOnTouchOutside(true)
            .setGravity(Gravity.BOTTOM)
            .addOnBindDataListener { layer ->
                val etTitle = layer.requireView<EditText>(R.id.dialog_edit_collect_link_et_title)
                val etLink = layer.requireView<EditText>(R.id.dialog_edit_collect_link_et_link)
                EditTextUtils.setTextWithSelection(etTitle, data.name)
                EditTextUtils.setTextWithSelection(etLink, data.link)
            }
            .addOnVisibleChangeListener(object : Layer.OnVisibleChangedListener {
                override fun onShow(layer: Layer) {
                    val etTitle = layer.requireView<EditText>(R.id.dialog_edit_collect_link_et_title)
                    val etLink = layer.requireView<EditText>(R.id.dialog_edit_collect_link_et_link)
                    val listener = View.OnFocusChangeListener { _, _ ->
                        if (!etTitle.isFocused && !etLink.isFocused) {
                            InputMethodUtils.hide(etTitle)
                            InputMethodUtils.hide(etLink)
                        }
                    }
                    etTitle.onFocusChangeListener = listener
                    etLink.onFocusChangeListener = listener
                }

                override fun onDismiss(layer: Layer) {
                    val etTitle = layer.requireView<EditText>(R.id.dialog_edit_collect_link_et_title)
                    val etLink = layer.requireView<EditText>(R.id.dialog_edit_collect_link_et_link)
                    InputMethodUtils.hide(etTitle)
                    InputMethodUtils.hide(etLink)
                }
            })
            .addOnClickToDismissListener(R.id.dialog_edit_collect_link_tv_no)
            .addOnClickToDismissListener(
                { layer, _ ->
                    val etTitle = layer.requireView<EditText>(R.id.dialog_edit_collect_link_et_title)
                    val etLink = layer.requireView<EditText>(R.id.dialog_edit_collect_link_et_link)
                    onConfirm(etTitle.text.toString(), etLink.text.toString())
                },
                R.id.dialog_edit_collect_link_tv_yes,
            )
            .show()
    }
}
