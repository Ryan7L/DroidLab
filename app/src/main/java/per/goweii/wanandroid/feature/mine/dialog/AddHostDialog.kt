package per.goweii.wanandroid.feature.mine.dialog

import android.content.Context
import android.os.Bundle
import android.view.View
import per.goweii.wanandroid.ui.base.BaseBindingBottomSheetDialogFragment
import per.goweii.wanandroid.core.ext.showSafely
import per.goweii.wanandroid.core.util.InputMethodUtils
import per.goweii.wanandroid.databinding.DialogAddHostBinding

/**
 * 添加域名拦截规则底部弹层（[BaseBindingBottomSheetDialogFragment]，联合导航栏与软键盘安全区避让）。
 */
class AddHostDialog :
    BaseBindingBottomSheetDialogFragment<DialogAddHostBinding>(DialogAddHostBinding::inflate) {

    override val adjustForIme: Boolean = true

    private var onConfirm: ((String) -> Unit)? = null

    override fun initView(savedInstanceState: Bundle?) {
        binding.dialogAddHostEtHost.onFocusChangeListener = View.OnFocusChangeListener { _, hasFocus ->
            if (!hasFocus) {
                InputMethodUtils.hide(binding.dialogAddHostEtHost)
            }
        }
        binding.dialogAddHostTvNo.setOnClickListener {
            dismissAllowingStateLoss()
        }
        binding.dialogAddHostTvYes.setOnClickListener {
            val host = binding.dialogAddHostEtHost.text.toString()
            dismissAllowingStateLoss()
            onConfirm?.invoke(host)
        }
    }

    override fun onDestroyView() {
        InputMethodUtils.hide(binding.dialogAddHostEtHost)
        super.onDestroyView()
    }

    companion object {
        private const val TAG = "AddHostDialog"

        fun show(context: Context, onConfirm: (String) -> Unit) {
            AddHostDialog().apply {
                this.onConfirm = onConfirm
            }.showSafely(context, TAG)
        }
    }
}
