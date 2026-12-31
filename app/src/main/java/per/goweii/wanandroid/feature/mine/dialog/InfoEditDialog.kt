package per.goweii.wanandroid.feature.mine.dialog

import android.content.Context
import per.goweii.wanandroid.ui.base.BaseBindingBottomSheetDialogFragment
import android.os.Bundle
import android.view.View
import per.goweii.wanandroid.core.ext.showSafely
import per.goweii.wanandroid.core.ext.hideSoftInput
import per.goweii.wanandroid.databinding.DialogInfoEditBinding
import per.goweii.wanandroid.ui.motion.bindInputMotion

/**
 * 通用单/多行文本输入底部弹层构建器（M3 视觉重构版，用于 AI API Key 等配置编辑）。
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

    fun show() {
        InfoEditDialogFragment().apply {
            arguments = Bundle().apply {
                putString(ARG_TITLE, title)
                putString(ARG_HINT, hint)
                putString(ARG_TEXT, text)
                putInt(ARG_LINES, lines)
            }
        }.showSafely(context, TAG)
    }

    class InfoEditDialogFragment :
        BaseBindingBottomSheetDialogFragment<DialogInfoEditBinding>(DialogInfoEditBinding::inflate) {

            override val adjustForIme: Boolean = true

        override fun initView(savedInstanceState: Bundle?) {
            val args = arguments
            val title = args?.getString(ARG_TITLE)
            val hint = args?.getString(ARG_HINT)
            val text = args?.getString(ARG_TEXT)
            val lines = args?.getInt(ARG_LINES, 1) ?: 1

            if (!title.isNullOrEmpty()) {
                binding.dialogInfoEditTvTitle.text = title
            }
            if (lines > 0) {
                binding.dialogInfoEditEtInput.setLines(lines)
            }
            if (!hint.isNullOrEmpty() || !text.isNullOrEmpty()) {
                binding.dialogInfoEditEtInput.setText(text)
                binding.dialogInfoEditEtInput.hint = hint
            }

            binding.dialogInfoEditEtInput.onFocusChangeListener = View.OnFocusChangeListener { _, hasFocus ->
                if (!hasFocus) {
                    binding.dialogInfoEditEtInput.hideSoftInput()
                }
            }
            binding.tilInput.bindInputMotion(viewLifecycleOwner)
            binding.dialogInfoEditTvNo.setOnClickListener {
                dismissAllowingStateLoss()
            }
            binding.dialogInfoEditTvYes.setOnClickListener {
                val input = binding.dialogInfoEditEtInput.text?.toString().orEmpty()
                dismissAllowingStateLoss()
                parentFragmentManager.setFragmentResult(
                    RESULT_KEY,
                    Bundle().apply { putString(ARG_RESULT_INPUT, input) },
                )
            }
        }

        override fun onDestroyView() {
            binding.dialogInfoEditEtInput.hideSoftInput()
            super.onDestroyView()
        }
    }

    companion object {
        private const val TAG = "InfoEditDialogFragment"
        private const val ARG_TITLE = "arg_title"
        private const val ARG_HINT = "arg_hint"
        private const val ARG_TEXT = "arg_text"
        private const val ARG_LINES = "arg_lines"
        internal const val RESULT_KEY = "info_edit_dialog_result"
        internal const val ARG_RESULT_INPUT = "input"

        fun with(context: Context): InfoEditDialog = InfoEditDialog(context)
    }
}
