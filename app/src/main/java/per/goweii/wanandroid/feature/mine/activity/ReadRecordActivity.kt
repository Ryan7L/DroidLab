package per.goweii.wanandroid.feature.mine.activity

import per.goweii.wanandroid.core.router.UrlOpener
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.ui.dialog.TipDialog
import per.goweii.wanandroid.R
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import androidx.recyclerview.widget.SimpleItemAnimator
import android.content.Context
import androidx.recyclerview.widget.LinearLayoutManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.core.view.isVisible
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.core.ext.copyText
import per.goweii.wanandroid.core.ext.openBrowser
import per.goweii.wanandroid.databinding.ActivityListPageBinding
import per.goweii.wanandroid.feature.mine.adapter.ReadRecordAdapter
import per.goweii.wanandroid.feature.mine.viewmodel.ReadRecordUiEvent
import per.goweii.wanandroid.feature.mine.viewmodel.ReadRecordViewModel
import per.goweii.wanandroid.ui.state.MultiStateHelper
import per.goweii.wanandroid.ui.state.renderPageState
import per.goweii.wanandroid.ui.util.configurePureScroll
import per.goweii.wanandroid.ui.util.setupLinearList

/**
 * 阅读历史列表页（M3 视觉重构版：复用共用 M3 列表容器 + 来源域名标签/再次打开胶囊 + 3 键侧滑操作）。
 */
class ReadRecordActivity :
    BaseBindingActivity<ActivityListPageBinding>(ActivityListPageBinding::inflate) {

    override val applyDefaultBottomSystemBarInset: Boolean = false

    private val viewModel by viewModels<ReadRecordViewModel> {
        viewModelFactory { ReadRecordViewModel(appContainer.readRecordRepository) }
    }

    override fun initView(savedInstanceState: Bundle?) {
        binding.tvTitle.setText(R.string.reading_history)
        binding.btnBack.setOnClickListener { onBackPressedDispatcher.onBackPressed() }
        binding.btnAction.apply {
            isVisible = true
            setImageResource(R.drawable.ic_delete)
            contentDescription = getString(R.string.read_list_clear_cd)
            setOnClickListener {
                TipDialog.with(this@ReadRecordActivity)
                    .message(R.string.are_you_sure_you_want_to_delete_them_all)
                    .onYes { viewModel.removeAll() }
                    .show()
            }
        }

        binding.srl.configurePureScroll()
        binding.rv.setupLinearList(
            ReadRecordAdapter(
                onOpenDetail = { item ->
                    UrlOpener.with(item.link).title(item.title).preferReader().open(this)
                },
                onCopyLink = { item ->
                    copyText(item.link)
                    ToastMaker.showShort(getString(R.string.copied))
                },
                onOpenBrowser = { item ->
                    if (item.link.isBlank()) {
                        ToastMaker.showShort(getString(R.string.the_link_is_empty))
                    } else {
                        openBrowser(item.link)
                    }
                },
                onDelete = { item -> viewModel.remove(item.link) },
            ),
        )
        MultiStateHelper.setEmptyAndErrorClick(binding.msv) { viewModel.retry() }
    }

    override fun observeState() {
        val adapter = binding.rv.adapter as ReadRecordAdapter
        collectWhenStarted(viewModel.uiState) { state ->
            adapter.submitList(state.items)
            binding.msv.renderPageState(state.viewState)
        }
        collectWhenStarted(viewModel.uiEvents) { event ->
            when (event) {
                ReadRecordUiEvent.DeleteFailed -> ToastMaker.showShort(getString(R.string.deletion_failed))
            }
        }
    }

    companion object {
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, ReadRecordActivity::class.java))
        }
    }
}
