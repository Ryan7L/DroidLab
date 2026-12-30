package per.goweii.wanandroid.feature.mine.dialog

import per.goweii.wanandroid.domain.model.wan.CollectWebsiteModel
import per.goweii.wanandroid.ui.base.BaseBindingBottomSheetDialogFragment
import android.content.Context
import android.view.View
import android.os.Bundle
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.ext.showSafely
import per.goweii.wanandroid.core.ext.setTextWithSelection
import per.goweii.wanandroid.core.ext.hideSoftInput
import per.goweii.wanandroid.databinding.DialogEditCollectLinkBinding
import per.goweii.wanandroid.ui.motion.bindInputMotion

/**
 * 编辑 / 新增收藏网址底部弹层（M3 BottomSheet 样式，保留软键盘安全区避让）。
 */
class EditCollectLinkDialog :
    BaseBindingBottomSheetDialogFragment<DialogEditCollectLinkBinding>(
        DialogEditCollectLinkBinding::inflate,
    ) {

    override val adjustForIme: Boolean = true

    private var onConfirm: ((name: String, link: String) -> Unit)? = null

    override fun initView(savedInstanceState: Bundle?) {
        val args = arguments
        val isAddMode = args?.getBoolean(ARG_ADD_MODE, false) ?: false
        val initialName = args?.getString(ARG_NAME).orEmpty()
        val initialLink = args?.getString(ARG_LINK).orEmpty()

        binding.dialogEditCollectLinkTvTitle.setText(
            if (isAddMode) R.string.col_add_link_title else R.string.edit_link_title,
        )
        binding.dialogEditCollectLinkEtTitle.setTextWithSelection(initialName)
        binding.dialogEditCollectLinkEtLink.setTextWithSelection(initialLink)

        binding.tilLink.bindInputMotion(viewLifecycleOwner)
        binding.tilTitle.bindInputMotion(viewLifecycleOwner)
        binding.dialogEditCollectLinkTvNo.setOnClickListener {
            dismissAllowingStateLoss()
        }
        binding.dialogEditCollectLinkTvYes.setOnClickListener {
            val title = binding.dialogEditCollectLinkEtTitle.text?.toString().orEmpty().trim()
            val link = binding.dialogEditCollectLinkEtLink.text?.toString().orEmpty().trim()
            dismissAllowingStateLoss()
            onConfirm?.invoke(title, link)
        }
    }

    override fun onDestroyView() {
        binding.dialogEditCollectLinkEtTitle.hideSoftInput()
        binding.dialogEditCollectLinkEtLink.hideSoftInput()
        super.onDestroyView()
    }

    companion object {
        private const val TAG = "EditCollectLinkDialog"
        private const val ARG_ADD_MODE = "arg_add_mode"
        private const val ARG_NAME = "arg_name"
        private const val ARG_LINK = "arg_link"

        fun show(
            context: Context,
            data: CollectWebsiteModel,
            onConfirm: (name: String, link: String) -> Unit,
        ) {
            EditCollectLinkDialog().apply {
                arguments = Bundle().apply {
                    putBoolean(ARG_ADD_MODE, false)
                    putString(ARG_NAME, data.name)
                    putString(ARG_LINK, data.link)
                }
                this.onConfirm = onConfirm
            }.showSafely(context, TAG)
        }

        fun showAdd(
            context: Context,
            onConfirm: (name: String, link: String) -> Unit,
        ) {
            EditCollectLinkDialog().apply {
                arguments = Bundle().apply {
                    putBoolean(ARG_ADD_MODE, true)
                }
                this.onConfirm = onConfirm
            }.showSafely(context, TAG)
        }
    }
}
