package per.goweii.wanandroid.feature.home.activity

import per.goweii.wanandroid.core.image.ImageLoader
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.R
import per.goweii.wanandroid.BuildConfig
import per.goweii.wanandroid.ui.state.PageViewState
import per.goweii.wanandroid.domain.passcode.PasscodeType
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import kotlin.math.abs
import com.scwang.smart.refresh.layout.simple.SimpleMultiListener
import com.scwang.smart.refresh.layout.ktx.bindPageRequests
import com.scwang.smart.refresh.layout.api.RefreshHeader
import com.scwang.smart.refresh.layout.api.RefreshFooter
import androidx.recyclerview.widget.SimpleItemAnimator
import androidx.recyclerview.widget.LinearLayoutManager
import android.content.Context
import android.graphics.Color
import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.core.view.isVisible
import java.text.NumberFormat
import java.util.Random
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.core.log.AppLogger
import per.goweii.wanandroid.core.router.Router
import per.goweii.wanandroid.core.ext.copyText
import per.goweii.wanandroid.core.ext.randomLetter
import per.goweii.wanandroid.databinding.ActivityUserPageBinding
import per.goweii.wanandroid.feature.home.viewmodel.UserPageUiEvent
import per.goweii.wanandroid.feature.home.viewmodel.UserPageViewModel
import per.goweii.wanandroid.ui.adapter.ArticleAdapter
import per.goweii.wanandroid.ui.state.MultiStateHelper
import per.goweii.wanandroid.ui.util.configurePagedRefresh
import per.goweii.wanandroid.ui.util.setupLinearList
import per.goweii.wanandroid.ui.util.syncLoadMoreState

/**
 * 分享人主页（M3 视觉重构版：PrimaryContainer 头部信息卡 + 可折叠文章列表，完整保留玩口令分享与收藏交互）。
 */
class UserPageActivity :
    BaseBindingActivity<ActivityUserPageBinding>(ActivityUserPageBinding::inflate) {

    override val applyDefaultBottomSystemBarInset: Boolean = false

    private val viewModel by viewModels<UserPageViewModel> {
        viewModelFactory {
            UserPageViewModel(
                userPageRepository = appContainer.userPageRepository,
                articleRepository = appContainer.articleRepository,
            )
        }
    }

    private var currentUserId: Int = -1

    override fun initView(savedInstanceState: Bundle?) {
        binding.btnBack.setOnClickListener { onBackPressedDispatcher.onBackPressed() }

        currentUserId = resolveUserIdFromIntent(intent, fallback = -1)
        binding.btnWatchword.isVisible = currentUserId >= 0
        binding.btnWatchword.setOnClickListener { copyWanWatchword(currentUserId) }

        binding.srl.configurePagedRefresh(
            owner = this,
            onRefresh = viewModel::refreshForPageRequest,
            onLoadMore = viewModel::loadMoreForPageRequest,
        )
        binding.rv.setupLinearList(
            ArticleAdapter(showAuthor = false, onCollect = viewModel::toggleCollect),
        )
        MultiStateHelper.setEmptyAndErrorClick(binding.msv) { viewModel.retry() }
    }

    override fun observeState() {
        val adapter = binding.rv.adapter as ArticleAdapter
        val numberFormat = NumberFormat.getIntegerInstance()
        collectWhenStarted(viewModel.uiState) { state ->
            when (state.outerViewState) {
                PageViewState.CONTENT -> {
                    MultiStateHelper.toContent(binding.msv)
                    val coin = state.coinInfo
                    if (coin != null) {
                        binding.tvTitle.text = coin.username
                        binding.tvUserName.text = coin.username
                        binding.tvUserId.text = if (coin.level > 0) {
                            getString(R.string.mine_user_subtitle_fmt, coin.userId, coin.level)
                        } else {
                            getString(R.string.mine_user_id_fmt, coin.userId)
                        }
                        binding.tvUserCoin.text = numberFormat.format(coin.coinCount)
                        binding.tvUserRanking.text = coin.rank.takeIf { it.isNotBlank() }?.let { "#$it" }
                            ?: getString(R.string.mine_stat_empty)
                    }
                    binding.tvUserShares.text = state.totalArticleCount.toString()
                    binding.tvSectionCount.text = getString(
                        R.string.userpage_section_count_fmt,
                        state.totalArticleCount,
                    )
                    binding.msvList.isVisible = true
                    adapter.submitArticles(state.items, state.collecting)
                    binding.srl.syncLoadMoreState(
                        hasItems = state.items.isNotEmpty(),
                        hasMore = state.hasMore,
                    )
                    when (state.listViewState) {
                        PageViewState.CONTENT -> MultiStateHelper.toContent(binding.msvList)
                        else -> MultiStateHelper.toEmpty(binding.msvList)
                    }
                }

                PageViewState.LOADING -> {
                    binding.msvList.isVisible = false
                    MultiStateHelper.toLoading(binding.msv)
                }

                PageViewState.ERROR,
                PageViewState.EMPTY,
                -> {
                    binding.msvList.isVisible = false
                    MultiStateHelper.toError(binding.msv, force = true)
                }
            }
        }
        collectWhenStarted(viewModel.uiEvents) { event ->
            when (event) {
                is UserPageUiEvent.Error -> {
                    event.articleId?.let(adapter::restoreCollection)
                    ToastMaker.showShort(event.message)
                }
            }
        }
    }

    override fun loadData() {
        viewModel.loadUser(currentUserId)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val newUserId = resolveUserIdFromIntent(intent, fallback = currentUserId)
        binding.btnWatchword.isVisible = newUserId >= 0
        if (currentUserId != newUserId) {
            currentUserId = newUserId
            viewModel.loadUser(newUserId)
        }
    }

    private fun resolveUserIdFromIntent(intent: Intent, fallback: Int): Int {
        val uri = Router.getUriFrom(intent)
        if (uri != null) {
            val parsed = uri.getQueryParameter("id")?.toIntOrNull()
            if (parsed != null) return parsed
        }
        return intent.getIntExtra("id", fallback)
    }

    private fun copyWanWatchword(userId: Int) {
        val userIdStr = userId.toString()
        var salt = (10 - userIdStr.length).coerceAtLeast(0).randomLetter()
        val encoded = StringBuilder()
        val random = Random()
        for (i in userIdStr.indices) {
            val remaining = userIdStr.length - i
            val maxIndex = (salt.length - remaining - 1).coerceAtLeast(2)
            val cut = if (salt.isEmpty()) 0 else random.nextInt(maxIndex).coerceAtMost(salt.length)
            encoded.append(salt.substring(0, cut))
            encoded.append(userIdStr[i])
            salt = salt.substring(cut)
        }
        encoded.append(salt)
        val content = getString(R.string.your_friend_has_shared_a_mystery_user_with_you)
        val key = appContainer.passcodeParser.format(PasscodeType.USER_PROFILE, encoded.toString())
        val text = String.format(content, key)
        AppLogger.d(text, "UserPageActivity")
        copyText(text)
        ToastMaker.showShort(getString(R.string.copied))
    }

    companion object {
        @JvmStatic
        fun start(context: Context, userId: Int) {
            context.startActivity(
                Intent(context, UserPageActivity::class.java).apply {
                    putExtra("id", userId)
                },
            )
        }
    }
}
