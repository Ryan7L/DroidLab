package per.goweii.wanandroid.ui.dialog

import androidx.core.view.isGone
import android.content.Context
import android.content.DialogInterface
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.StringRes
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.ext.showSafely
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.databinding.DialogListBinding
import per.goweii.wanandroid.databinding.ItemDialogListBinding
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import per.goweii.wanandroid.ui.base.BaseBindingBottomSheetDialogFragment

/**
 * 底部单选列表弹窗构建器（M3 28dp 圆角 BottomSheet + 选中胶囊态 + Checkmark）。
 */
class ListDialog private constructor(
    private val context: Context,
) {
    private var onItemSelectedListener: OnItemSelectedListener? = null
    private var onDismissListener: OnDismissListener? = null
    private var title: CharSequence? = null
    private var yesText: CharSequence? = null
    private var noText: CharSequence? = null
    private var noBtn: Boolean = false
    private var singleBtnYes: Boolean = false
    private var cancelable: Boolean = true
    private val datas = mutableListOf<String>()
    private var currSelectPos: Int = -1

    fun title(title: CharSequence?): ListDialog = apply { this.title = title }

    fun title(@StringRes title: Int): ListDialog = apply { this.title = context.getString(title) }

    fun yesText(yesText: CharSequence?): ListDialog = apply { this.yesText = yesText }

    fun yesText(@StringRes yesText: Int): ListDialog = apply { this.yesText = context.getString(yesText) }

    fun noText(noText: CharSequence?): ListDialog = apply { this.noText = noText }

    fun noText(@StringRes noText: Int): ListDialog = apply { this.noText = context.getString(noText) }

    fun noBtn(): ListDialog = apply { noBtn = true }

    fun singleYesBtn(): ListDialog = apply { singleBtnYes = true }

    fun cancelable(cancelable: Boolean): ListDialog = apply { this.cancelable = cancelable }

    fun datas(datas: List<String>): ListDialog = apply { this.datas.addAll(datas) }

    fun datas(vararg datas: String): ListDialog = datas(datas.toList())

    fun currSelectPos(currSelectPos: Int): ListDialog = apply { this.currSelectPos = currSelectPos }

    fun onItemSelectedListener(listener: OnItemSelectedListener?): ListDialog = apply {
        this.onItemSelectedListener = listener
    }

    fun onDismissListener(listener: OnDismissListener?): ListDialog = apply {
        this.onDismissListener = listener
    }

    fun show() {
        val fragment = ListDialogFragment().apply {
            arguments = Bundle().apply {
                putString(ARG_TITLE, title?.toString())
                putString(ARG_YES_TEXT, yesText?.toString())
                putString(ARG_NO_TEXT, noText?.toString())
                putBoolean(ARG_NO_BTN, noBtn)
                putBoolean(ARG_SINGLE_BTN_YES, singleBtnYes)
                putBoolean(ARG_CANCELABLE, cancelable)
                putStringArrayList(ARG_DATAS, ArrayList(datas))
                putInt(ARG_SELECT_POS, currSelectPos)
            }
            this.onItemSelectedListener = this@ListDialog.onItemSelectedListener
            this.onDismissListener = this@ListDialog.onDismissListener
        }
        fragment.showSafely(context, TAG)
    }

    class ListDialogFragment :
        BaseBindingBottomSheetDialogFragment<DialogListBinding>(
            DialogListBinding::inflate,
        ) {

    
        internal var onItemSelectedListener: OnItemSelectedListener? = null
        internal var onDismissListener: OnDismissListener? = null

        private var datas: List<String> = emptyList()
        private var currSelectPos: Int = -1
        private var noBtn: Boolean = false
        private var dismissDispatched: Boolean = false

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            val args = arguments
            if (args == null) {
                dismissAllowingStateLoss()
                return
            }
            datas = args.getStringArrayList(ARG_DATAS).orEmpty()
            currSelectPos = savedInstanceState?.getInt(STATE_SELECT_POS, args.getInt(ARG_SELECT_POS, -1))
                ?: args.getInt(ARG_SELECT_POS, -1)
            noBtn = args.getBoolean(ARG_NO_BTN, false)
            isCancelable = args.getBoolean(ARG_CANCELABLE, true)
        }

        override fun onSaveInstanceState(outState: Bundle) {
            super.onSaveInstanceState(outState)
            outState.putInt(STATE_SELECT_POS, currSelectPos)
        }

        override fun initView(savedInstanceState: Bundle?) {
            val args = arguments ?: return
            val title = args.getString(ARG_TITLE)
            val yesText = args.getString(ARG_YES_TEXT)
            val noText = args.getString(ARG_NO_TEXT)
            val singleBtnYes = args.getBoolean(ARG_SINGLE_BTN_YES, false)

            if (noBtn) {
                binding.llDialogListYesNo.isGone = true
            } else {
                binding.llDialogListYesNo.isVisible = true
                binding.tvDialogListYes.text = yesText ?: getString(R.string.dialog_btn_yes)
                if (singleBtnYes) {
                    binding.tvDialogListNo.isGone = true
                } else {
                    binding.tvDialogListNo.isVisible = true
                    binding.tvDialogListNo.text = noText ?: getString(R.string.dialog_btn_no)
                }
            }

            if (title == null) {
                binding.tvDialogListTitle.isGone = true
                binding.vDialogTitleLineH.isGone = true
            } else {
                binding.tvDialogListTitle.isVisible = true
                binding.tvDialogListTitle.text = title
                binding.vDialogTitleLineH.isVisible = true
            }

            binding.rvDialogList.layoutManager = LinearLayoutManager(binding.rvDialogList.context)
            val adapter = DialogListAdapter(
                selectedPositionProvider = { currSelectPos },
                onItemClick = { position ->
                    val previous = currSelectPos
                    currSelectPos = position
                    if (previous in datas.indices) {
                        binding.rvDialogList.adapter?.notifyItemChanged(previous)
                    }
                    binding.rvDialogList.adapter?.notifyItemChanged(position)
                    if (noBtn) {
                        datas.getOrNull(currSelectPos)?.let { selected ->
                            onItemSelectedListener?.onSelect(selected, currSelectPos)
                        }
                        dismissAllowingStateLoss()
                    }
                },
            )
            binding.rvDialogList.adapter = adapter
            adapter.submitList(datas)

            binding.tvDialogListYes.setOnClickListener {
                datas.getOrNull(currSelectPos)?.let { selected ->
                    onItemSelectedListener?.onSelect(selected, currSelectPos)
                }
                dismissAllowingStateLoss()
            }
            binding.tvDialogListNo.setOnClickListener {
                dismissAllowingStateLoss()
            }
        }

        override fun onDismiss(dialog: DialogInterface) {
            val selectedData = datas.getOrNull(currSelectPos)
            val selectedPos = currSelectPos
            val listener = onDismissListener
            val hostDecorView = activity?.window?.decorView
            if (!dismissDispatched) {
                dismissDispatched = true
                listener?.onPreDismiss(selectedData, selectedPos)
            }
            super.onDismiss(dialog)
            if (listener != null) {
                if (hostDecorView != null) {
                    hostDecorView.post {
                        listener.onPostDismiss(selectedData, selectedPos)
                    }
                } else {
                    listener.onPostDismiss(selectedData, selectedPos)
                }
            }
        }
    }

    private class DialogListAdapter(
        private val selectedPositionProvider: () -> Int,
        private val onItemClick: (Int) -> Unit,
    ) : BaseQuickAdapter<String, ViewBindingViewHolder<ItemDialogListBinding>>() {

        override fun onCreateViewHolder(
            context: Context,
            parent: ViewGroup,
            viewType: Int,
        ): ViewBindingViewHolder<ItemDialogListBinding> {
            val binding = ItemDialogListBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false,
            )
            return ViewBindingViewHolder(binding)
        }

        override fun onBindViewHolder(
            holder: ViewBindingViewHolder<ItemDialogListBinding>,
            position: Int,
            item: String?,
        ) {
            item ?: return
            val b = holder.binding
            val selected = holder.bindingAdapterPosition == selectedPositionProvider()
            b.cardItem.setCardBackgroundColor(
                if (selected) {
                    b.cardItem.themeColor(com.google.android.material.R.attr.colorSecondaryContainer)
                } else {
                    Color.TRANSPARENT
                },
            )
            b.tvDialogListName.setTextColor(
                b.tvDialogListName.themeColor(
                    if (selected) {
                        com.google.android.material.R.attr.colorOnSecondaryContainer
                    } else {
                        com.google.android.material.R.attr.colorOnSurface
                    },
                ),
            )
            b.tvDialogListName.setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
            b.tvDialogListName.text = item
            b.ivCheck.isVisible = selected
            b.cardItem.setOnClickListener {
                val pos = holder.bindingAdapterPosition
                if (pos != RecyclerView.NO_POSITION) {
                    onItemClick(pos)
                }
            }
        }
    }

    interface OnDismissListener {
        fun onPreDismiss(data: String?, pos: Int)
        fun onPostDismiss(data: String?, pos: Int)
    }

    fun interface OnItemSelectedListener {
        fun onSelect(data: String, pos: Int)
    }

    companion object {
        private const val TAG = "ListDialogFragment"
        private const val ARG_TITLE = "arg_title"
        private const val ARG_YES_TEXT = "arg_yes_text"
        private const val ARG_NO_TEXT = "arg_no_text"
        private const val ARG_NO_BTN = "arg_no_btn"
        private const val ARG_SINGLE_BTN_YES = "arg_single_btn_yes"
        private const val ARG_CANCELABLE = "arg_cancelable"
        private const val ARG_DATAS = "arg_datas"
        private const val ARG_SELECT_POS = "arg_select_pos"
        private const val STATE_SELECT_POS = "state_select_pos"

        @JvmStatic
        fun with(context: Context): ListDialog = ListDialog(context)
    }
}
