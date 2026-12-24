package per.goweii.wanandroid.feature.mine.dialog

import android.content.Context
import android.os.Bundle
import android.view.View
import per.goweii.wanandroid.ui.base.BaseBindingBottomSheetDialogFragment
import per.goweii.wanandroid.domain.model.wan.CollectWebsiteModel
import per.goweii.wanandroid.core.ext.showSafely
import per.goweii.wanandroid.core.util.EditTextUtils
import per.goweii.wanandroid.core.util.InputMethodUtils
import per.goweii.wanandroid.databinding.DialogEditCollectLinkBinding

/**
 * 编辑收藏网址底部弹层（[BaseBindingBottomSheetDialogFragment]，联合系统导航栏与软键盘安全区避让）。
 */
class EditCollectLinkDialog :
    BaseBindingBottomSheetDialogFragment<DialogEditCollectLinkBinding>(
        DialogEditCollectLinkBinding::inflate,
    ) {

    override val adjustForIme: Boolean = true

    private var onConfirm: ((name: String, link: String) -> Unit)? = null

    override fun initView(savedInstanceState: Bundle?) {
        val args = arguments
        val initialName = args?.getString(ARG_NAME).orEmpty()
        val initialLink = args?.getString(ARG_LINK).orEmpty()

        EditTextUtils.setTextWithSelection(binding.dialogEditCollectLinkEtTitle, initialName)
        EditTextUtils.setTextWithSelection(binding.dialogEditCollectLinkEtLink, initialLink)

        val focusListener = View.OnFocusChangeListener { _, _ ->
            if (!binding.dialogEditCollectLinkEtTitle.isFocused &&
                !binding.dialogEditCollectLinkEtLink.isFocused
            ) {
                InputMethodUtils.hide(binding.dialogEditCollectLinkEtTitle)
                InputMethodUtils.hide(binding.dialogEditCollectLinkEtLink)
            }
        }
        binding.dialogEditCollectLinkEtTitle.onFocusChangeListener = focusListener
        binding.dialogEditCollectLinkEtLink.onFocusChangeListener = focusListener

        binding.dialogEditCollectLinkTvNo.setOnClickListener {
            dismissAllowingStateLoss()
        }
        binding.dialogEditCollectLinkTvYes.setOnClickListener {
            val title = binding.dialogEditCollectLinkEtTitle.text.toString()
            val link = binding.dialogEditCollectLinkEtLink.text.toString()
            dismissAllowingStateLoss()
            onConfirm?.invoke(title, link)
        }
    }

    override fun onDestroyView() {
        InputMethodUtils.hide(binding.dialogEditCollectLinkEtTitle)
        InputMethodUtils.hide(binding.dialogEditCollectLinkEtLink)
        super.onDestroyView()
    }

    companion object {
        private const val TAG = "EditCollectLinkDialog"
        private const val ARG_NAME = "arg_name"
        private const val ARG_LINK = "arg_link"

        fun show(
            context: Context,
            data: CollectWebsiteModel,
            onConfirm: (name: String, link: String) -> Unit,
        ) {
            EditCollectLinkDialog().apply {
                arguments = Bundle().apply {
                    putString(ARG_NAME, data.name)
                    putString(ARG_LINK, data.link)
                }
                this.onConfirm = onConfirm
            }.showSafely(context, TAG)
        }
    }
}
