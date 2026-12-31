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
            val args = arguments
            val editId = args?.getInt(ARG_ID, 0) ?: 0
            val addMode = args?.getBoolean(ARG_ADD_MODE, false) ?: false
            dismissAllowingStateLoss()
            parentFragmentManager.setFragmentResult(
                RESULT_KEY,
                Bundle().apply {
                    putBoolean(ARG_ADD_MODE, addMode)
                    putInt(ARG_ID, editId)
                    putString(ARG_NAME, title)
                    putString(ARG_LINK, link)
                },
            )
        }
    }

    override fun onDestroyView() {
        binding.dialogEditCollectLinkEtTitle.hideSoftInput()
        binding.dialogEditCollectLinkEtLink.hideSoftInput()
        super.onDestroyView()
    }

    companion object {
        private const val TAG = "EditCollectLinkDialog"
        internal const val RESULT_KEY = "edit_collect_link_result"
        internal const val ARG_ADD_MODE = "arg_add_mode"
        internal const val ARG_ID = "arg_id"
        internal const val ARG_NAME = "arg_name"
        internal const val ARG_LINK = "arg_link"

        fun show(
            context: Context,
            data: CollectWebsiteModel,
        ) {
            EditCollectLinkDialog().apply {
                arguments = Bundle().apply {
                    putBoolean(ARG_ADD_MODE, false)
                    putInt(ARG_ID, data.id)
                    putString(ARG_NAME, data.name)
                    putString(ARG_LINK, data.link)
                }
            }.showSafely(context, TAG)
        }

        fun showAdd(context: Context) {
            EditCollectLinkDialog().apply {
                arguments = Bundle().apply {
                    putBoolean(ARG_ADD_MODE, true)
                }
            }.showSafely(context, TAG)
        }
    }
}
