package per.goweii.wanandroid.feature.mine.fragment

import per.goweii.wanandroid.core.image.ImageLoader
import per.goweii.wanandroid.app.Config
import per.goweii.wanandroid.R
import per.goweii.wanandroid.ui.base.BaseBindingFragment
import com.scwang.smart.refresh.layout.simple.SimpleMultiListener
import com.scwang.smart.refresh.layout.api.RefreshHeader
import com.scwang.smart.refresh.layout.api.RefreshFooter
import androidx.core.widget.NestedScrollView
import androidx.core.view.isInvisible
import android.widget.TextView
import android.graphics.drawable.ColorDrawable
import android.annotation.SuppressLint
import android.graphics.Color
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import com.scwang.smart.refresh.layout.ktx.PageResult
import com.scwang.smart.refresh.layout.ktx.bindPageRequests
import java.text.NumberFormat
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.core.theme.Skin
import per.goweii.wanandroid.core.theme.SkinManager
import per.goweii.wanandroid.core.theme.recreate.RecreateAnimation
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.app.runtime.AppManager
import per.goweii.wanandroid.core.util.EdgeToEdgeUtils
import per.goweii.wanandroid.databinding.FragmentMineBinding
import per.goweii.wanandroid.feature.login.activity.AuthActivity
import per.goweii.wanandroid.feature.mine.activity.AboutAuthorActivity
import per.goweii.wanandroid.feature.mine.activity.CoinActivity
import per.goweii.wanandroid.feature.mine.activity.CollectionActivity
import per.goweii.wanandroid.feature.mine.activity.MessageActivity
import per.goweii.wanandroid.feature.mine.activity.MyShareActivity
import per.goweii.wanandroid.feature.mine.activity.OpenSourceActivity
import per.goweii.wanandroid.feature.mine.activity.ReadLaterActivity
import per.goweii.wanandroid.feature.mine.activity.ReadRecordActivity
import per.goweii.wanandroid.feature.mine.activity.SettingActivity
import per.goweii.wanandroid.feature.mine.activity.UserInfoActivity
import per.goweii.wanandroid.feature.mine.viewmodel.MineUiState
import per.goweii.wanandroid.feature.mine.viewmodel.MineViewModel
import per.goweii.wanandroid.ui.dialog.ListDialog

/**
 * 我的页 Tab Fragment（M3 视觉重构版）：
 * - 遵循 `UI_MOTION_GUIDE.md`：保留底栏切页克制反馈，不为 Tab 重播列表入场，为快捷瓷砖与主操作按钮提供 0.97 轻压回弹；
 * - 完整保留原版登录态响应、未读消息角标、下拉刷新与所有业务入口，新增收藏数/阅读历史实时计数与主题皮肤快捷切换。
 */
class MineFragment :
    BaseBindingFragment<FragmentMineBinding>(FragmentMineBinding::inflate) {

    private val viewModel by viewModels<MineViewModel> {
        viewModelFactory {
            MineViewModel(
                authManager = appContainer.authManager,
                mineRepository = appContainer.mineRepository,
                readRecordRepository = appContainer.readRecordRepository,
            )
        }
    }

    private var loadedAvatarUrl: String? = null
    private val integerFormat: NumberFormat by lazy { NumberFormat.getIntegerInstance() }

    /** 供宿主 [per.goweii.wanandroid.feature.main.fragment.MainFragment] 在切至「我的」Tab 时同步状态栏深浅色图标。 */
    val darkStatusIcons: Boolean
        get() = EdgeToEdgeUtils.isLight(
            requireContext().themeColor(com.google.android.material.R.attr.colorSurface),
        )

    override fun initView(savedInstanceState: Bundle?) {
        // 顶部操作栏
        binding.btnMineShare.setOnClickListener { shareApp() }
        binding.aivNotification.setOnClickListener {
            if (requireLogin()) {
                MessageActivity.start(requireContext())
                viewModel.refreshUnreadCount()
            }
        }

        // Hero 个人资料卡片与三栏统计
        val openProfileOrLogin = View.OnClickListener {
            if (requireLogin()) {
                UserInfoActivity.start(requireContext())
            }
        }
        binding.flAvatarBox.setOnClickListener(openProfileOrLogin)
        binding.tvUserName.setOnClickListener(openProfileOrLogin)
        binding.btnProfileAction.setOnClickListener(openProfileOrLogin)

        binding.llStatCoin.setOnClickListener {
            if (requireLogin()) CoinActivity.start(requireContext())
        }
        binding.llStatRank.setOnClickListener {
            CoinActivity.startRank(requireContext())
        }
        binding.llStatFav.setOnClickListener {
            if (requireLogin()) CollectionActivity.start(requireContext())
        }

        // 四宫格快捷瓷砖
        binding.llCoin.setOnClickListener {
            if (requireLogin()) CoinActivity.start(requireContext())
        }
        binding.llCollect.setOnClickListener {
            if (requireLogin()) CollectionActivity.start(requireContext())
        }
        binding.llShare.setOnClickListener {
            if (requireLogin()) MyShareActivity.start(requireContext())
        }
        binding.llReadLater.setOnClickListener {
            ReadLaterActivity.start(requireContext())
        }

        // 分组菜单行
        binding.llReadRecord.setOnClickListener {
            ReadRecordActivity.start(requireContext())
        }
        binding.llOpen.setOnClickListener {
            OpenSourceActivity.start(requireContext())
        }
        binding.llThemeSkin.setOnClickListener {
            showSkinDialog()
        }
        binding.llSetting.setOnClickListener {
            SettingActivity.start(requireContext())
        }
        binding.llAboutMe.setOnClickListener {
            AboutAuthorActivity.start(requireContext())
        }

        refreshSkinBadge()

        with(binding.srl) {
            setEnableAutoLoadMore(false)
            setEnableOverScrollBounce(true)
            setEnableOverScrollDrag(true)
            setEnableNestedScroll(true)
            setEnableLoadMore(false)
            bindPageRequests(viewLifecycleOwner) { request ->
                if (request.isRefresh) {
                    viewModel.refreshForPageRequest()
                } else {
                    PageResult.Cancelled
                }
            }
        }
    }

    override fun observeState() {
        collectWhenStarted(viewModel.uiState) { state ->
            renderState(state)
        }
    }

    override fun onResume() {
        super.onResume()
        refreshSkinBadge()
        viewModel.loadInitialIfNeeded()
        (parentFragment as? per.goweii.wanandroid.feature.main.fragment.MainFragment)?.updateStatusIcons()
    }

    override fun onDestroyView() {
        loadedAvatarUrl = null
        super.onDestroyView()
    }

    @SuppressLint("SetTextI18n")
    private fun renderState(state: MineUiState) {
        binding.srl.setEnablePureScrollMode(!state.isLoggedIn)
        binding.srl.setEnableRefresh(state.isLoggedIn)

        val emptyPlaceholder = getString(R.string.mine_stat_empty)
        if (state.isLoggedIn) {
            renderAvatar(state.avatarUrl)
            binding.tvUserName.text = state.username
            binding.tvUserSub.text = state.level?.let { level ->
                getString(R.string.mine_user_subtitle_fmt, state.userId, level)
            } ?: getString(R.string.mine_user_id_fmt, state.userId)
            binding.btnProfileAction.setText(R.string.mine_action_profile)
            binding.tvCoin.text = state.coinCount?.let { integerFormat.format(it) } ?: emptyPlaceholder
            binding.tvUserRanking.text = state.rank?.takeIf { it.isNotBlank() }?.let { "#$it" }
                ?: emptyPlaceholder
            binding.tvCollectCount.text = state.collectCount?.let { integerFormat.format(it) }
                ?: emptyPlaceholder
        } else {
            loadedAvatarUrl = null
            binding.civUserIcon.isVisible = false
            binding.ivAvatarPlaceholder.isVisible = true
            binding.tvUserName.setText(R.string.mine_guest_name)
            binding.tvUserSub.setText(R.string.mine_guest_subtitle)
            binding.btnProfileAction.setText(R.string.mine_action_login)
            binding.tvCoin.text = emptyPlaceholder
            binding.tvUserRanking.text = emptyPlaceholder
            binding.tvCollectCount.text = emptyPlaceholder
        }

        if (state.unreadCount > 0) {
            binding.tvNotification.isVisible = true
            binding.tvNotification.text = if (state.unreadCount > Config.NOTIFICATION_MAX_SHOW_COUNT) {
                "${Config.NOTIFICATION_MAX_SHOW_COUNT}+"
            } else {
                state.unreadCount.toString()
            }
        } else {
            binding.tvNotification.isVisible = false
        }

        if (state.readRecordCount > 0) {
            binding.tvReadRecordCount.isVisible = true
            binding.tvReadRecordCount.text =
                getString(R.string.mine_menu_read_record_fmt, state.readRecordCount)
        } else {
            binding.tvReadRecordCount.isVisible = false
        }
    }

    private fun renderAvatar(avatarUrl: String) {
        if (avatarUrl.isBlank()) {
            loadedAvatarUrl = null
            binding.civUserIcon.isVisible = false
            binding.ivAvatarPlaceholder.isVisible = true
            return
        }
        binding.civUserIcon.isVisible = true
        binding.ivAvatarPlaceholder.isVisible = false
        if (loadedAvatarUrl != avatarUrl) {
            loadedAvatarUrl = avatarUrl
            ImageLoader.userIcon(binding.civUserIcon, avatarUrl)
        }
    }

    private fun refreshSkinBadge() {
        if (SkinManager.isDynamicColorEnabled()) {
            binding.tvThemeBadge.setText(R.string.setting_skin_follow_wallpaper)
        } else {
            binding.tvThemeBadge.setText(SkinManager.current().labelRes)
        }
    }

    private fun showSkinDialog() {
        val hostActivity = activity ?: return
        val skins = Skin.entries
        val names = skins.map { getString(it.labelRes) }
        val wasDynamicEnabled = SkinManager.isDynamicColorEnabled()
        val selectedSkin = SkinManager.current()
        val selectedPos = if (wasDynamicEnabled) -1 else skins.indexOf(selectedSkin)

        ListDialog.with(hostActivity)
            .cancelable(true)
            .title(getString(R.string.skin))
            .datas(names)
            .currSelectPos(selectedPos)
            .onItemSelectedListener { _, pos ->
                if (wasDynamicEnabled) {
                    SkinManager.setDynamicColorEnabled(false)
                }
                if (selectedSkin != skins[pos] || wasDynamicEnabled) {
                    SkinManager.select(skins[pos])
                }
            }
            .onDismissListener(object : ListDialog.OnDismissListener {
                override fun onPreDismiss(data: String?, pos: Int) = Unit

                override fun onPostDismiss(data: String?, pos: Int) {
                    val changed = selectedSkin != SkinManager.current() ||
                        wasDynamicEnabled != SkinManager.isDynamicColorEnabled()
                    if (!changed) return
                    RecreateAnimation(hostActivity) {
                        SkinManager.recreateActivities()
                    }.start()
                }
            })
            .show()
    }

    private fun shareApp() {
        val shareText = "${AppManager.appName} · https://www.wanandroid.com"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        startActivity(Intent.createChooser(intent, getString(R.string.mine_cd_share)))
    }

    private fun requireLogin(): Boolean {
        if (appContainer.authManager.isLoggedIn) return true
        AuthActivity.startQuickLogin(requireContext())
        return false
    }

    companion object {
        @JvmStatic
        fun create(): MineFragment = MineFragment()
    }
}
