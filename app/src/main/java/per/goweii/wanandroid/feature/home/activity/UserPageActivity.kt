package per.goweii.wanandroid.feature.home.activity

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.viewModels
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.SimpleItemAnimator
import com.scwang.smart.refresh.layout.api.RefreshFooter
import com.scwang.smart.refresh.layout.api.RefreshHeader
import com.scwang.smart.refresh.layout.ktx.bindPageRequests
import com.scwang.smart.refresh.layout.simple.SimpleMultiListener
import java.util.Random
import kotlin.math.abs
import per.goweii.wanandroid.base.BaseBindingActivity
import per.goweii.wanandroid.di.appContainer
import per.goweii.wanandroid.di.viewModelFactory
import per.goweii.wanandroid.domain.passcode.PasscodeType
import per.goweii.wanandroid.ext.collectWhenStarted
import per.goweii.wanandroid.ui.adapter.ArticleListAdapter
import per.goweii.wanandroid.ui.state.PageViewState
import per.goweii.wanandroid.BuildConfig
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.router.Router
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.core.ui.toast.ToastMaker
import per.goweii.wanandroid.core.util.CopyUtils
import per.goweii.wanandroid.core.util.LogUtils
import per.goweii.wanandroid.core.util.RandomUtils
import per.goweii.wanandroid.core.util.ResUtils
import per.goweii.wanandroid.databinding.ActivityUserPageBinding
import per.goweii.wanandroid.feature.home.viewmodel.UserPageUiEvent
import per.goweii.wanandroid.feature.home.viewmodel.UserPageViewModel
import per.goweii.wanandroid.utils.ImageLoader
import per.goweii.wanandroid.utils.MultiStateUtils

/**
 * 分享人主页（Kotlin + MVVM + BRVAH 4 `ArticleListAdapter` + 本地刷新分页，完整保留视差模糊背景与玩口令分享）。
 */
class UserPageActivity :
    BaseBindingActivity<ActivityUserPageBinding>(ActivityUserPageBinding::inflate) {

    private val viewModel by viewModels<UserPageViewModel> {
        viewModelFactory {
            UserPageViewModel(
                userPageRepository = appContainer.userPageRepository,
                articleRepository = appContainer.articleRepository,
            )
        }
    }

    private var currentUserId: Int = -1
    private var headerImagesBoundUserId: Int = -1

    override fun initView(savedInstanceState: Bundle?) {
        currentUserId = resolveUserIdFromIntent(intent, fallback = -1)
        binding.abc.rightView.isVisible = currentUserId >= 0

        binding.abc.rightView.setOnClickListener {
            copyWanWatchword(currentUserId)
        }

        with(binding.srl) {
            setEnableAutoLoadMore(true)
            setEnableLoadMoreWhenContentNotFull(false)
            setEnableFooterFollowWhenNoMoreData(true)
            setEnableOverScrollBounce(true)
            setEnableOverScrollDrag(true)
            setEnableNestedScroll(true)
            setEnablePureScrollMode(false)
            setEnableRefresh(true)
            setEnableLoadMore(false)
            bindPageRequests(this@UserPageActivity) { request ->
                if (request.isRefresh) {
                    viewModel.refreshForPageRequest()
                } else {
                    viewModel.loadMoreForPageRequest()
                }
            }
            setOnMultiListener(object : SimpleMultiListener() {
                override fun onHeaderMoving(
                    header: RefreshHeader,
                    isDragging: Boolean,
                    percent: Float,
                    offset: Int,
                    headerHeight: Int,
                    maxDragHeight: Int,
                ) {
                    binding.ivBlur.layoutParams.height = binding.rlUserInfo.measuredHeight + offset
                    binding.ivBlur.requestLayout()
                }

                override fun onFooterMoving(
                    footer: RefreshFooter,
                    isDragging: Boolean,
                    percent: Float,
                    offset: Int,
                    footerHeight: Int,
                    maxDragHeight: Int,
                ) {
                    binding.ivBlur.layoutParams.height = binding.rlUserInfo.measuredHeight - offset
                    binding.ivBlur.requestLayout()
                }
            })
        }

        binding.rv.layoutManager = LinearLayoutManager(this)
        (binding.rv.itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false
        binding.rv.adapter = ArticleListAdapter(
            onCollect = { article, collect -> viewModel.toggleCollect(article, collect) },
        )

        MultiStateUtils.setEmptyAndErrorClick(binding.msv) {
            viewModel.retry()
        }

        binding.abl.addOnOffsetChangedListener { abl, offset ->
            val range = abl.totalScrollRange
            if (range > 0 && abs(offset) == range) {
                binding.abc.titleView.alpha = 1f
                binding.topBar.setBackgroundColor(binding.abc.themeColor(R.attr.colorHeaderBackground))
                binding.rlUserInfo.alpha = 1f
            } else {
                binding.abc.titleView.alpha = 0f
                binding.topBar.setBackgroundColor(Color.TRANSPARENT)
                binding.rlUserInfo.alpha = if (range > 0) 1f - (abs(offset).toFloat() / range.toFloat()) else 1f
            }
        }
        binding.topBar.addOnLayoutChangeListener { bar, _, _, _, _, _, _, _, _ ->
            binding.ctbl.minimumHeight = bar.height
            binding.ctbl.scrimVisibleHeightTrigger = bar.height
        }
    }

    override fun observeState() {
        val adapter = binding.rv.adapter as ArticleListAdapter
        collectWhenStarted(viewModel.uiState) { state ->
            when (state.outerViewState) {
                PageViewState.CONTENT -> {
                    MultiStateUtils.toContent(binding.msv)
                    val coin = state.coinInfo
                    if (coin != null) {
                        binding.abc.titleView.text = coin.username
                        binding.tvUserName.text = coin.username
                        binding.tvUserId.text = coin.userId.toString()
                        binding.tvUserCoin.text = coin.coinCount.toString()
                        binding.tvUserRanking.text = coin.rank
                        if (headerImagesBoundUserId != coin.userId) {
                            headerImagesBoundUserId = coin.userId
                            ImageLoader.userIcon(binding.civUserIcon, "")
                            ImageLoader.userBlur(binding.ivBlur, "")
                        }
                    }
                    binding.msvList.isVisible = true
                    adapter.submitArticles(state.items, state.collecting)
                    val hasItems = state.items.isNotEmpty()
                    binding.srl.setEnableLoadMore(hasItems)
                    if (binding.srl.currentSnapshot().isFullyIdle) {
                        binding.srl.setNoMoreData(hasItems && !state.hasMore)
                    }
                    when (state.listViewState) {
                        PageViewState.CONTENT -> MultiStateUtils.toContent(binding.msvList)
                        else -> MultiStateUtils.toEmpty(binding.msvList)
                    }
                }

                PageViewState.LOADING -> {
                    binding.msvList.isVisible = false
                    MultiStateUtils.toLoading(binding.msv)
                }

                PageViewState.ERROR,
                PageViewState.EMPTY,
                -> {
                    binding.msvList.isVisible = false
                    MultiStateUtils.toError(binding.msv, force = true)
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
        binding.abc.rightView.isVisible = newUserId >= 0
        if (currentUserId != newUserId) {
            currentUserId = newUserId
            headerImagesBoundUserId = -1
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
        var salt = RandomUtils.randomLetter((10 - userIdStr.length).coerceAtLeast(0))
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
        val content = ResUtils.getString(R.string.your_friend_has_shared_a_mystery_user_with_you)
        val key = appContainer.passcodeParser.format(PasscodeType.USER_PROFILE, encoded.toString())
        val text = String.format(content, key)
        LogUtils.d("UserPageActivity", text)
        CopyUtils.copyText(text)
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
