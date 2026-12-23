package per.goweii.wanandroid.feature.mine.fragment

import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.core.widget.NestedScrollView
import androidx.fragment.app.viewModels
import com.scwang.smart.refresh.layout.api.RefreshFooter
import com.scwang.smart.refresh.layout.api.RefreshHeader
import com.scwang.smart.refresh.layout.ktx.PageResult
import com.scwang.smart.refresh.layout.ktx.bindPageRequests
import com.scwang.smart.refresh.layout.simple.SimpleMultiListener
import per.goweii.refactory.base.BaseBindingFragment
import per.goweii.refactory.di.appContainer
import per.goweii.refactory.di.viewModelFactory
import per.goweii.refactory.ext.collectWhenStarted
import per.goweii.wanandroid.R
import per.goweii.wanandroid.common.Config
import per.goweii.wanandroid.databinding.FragmentMineBinding
import per.goweii.wanandroid.feature.login.activity.AuthActivity
import per.goweii.wanandroid.feature.mine.activity.AboutMeActivity
import per.goweii.wanandroid.feature.mine.activity.CoinActivity
import per.goweii.wanandroid.feature.mine.activity.CollectionActivity
import per.goweii.wanandroid.feature.mine.activity.MessageActivity
import per.goweii.wanandroid.feature.mine.activity.MineShareActivity
import per.goweii.wanandroid.feature.mine.activity.OpenActivity
import per.goweii.wanandroid.feature.mine.activity.ReadLaterActivity
import per.goweii.wanandroid.feature.mine.activity.ReadRecordActivity
import per.goweii.wanandroid.feature.mine.activity.SettingActivity
import per.goweii.wanandroid.feature.mine.activity.UserInfoActivity
import per.goweii.wanandroid.feature.mine.viewmodel.MineViewModel
import per.goweii.wanandroid.utils.ImageLoader

/**
 * 我的页 Tab Fragment（Kotlin + MVVM + AuthManager + 本地刷新，完整保留毛玻璃滚动拉伸与原版入口样式）。
 */
class MineFragment :
    BaseBindingFragment<FragmentMineBinding>(FragmentMineBinding::inflate) {

    private val viewModel by viewModels<MineViewModel> {
        viewModelFactory {
            MineViewModel(
                authManager = appContainer.authManager,
                mineRepository = appContainer.mineRepository,
            )
        }
    }

    private var pageVisible: Boolean = false
    private var avatarLoadedUserId: Int = -1

    override fun applyInsets() {
        val barHeight = resources.getDimensionPixelSize(R.dimen.bottom_bar_height)
        val scroll = binding.nsv
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { view, insets ->
            val bottom = barHeight + insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
            view.updatePadding(bottom = bottom)
            insets
        }
    }

    override fun initView(savedInstanceState: Bundle?) {
        val openProfile = View.OnClickListener {
            if (requireLogin()) {
                UserInfoActivity.start(requireContext())
            }
        }
        binding.civUserIcon.setOnClickListener(openProfile)
        binding.tvUserName.setOnClickListener(openProfile)

        binding.llCoin.setOnClickListener {
            if (requireLogin()) CoinActivity.start(requireContext())
        }
        binding.llShare.setOnClickListener {
            if (requireLogin()) MineShareActivity.start(requireContext())
        }
        binding.llCollect.setOnClickListener {
            if (requireLogin()) CollectionActivity.start(requireContext())
        }
        binding.llReadLater.setOnClickListener {
            ReadLaterActivity.start(requireContext())
        }
        binding.llReadRecord.setOnClickListener {
            ReadRecordActivity.start(requireContext())
        }
        binding.llAboutMe.setOnClickListener {
            AboutMeActivity.start(requireContext())
        }
        binding.llOpen.setOnClickListener {
            OpenActivity.start(requireContext())
        }
        binding.llSetting.setOnClickListener {
            SettingActivity.start(requireContext())
        }
        binding.root.findViewById<View>(R.id.aiv_notification)?.setOnClickListener {
            if (requireLogin()) {
                MessageActivity.start(requireContext())
                viewModel.refreshUnreadCount()
            }
        }

        binding.nsv.setOnScrollChangeListener(
            NestedScrollView.OnScrollChangeListener { _, _, scrollY, _, _ ->
                if (view == null) return@OnScrollChangeListener
                setIvBlurHeight(binding.rlUserInfo.measuredHeight - scrollY)
            },
        )

        with(binding.srl) {
            setEnableAutoLoadMore(false)
            setEnableOverScrollBounce(true)
            setEnableOverScrollDrag(true)
            setEnableNestedScroll(true)
            setEnableLoadMore(false)
            setOnMultiListener(object : SimpleMultiListener() {
                override fun onHeaderMoving(
                    header: RefreshHeader,
                    isDragging: Boolean,
                    percent: Float,
                    offset: Int,
                    headerHeight: Int,
                    maxDragHeight: Int,
                ) {
                    if (view == null) return
                    setIvBlurHeight(binding.rlUserInfo.measuredHeight - binding.nsv.scrollY + offset)
                }

                override fun onFooterMoving(
                    footer: RefreshFooter,
                    isDragging: Boolean,
                    percent: Float,
                    offset: Int,
                    footerHeight: Int,
                    maxDragHeight: Int,
                ) {
                    if (view == null) return
                    setIvBlurHeight(binding.rlUserInfo.measuredHeight - binding.nsv.scrollY - offset)
                }
            })
            bindPageRequests(viewLifecycleOwner) { request ->
                if (request.isRefresh) {
                    viewModel.refreshForPageRequest()
                } else {
                    PageResult.Cancelled
                }
            }
        }
    }

    @SuppressLint("SetTextI18n")
    override fun observeState() {
        val tvNotification = binding.root.findViewById<TextView>(R.id.tv_notification)
        collectWhenStarted(viewModel.uiState) { state ->
            binding.srl.setEnablePureScrollMode(!state.isLoggedIn)
            binding.srl.setEnableRefresh(state.isLoggedIn)

            if (state.isLoggedIn) {
                if (avatarLoadedUserId != state.userId) {
                    avatarLoadedUserId = state.userId
                    ImageLoader.userIcon(binding.civUserIcon, "")
                    ImageLoader.userBlur(binding.ivBlur, "")
                }
                binding.tvUserName.text = state.username
                binding.llUserLevelRanking.isInvisible = false
                binding.tvCoin.text = state.coinCount?.toString().orEmpty()
                binding.tvUserLevel.text = state.level?.toString() ?: "--"
                binding.tvUserRanking.text = state.rank ?: "--"
            } else {
                avatarLoadedUserId = -1
                binding.civUserIcon.setImageDrawable(ColorDrawable(Color.TRANSPARENT))
                binding.ivBlur.setImageDrawable(ColorDrawable(Color.TRANSPARENT))
                binding.tvUserName.setText(R.string.go_to_sign_in)
                binding.llUserLevelRanking.isInvisible = true
                binding.tvUserLevel.text = "--"
                binding.tvUserRanking.text = "--"
                binding.tvCoin.text = ""
            }

            if (tvNotification != null) {
                if (state.unreadCount > 0) {
                    tvNotification.isVisible = true
                    tvNotification.text = if (state.unreadCount > Config.NOTIFICATION_MAX_SHOW_COUNT) {
                        "${Config.NOTIFICATION_MAX_SHOW_COUNT}+"
                    } else {
                        state.unreadCount.toString()
                    }
                } else {
                    tvNotification.isVisible = false
                }
            }
        }
    }

    override fun loadData() {
        if (pageVisible) {
            viewModel.loadInitialIfNeeded()
        }
    }

    override fun setMenuVisibility(menuVisible: Boolean) {
        super.setMenuVisibility(menuVisible)
        pageVisible = menuVisible
        if (menuVisible && view != null) {
            viewModel.loadInitialIfNeeded()
        }
    }

    private fun requireLogin(): Boolean {
        if (appContainer.authManager.isLoggedIn) return true
        AuthActivity.startQuickLogin(requireContext())
        return false
    }

    private fun setIvBlurHeight(height: Int) {
        val target = height.coerceAtLeast(0)
        val params = binding.ivBlur.layoutParams
        if (params.height != target) {
            params.height = target
            binding.ivBlur.requestLayout()
        }
    }

    companion object {
        @JvmStatic
        fun create(): MineFragment = MineFragment()
    }
}
