package per.goweii.wanandroid.core.ui.dialog

import android.content.Context
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.anylayer.AnyLayer
import per.goweii.anylayer.Layer
import per.goweii.anylayer.widget.SwipeLayout
import per.goweii.refactory.ui.adapter.ViewBindingViewHolder
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.databinding.BasicUiRvItemDialogListBinding

/**
 * 底部单选列表弹窗（BRVAH 4 + ViewBinding，替代旧 BRVAH 2 `ListDialog.java`）。
 */
class ListDialog private constructor(
    private val context: Context,
) {
    private var title: CharSequence? = null
    private var yesText: CharSequence? = null
    private var noText: CharSequence? = null
    private var noBtn: Boolean = false
    private var singleBtnYes: Boolean = false
    private var cancelable: Boolean = true
    private var onItemSelectedListener: OnItemSelectedListener? = null
    private var onDismissListener: OnDismissListener? = null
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
        AnyLayer.dialog(context)
            .setContentView(R.layout.basic_ui_dialog_list)
            .setGravity(Gravity.BOTTOM)
            .setBackgroundDimDefault()
            .setSwipeDismiss(SwipeLayout.Direction.BOTTOM)
            .setCancelableOnTouchOutside(cancelable)
            .setCancelableOnClickKeyBack(cancelable)
            .addOnBindDataListener { layer ->
                val llYesNo = layer.requireView<LinearLayout>(R.id.basic_ui_ll_dialog_list_yes_no)
                val vLineH = layer.requireView<View>(R.id.basic_ui_v_dialog_list_line_h)

                if (noBtn) {
                    vLineH.visibility = View.GONE
                    llYesNo.visibility = View.GONE
                } else {
                    vLineH.visibility = View.VISIBLE
                    llYesNo.visibility = View.VISIBLE
                    val tvYes = layer.requireView<TextView>(R.id.basic_ui_tv_dialog_list_yes)
                    val tvNo = layer.requireView<TextView>(R.id.basic_ui_tv_dialog_list_no)
                    val vLine = layer.requireView<View>(R.id.basic_ui_v_dialog_list_line)
                    if (yesText != null) {
                        tvYes.text = yesText
                    } else {
                        tvYes.setText(R.string.dialog_btn_yes)
                    }
                    if (singleBtnYes) {
                        tvNo.visibility = View.GONE
                        vLine.visibility = View.GONE
                    } else {
                        tvNo.visibility = View.VISIBLE
                        vLine.visibility = View.VISIBLE
                        if (noText != null) {
                            tvNo.text = noText
                        } else {
                            tvNo.setText(R.string.dialog_btn_no)
                        }
                    }
                }

                val tvTitle = layer.requireView<TextView>(R.id.basic_ui_tv_dialog_list_title)
                val vTitleLineH = layer.requireView<View>(R.id.basic_ui_v_dialog_title_line_h)
                if (title == null) {
                    tvTitle.visibility = View.GONE
                    vTitleLineH.visibility = View.GONE
                } else {
                    tvTitle.text = title
                    vTitleLineH.visibility = View.VISIBLE
                }

                val rv = layer.requireView<RecyclerView>(R.id.basic_ui_rv_dialog_list)
                rv.layoutManager = LinearLayoutManager(rv.context)
                val adapter = DialogListAdapter(
                    selectedPositionProvider = { currSelectPos },
                    onItemClick = { position ->
                        val previous = currSelectPos
                        currSelectPos = position
                        if (previous in datas.indices) {
                            rv.adapter?.notifyItemChanged(previous)
                        }
                        rv.adapter?.notifyItemChanged(position)
                        if (noBtn) {
                            datas.getOrNull(currSelectPos)?.let { selected ->
                                onItemSelectedListener?.onSelect(selected, currSelectPos)
                            }
                            layer.dismiss()
                        }
                    },
                )
                rv.adapter = adapter
                adapter.submitList(datas.toList())
            }
            .addOnClickToDismissListener({ _, _ ->
                datas.getOrNull(currSelectPos)?.let { selected ->
                    onItemSelectedListener?.onSelect(selected, currSelectPos)
                }
            }, R.id.basic_ui_tv_dialog_list_yes)
            .addOnClickToDismissListener(R.id.basic_ui_tv_dialog_list_no)
            .addOnDismissListener(object : Layer.OnDismissListener {
                override fun onPreDismiss(layer: Layer) {
                    onDismissListener?.onPreDismiss(datas.getOrNull(currSelectPos), currSelectPos)
                }

                override fun onPostDismiss(layer: Layer) {
                    onDismissListener?.onPostDismiss(datas.getOrNull(currSelectPos), currSelectPos)
                }
            })
            .show()
    }

    private class DialogListAdapter(
        private val selectedPositionProvider: () -> Int,
        private val onItemClick: (Int) -> Unit,
    ) : BaseQuickAdapter<String, ViewBindingViewHolder<BasicUiRvItemDialogListBinding>>() {

        override fun onCreateViewHolder(
            context: Context,
            parent: ViewGroup,
            viewType: Int,
        ): ViewBindingViewHolder<BasicUiRvItemDialogListBinding> {
            val binding = BasicUiRvItemDialogListBinding.inflate(
                LayoutInflater.from(context),
                parent,
                false,
            )
            return ViewBindingViewHolder(binding)
        }

        override fun onBindViewHolder(
            holder: ViewBindingViewHolder<BasicUiRvItemDialogListBinding>,
            position: Int,
            item: String?,
        ) {
            item ?: return
            val tvName = holder.binding.basicUiTvDialogListName
            val colorAttr = if (holder.bindingAdapterPosition == selectedPositionProvider()) {
                R.attr.colorTextBrand
            } else {
                R.attr.colorTextPrimary
            }
            tvName.setTextColor(tvName.themeColor(colorAttr))
            tvName.text = item
            holder.binding.root.setOnClickListener {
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
        @JvmStatic
        fun with(context: Context): ListDialog = ListDialog(context)
    }
}
