package com.ryan.wanandroid.module.mine.ui.fragment

import android.annotation.SuppressLint
import android.graphics.Color
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.core.graphics.drawable.toDrawable
import androidx.core.widget.NestedScrollView
import androidx.fragment.app.viewModels
import com.ryan.devdroid.ui.module.mine.ui.DevSettingActivity
import com.ryan.wanandroid.common.ext.collectIn
import com.ryan.wanandroid.common.ext.viewBinding
import com.ryan.wanandroid.common.utils.ImageLoader
import com.ryan.wanandroid.ui.mine.ui.activity.RecordActivity
import com.ryan.wanandroid.ui.mine.ui.activity.SettingActivity
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.Config
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmFragment
import com.ryan.wanandroid.core.utils.SmartRefreshUtils
import com.ryan.wanandroid.databinding.FragmentMineBinding
import com.ryan.wanandroid.event.LoginEvent
import com.ryan.wanandroid.event.MessageCountEvent
import com.ryan.wanandroid.event.MessageUpdateEvent
import com.ryan.wanandroid.event.UserInfoUpdateEvent
import com.ryan.wanandroid.model.UserInfoBean
import com.ryan.wanandroid.module.mine.ui.activity.AboutMeActivity
import com.ryan.wanandroid.module.mine.ui.activity.CoinActivity
import com.ryan.wanandroid.module.mine.ui.activity.CollectionActivity
import com.ryan.wanandroid.module.mine.ui.activity.MessageActivity
import com.ryan.wanandroid.module.mine.ui.activity.MineShareActivity
import com.ryan.wanandroid.module.mine.ui.activity.OpenActivity
import com.ryan.wanandroid.module.mine.ui.activity.UserInfoActivity
import com.ryan.wanandroid.module.mine.vm.MineViewModel
import com.ryan.wanandroid.utils.UserUtils
import com.scwang.smart.refresh.layout.api.RefreshFooter
import com.scwang.smart.refresh.layout.api.RefreshHeader
import com.scwang.smart.refresh.layout.simple.SimpleMultiListener
import kotlinx.coroutines.CoroutineScope
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

class MineFragment : BaseMvvmFragment() {
    override val vb: FragmentMineBinding by viewBinding(FragmentMineBinding::inflate)
    
    override val vm: MineViewModel by viewModels()
    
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
        
        if (!UserUtils.getInstance().isLogin()) {
            vm.logout()
            userInfoBean = null   // ⭐ 必须清本地缓存
            refreshUserInfo()
            setRefresh()
            return
        }
        
        // 登录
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
        vm.getMessageUnreadCount()
    }
    
    override val isRegisterEventBus: Boolean
        get() = true
    
    override fun initViews() {
        aiv_notification = vb.ab.getView(R.id.aiv_notification)
        tv_notification = vb.ab.getView(R.id.tv_notification)
        
        vb.civUserIcon.setOnClickListener(this)
        vb.tvUserName.setOnClickListener(this)
        vb.llCollect.setOnClickListener(this)
        vb.llReadLater.setOnClickListener(this)
        vb.llReadRecord.setOnClickListener(this)
        vb.llAboutMe.setOnClickListener(this)
        vb.llOpen.setOnClickListener(this)
        vb.llSetting.setOnClickListener(this)
        vb.llCoin.setOnClickListener(this)
        vb.llShare.setOnClickListener(this)
        
        aiv_notification.setOnClickListener {
            if (UserUtils.getInstance().doIfLogin(context)) {
                MessageActivity.start(requireContext())
                loadNotificationCount()
            }
        }
        
        vb.nsv.setOnScrollChangeListener(NestedScrollView.OnScrollChangeListener { _, _, scrollY, _, _ ->
            setIvBlurHeight(vb.rlUserInfo.measuredHeight - scrollY)
        })
        
        vb.srl.setOnMultiListener(object : SimpleMultiListener() {
            override fun onHeaderMoving(
                header: RefreshHeader,
                isDragging: Boolean,
                percent: Float,
                offset: Int,
                headerHeight: Int,
                maxDragHeight: Int
            ) {
                setIvBlurHeight(vb.rlUserInfo.measuredHeight - vb.nsv.scrollY + offset)
            }
            
            override fun onFooterMoving(
                footer: RefreshFooter,
                isDragging: Boolean,
                percent: Float,
                offset: Int,
                footerHeight: Int,
                maxDragHeight: Int
            ) {
                setIvBlurHeight(vb.rlUserInfo.measuredHeight - vb.nsv.scrollY - offset)
            }
        })
        
        mSmartRefreshUtils = SmartRefreshUtils.with(vb.srl)
        mSmartRefreshUtils.pureScrollMode()
        setRefresh()
    }
    
    private fun setIvBlurHeight(h: Int) {
        vb.ivBlur.layoutParams.height = maxOf(h, 0)
        vb.ivBlur.requestLayout()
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
        loadUserInfo()
        refreshUserInfo()
        loadNotificationCount()
    }
    
    private fun loadUserInfo() {
        if (UserUtils.getInstance().isLogin()) {
            vm.getUserInfo()
        }
    }
    
    private fun loadNotificationCount() {
        vm.getMessageUnreadCount()
    }
    
    
    private var userInfoBean: UserInfoBean? = null
    
    @SuppressLint("SetTextI18n")
    private fun refreshUserInfo() {
        if (UserUtils.getInstance().isLogin()) {
            val bean = UserUtils.getInstance().getLoginUser()
            ImageLoader.userIcon(vb.civUserIcon, bean.avatar)
            ImageLoader.userBlur(vb.ivBlur, bean.cover)
            vb.tvUserName.text = bean.username
            vb.llUserLevelRanking.visibility = View.VISIBLE
            userInfoBean?.let {
                vb.tvCoin.text = "${it.coinCount}"
                vb.tvUserLevel.text = "${it.level}"
                vb.tvUserRanking.text = "${it.rank}"
            } ?: run {
                vb.tvUserLevel.text = "--"
                vb.tvUserRanking.text = "--"
                vb.tvCoin.text = ""
            }
        } else {
            vb.civUserIcon.setImageDrawable(Color.TRANSPARENT.toDrawable())
            vb.ivBlur.setImageDrawable(Color.TRANSPARENT.toDrawable())
            vb.tvUserName.text = getString(R.string.go_to_sign_in)
            vb.llUserLevelRanking.visibility = View.INVISIBLE
            vb.tvUserLevel.text = "--"
            vb.tvUserRanking.text = "--"
            vb.tvCoin.text = ""
        }
    }
    
    override fun onSingleClick(v: View?) {
        when (v?.id) {
            R.id.ll_coin -> if (UserUtils.getInstance()
                    .doIfLogin(requireContext())
            ) CoinActivity.start(requireContext())
            
            R.id.civ_user_icon, R.id.tv_user_name -> if (UserUtils.getInstance()
                    .doIfLogin(requireContext())
            ) UserInfoActivity.start(requireContext())
            
            R.id.ll_share -> if (UserUtils.getInstance()
                    .doIfLogin(requireContext())
            ) MineShareActivity.start(requireContext())
            
            R.id.ll_collect -> if (UserUtils.getInstance()
                    .doIfLogin(requireContext())
            ) CollectionActivity.start(requireContext())
            
            R.id.ll_read_later -> RecordActivity.start(requireContext(), true)
            R.id.ll_read_record -> RecordActivity.start(requireContext(), false)
            R.id.ll_about_me -> AboutMeActivity.start(requireContext())
            R.id.ll_open -> OpenActivity.start(requireContext())
            R.id.ll_setting -> DevSettingActivity.start(requireContext())//SettingActivity.start(requireContext())
        }
    }
    
    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        
        vm.userInfoState.collectIn(scope) {
            // ⭐ 关键：拦截未登录状态
            if (!UserUtils.getInstance().isLogin()) return@collectIn
            
            it?.onSuccess { data ->
                userInfoBean = data
                getUserInfoSuccess(data)
            }?.onFailure {
                getUserInfoFail()
            }
        }
        
        vm.unreadMsgCountState.collectIn(scope) {
            // ⭐ 关键：未登录直接清0
            if (!UserUtils.getInstance().isLogin()) {
                getMessageUnreadCountSuccess(0)
                return@collectIn
            }
            getMessageUnreadCountSuccess(it)
        }
    }
    
    private fun getUserInfoSuccess(data: UserInfoBean) {
        mSmartRefreshUtils.success()
        vb.tvCoin.text = "${data.coinCount}"
        vb.llUserLevelRanking.visibility = View.VISIBLE
        vb.tvUserLevel.text = "${data.level}"
        vb.tvUserRanking.text = "${data.rank}"
    }
    
    private fun getUserInfoFail() {
        userInfoBean = null
        mSmartRefreshUtils.fail()
        vb.tvCoin.text = ""
        vb.tvUserLevel.text = "--"
        vb.tvUserRanking.text = "--"
    }
    
    private fun getMessageUnreadCountSuccess(count: Int) {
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