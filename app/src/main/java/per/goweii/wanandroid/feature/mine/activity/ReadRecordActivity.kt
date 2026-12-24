package per.goweii.wanandroid.feature.mine.activity

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.SimpleItemAnimator
import per.goweii.wanandroid.base.BaseBindingActivity
import per.goweii.wanandroid.di.appContainer
import per.goweii.wanandroid.di.viewModelFactory
import per.goweii.wanandroid.ext.collectWhenStarted
import per.goweii.wanandroid.ui.state.PageViewState
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.ui.dialog.TipDialog
import per.goweii.wanandroid.core.ui.toast.ToastMaker
import per.goweii.wanandroid.core.util.CopyUtils
import per.goweii.wanandroid.core.util.IntentUtils
import per.goweii.wanandroid.databinding.ActivityReadRecordBinding
import per.goweii.wanandroid.feature.mine.adapter.ReadRecordAdapter
import per.goweii.wanandroid.feature.mine.viewmodel.ReadRecordUiEvent
import per.goweii.wanandroid.feature.mine.viewmodel.ReadRecordViewModel
import per.goweii.wanandroid.utils.MultiStateUtils
import per.goweii.wanandroid.utils.UrlOpenUtils

/**
 * 阅读历史列表页（Kotlin + MVVM + Room `Flow` 实时驱动 + BRVAH 4）。
 */
class ReadRecordActivity :
    BaseBindingActivity<ActivityReadRecordBinding>(ActivityReadRecordBinding::inflate) {

    private val viewModel by viewModels<ReadRecordViewModel> {
        viewModelFactory { ReadRecordViewModel(appContainer.readRecordRepository) }
    }

    override fun initView(savedInstanceState: Bundle?) {
        binding.abc.rightView.setOnClickListener {
            TipDialog.with(this)
                .message(R.string.are_you_sure_you_want_to_delete_them_all)
                .onYes { viewModel.removeAll() }
                .show()
        }

        with(binding.srl) {
            setEnableRefresh(false)
            setEnableLoadMore(false)
            setEnablePureScrollMode(true)
            setEnableOverScrollBounce(true)
            setEnableOverScrollDrag(true)
            setEnableNestedScroll(true)
        }

        binding.rv.layoutManager = LinearLayoutManager(this)
        (binding.rv.itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false
        binding.rv.adapter = ReadRecordAdapter(
            onOpenDetail = { item ->
                UrlOpenUtils.with(item.link).title(item.title).open(this)
            },
            onCopyLink = { item ->
                CopyUtils.copyText(item.link)
                ToastMaker.showShort(getString(R.string.copied))
            },
            onOpenBrowser = { item ->
                if (item.link.isBlank()) {
                    ToastMaker.showShort(getString(R.string.the_link_is_empty))
                } else {
                    IntentUtils.openBrowser(this, item.link)
                }
            },
            onDelete = { item ->
                viewModel.remove(item.link)
            },
        )

        MultiStateUtils.setEmptyAndErrorClick(binding.msv) {
            viewModel.retry()
        }
    }

    override fun observeState() {
        val adapter = binding.rv.adapter as ReadRecordAdapter
        collectWhenStarted(viewModel.uiState) { state ->
            adapter.submitList(state.items)
            when (state.viewState) {
                PageViewState.CONTENT -> MultiStateUtils.toContent(binding.msv)
                PageViewState.LOADING -> MultiStateUtils.toLoading(binding.msv)
                PageViewState.ERROR -> MultiStateUtils.toError(binding.msv, force = true)
                PageViewState.EMPTY -> MultiStateUtils.toEmpty(binding.msv, force = true)
            }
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
