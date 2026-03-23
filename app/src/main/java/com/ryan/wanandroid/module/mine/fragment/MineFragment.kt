package com.ryan.wanandroid.module.mine.fragment

import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.widget.NestedScrollView
import com.ryan.droidlab.core.base.BaseFragment
import com.ryan.droidlab.core.utils.SmartRefreshUtils
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.Config
import com.ryan.wanandroid.databinding.FragmentMineBinding
import com.ryan.wanandroid.event.LoginEvent
import com.ryan.wanandroid.event.MessageCountEvent
import com.ryan.wanandroid.event.MessageUpdateEvent
import com.ryan.wanandroid.event.UserInfoUpdateEvent
import com.ryan.wanandroid.module.mine.activity.*
import com.ryan.wanandroid.module.mine.model.UserInfoBean
import com.ryan.wanandroid.module.mine.presenter.MinePresenter
import com.ryan.wanandroid.module.mine.view.MineView
import com.ryan.wanandroid.utils.ImageLoader
import com.ryan.wanandroid.utils.UserUtils
import com.scwang.smart.refresh.layout.api.RefreshFooter
import com.scwang.smart.refresh.layout.api.RefreshHeader
import com.scwang.smart.refresh.layout.simple.SimpleMultiListener
import android.widget.ImageView
import android.widget.TextView
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

class MineFragment : BaseFragment<MinePresenter, FragmentMineBinding>(), MineView {

    private lateinit var aiv_notification: ImageView
    private lateinit var tv_notification: TextView
    private lateinit var mSmartRefreshUtils: SmartRefreshUtils

    companion object {
        @JvmStatic
        fun create() = MineFragment()
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onLoginEvent(event: LoginEvent) {
        if (isDetached) return
        setRefresh()
        refreshUserInfo()
        loadUserInfo()
        loadNotificationCount()
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onUserInfoUpdateEvent(event: UserInfoUpdateEvent) {
        if (isDetached) return
        refreshUserInfo()
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onMessageUpdateEvent(event: MessageUpdateEvent) {
        if (isDetached) return
        presenter.getMessageUnreadCount()
    }

    override fun isRegisterEventBus() = true

    override fun initViewBinding(inflater: LayoutInflater, container: ViewGroup?) =
        FragmentMineBinding.inflate(inflater, container, false)

    override fun initPresenter() = MinePresenter()

    override fun initView() {
        aiv_notification = binding.ab.getView(R.id.aiv_notification)
        tv_notification = binding.ab.getView(R.id.tv_notification)

        binding.civUserIcon.setOnClickListener(this)
        binding.tvUserName.setOnClickListener(this)
        binding.llCollect.setOnClickListener(this)
        binding.llReadLater.setOnClickListener(this)
        binding.llReadRecord.setOnClickListener(this)
        binding.llAboutMe.setOnClickListener(this)
        binding.llOpen.setOnClickListener(this)
        binding.llSetting.setOnClickListener(this)
        binding.llCoin.setOnClickListener(this)
        binding.llShare.setOnClickListener(this)

        aiv_notification.setOnClickListener {
            if (UserUtils.getInstance().doIfLogin(context)) {
                MessageActivity.start(requireContext())
                loadNotificationCount()
            }
        }

        binding.nsv.setOnScrollChangeListener(NestedScrollView.OnScrollChangeListener { _, _, scrollY, _, _ ->
            setIvBlurHeight(binding.rlUserInfo.measuredHeight - scrollY)
        })

        binding.srl.setOnMultiListener(object : SimpleMultiListener() {
            override fun onHeaderMoving(
                header: RefreshHeader, isDragging: Boolean, percent: Float,
                offset: Int, headerHeight: Int, maxDragHeight: Int
            ) {
                setIvBlurHeight(binding.rlUserInfo.measuredHeight - binding.nsv.scrollY + offset)
            }

            override fun onFooterMoving(
                footer: RefreshFooter, isDragging: Boolean, percent: Float,
                offset: Int, footerHeight: Int, maxDragHeight: Int
            ) {
                setIvBlurHeight(binding.rlUserInfo.measuredHeight - binding.nsv.scrollY - offset)
            }
        })

        mSmartRefreshUtils = SmartRefreshUtils.with(binding.srl)
        mSmartRefreshUtils.pureScrollMode()
        setRefresh()
    }

    private fun setIvBlurHeight(h: Int) {
        binding.ivBlur.layoutParams.height = maxOf(h, 0)
        binding.ivBlur.requestLayout()
    }

    private fun setRefresh() {
        if (UserUtils.getInstance().isLogin()) {
            mSmartRefreshUtils.setRefreshListener {
                loadUserInfo()
                loadNotificationCount()
            }
        } else {
            mSmartRefreshUtils.setRefreshListener(null)
        }
    }

    override fun loadData() {
        refreshUserInfo()
        loadNotificationCount()
    }

    private fun loadUserInfo() {
        if (UserUtils.getInstance().isLogin()) {
            presenter.getUserInfo()
        }
    }

    private fun loadNotificationCount() {
        presenter.getMessageUnreadCount()
    }

    override fun onVisible(isFirstVisible: Boolean) {
        super.onVisible(isFirstVisible)
        if (isFirstVisible) loadUserInfo()
    }

    @SuppressLint("SetTextI18n")
    private fun refreshUserInfo() {
        if (UserUtils.getInstance().isLogin()) {
            val bean = UserUtils.getInstance().getLoginUser()
            ImageLoader.userIcon(binding.civUserIcon, bean.avatar)
            ImageLoader.userBlur(binding.ivBlur, bean.cover)
            binding.tvUserName.text = bean.username
            binding.llUserLevelRanking.visibility = View.VISIBLE
            presenter.mUserInfoBean?.let {
                binding.tvCoin.text = "${it.coinCount}"
                binding.tvUserLevel.text = "${it.level}"
                binding.tvUserRanking.text = "${it.rank}"
            } ?: run {
                binding.tvUserLevel.text = "--"
                binding.tvUserRanking.text = "--"
                binding.tvCoin.text = ""
            }
        } else {
            binding.civUserIcon.setImageDrawable(ColorDrawable(Color.TRANSPARENT))
            binding.ivBlur.setImageDrawable(ColorDrawable(Color.TRANSPARENT))
            binding.tvUserName.text = getString(R.string.go_to_sign_in)
            binding.llUserLevelRanking.visibility = View.INVISIBLE
            binding.tvUserLevel.text = "--"
            binding.tvUserRanking.text = "--"
            binding.tvCoin.text = ""
        }
    }

    override fun onClick(v: View) {
        super.onClick(v)
    }

    override fun onClick2(v: View) {
        when (v.id) {
            R.id.ll_coin ->
                if (UserUtils.getInstance().doIfLogin(requireContext())) CoinActivity.start(requireContext())
            R.id.civ_user_icon, R.id.tv_user_name ->
                if (UserUtils.getInstance().doIfLogin(requireContext())) UserInfoActivity.start(requireContext())
            R.id.ll_share ->
                if (UserUtils.getInstance().doIfLogin(requireContext())) MineShareActivity.start(requireContext())
            R.id.ll_collect ->
                if (UserUtils.getInstance().doIfLogin(requireContext())) CollectionActivity.start(requireContext())
            R.id.ll_read_later -> ReadLaterActivity.start(requireContext())
            R.id.ll_read_record -> ReadRecordActivity.start(requireContext())
            R.id.ll_about_me -> AboutMeActivity.start(requireContext())
            R.id.ll_open -> OpenActivity.start(requireContext())
            R.id.ll_setting -> SettingActivity.start(requireContext())
        }
    }

    override fun getUserInfoSuccess(code: Int, data: UserInfoBean) {
        mSmartRefreshUtils.success()
        binding.tvCoin.text = "${data.coinCount}"
        binding.llUserLevelRanking.visibility = View.VISIBLE
        binding.tvUserLevel.text = "${data.level}"
        binding.tvUserRanking.text = "${data.rank}"
    }

    override fun getUserInfoFail(code: Int, msg: String) {
        mSmartRefreshUtils.fail()
        binding.tvCoin.text = ""
        binding.tvUserLevel.text = "--"
        binding.tvUserRanking.text = "--"
    }

    override fun getMessageUnreadCountSuccess(count: Int) {
        MessageCountEvent.post(count)
        if (count > 0) {
            tv_notification.visibility = View.VISIBLE
            tv_notification.text = if (count > Config.NOTIFICATION_MAX_SHOW_COUNT) {
                "${Config.NOTIFICATION_MAX_SHOW_COUNT}+"
            } else {
                "$count"
            }
        } else {
            tv_notification.visibility = View.GONE
        }
    }
}