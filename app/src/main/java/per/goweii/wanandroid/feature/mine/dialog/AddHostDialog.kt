package per.goweii.wanandroid.feature.mine.dialog

import android.content.Context
import per.goweii.wanandroid.ui.base.BaseBindingBottomSheetDialogFragment
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import per.goweii.wanandroid.core.ext.showSafely
import per.goweii.wanandroid.core.ext.hideSoftInput
import per.goweii.wanandroid.databinding.DialogAddHostBinding
import per.goweii.wanandroid.ui.motion.bindInputMotion

/**
 * 添加域名拦截规则底部弹层（M3 视觉重构版，联合导航栏与软键盘安全区避让）。
 */
class AddHostDialog :
    BaseBindingBottomSheetDialogFragment<DialogAddHostBinding>(DialogAddHostBinding::inflate) {

    override val adjustForIme: Boolean = true

    override fun initView(savedInstanceState: Bundle?) {
        binding.dialogAddHostEtHost.onFocusChangeListener = View.OnFocusChangeListener { _, hasFocus ->
            if (!hasFocus) {
                binding.dialogAddHostEtHost.hideSoftInput()
            }
        }
        binding.tilHost.bindInputMotion(viewLifecycleOwner)
        binding.dialogAddHostEtHost.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitAndDismiss()
                true
            } else {
                false
            }
        }
        binding.dialogAddHostTvNo.setOnClickListener {
            dismissAllowingStateLoss()
        }
        binding.dialogAddHostTvYes.setOnClickListener {
            submitAndDismiss()
        }
    }

    private fun submitAndDismiss() {
        val host = binding.dialogAddHostEtHost.text?.toString().orEmpty()
        dismissAllowingStateLoss()
        parentFragmentManager.setFragmentResult(
            RESULT_KEY,
            Bundle().apply {
                putString(ARG_RESULT_HOST, host)
                putInt(ARG_TAB, arguments?.getInt(ARG_TAB, 0) ?: 0)
            },
        )
    }

    override fun onDestroyView() {
        binding.dialogAddHostEtHost.hideSoftInput()
        super.onDestroyView()
    }

    companion object {
        private const val TAG = "AddHostDialog"
        internal const val RESULT_KEY = "add_host_dialog_result"
        internal const val ARG_RESULT_HOST = "host"
        internal const val ARG_TAB = "tab"

        fun show(context: Context, tabPosition: Int) {
            AddHostDialog().apply {
                arguments = Bundle().apply { putInt(ARG_TAB, tabPosition) }
            }.showSafely(context, TAG)
        }
    }
}
