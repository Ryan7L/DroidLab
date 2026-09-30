package com.ryan.wanandroid.feature.mine.ui.activity

import android.animation.Animator
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.text.TextUtils
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.TextView
import androidx.activity.viewModels
import com.daimajia.swipe.SwipeLayout
import com.hjq.permissions.XXPermissions
import com.hjq.permissions.permission.PermissionLists
import com.ryan.dev.common.utils.AppManager
import com.ryan.dev.domain.model.DeveloperInfoMode
import com.ryan.wanandroid.BuildConfig
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.ext.collectIn
import com.ryan.wanandroid.common.ext.copy
import com.ryan.wanandroid.common.ext.randomLetter
import com.ryan.wanandroid.common.ext.saveToGallery
import com.ryan.wanandroid.common.ext.viewBinding
import com.ryan.wanandroid.common.toast.ToastMaker
import com.ryan.wanandroid.common.utils.AppOpenUtils
import com.ryan.wanandroid.common.utils.ImageLoader
import com.ryan.wanandroid.common.utils.UrlOpenUtils
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.wanandroid.core.image.GlideHelper
import com.ryan.wanandroid.core.router.Router
import com.ryan.wanandroid.databinding.ActivityAboutMeBinding
import com.ryan.wanandroid.feature.mine.vm.AboutMeViewModel
import kotlinx.coroutines.CoroutineScope
import per.goweii.actionbarex.common.ActionBarCommon
import per.goweii.percentimageview.percentimageview.PercentImageView

class AboutMeActivity : BaseMvvmActivity() {
    
    override val vb: ActivityAboutMeBinding by viewBinding(ActivityAboutMeBinding::inflate)
    override val vm: AboutMeViewModel by viewModels()
    
    companion object {
        private const val REQUEST_CODE_PERMISSION = 1
        
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, AboutMeActivity::class.java))
        }
    }
    
    private lateinit var abc: ActionBarCommon
    private lateinit var sl: SwipeLayout
    private lateinit var iv_blur: ImageView
    private lateinit var civ_icon: ImageView
    private lateinit var tv_name: TextView
    private lateinit var tv_sign: TextView
    private lateinit var ll_github: LinearLayout
    private lateinit var ll_jianshu: LinearLayout
    private lateinit var ll_qq: LinearLayout
    private lateinit var ll_qq_group: LinearLayout
    private lateinit var tv_github: TextView
    private lateinit var tv_jianshu: TextView
    private lateinit var tv_qq: TextView
    private lateinit var tv_qq_group: TextView
    private lateinit var rl_info: RelativeLayout
    private lateinit var rl_reward: RelativeLayout
    private lateinit var piv_zfb_qrcode: PercentImageView
    private lateinit var piv_wx_qrcode: PercentImageView
    
    private var developerInfo: DeveloperInfoMode? = null
    
    
    override fun initViews() {
        abc = vb.abc
        sl = vb.sl
        iv_blur = vb.ivBlur
        civ_icon = vb.developerInfo.civIcon
        tv_name = vb.developerInfo.tvName
        tv_sign = vb.developerInfo.tvSign
        tv_github = vb.developerInfo.tvGithub
        tv_jianshu = vb.developerInfo.tvJianshu
        ll_github = vb.developerInfo.llGithub
        ll_jianshu = vb.developerInfo.llJianshu
        ll_qq = vb.developerInfo.llQq
        ll_qq_group = vb.developerInfo.llQqGroup
        tv_qq = vb.developerInfo.tvQq
        tv_qq_group = vb.developerInfo.tvQqGroup
        rl_info = vb.developerInfo.rlInfo
        rl_reward = vb.sponsor.rlReward
        piv_zfb_qrcode = vb.sponsor.pivZfbQrcode
        piv_wx_qrcode = vb.sponsor.pivWxQrcode
        
        ll_github.setOnClickListener(this)
        ll_jianshu.setOnClickListener(this)
        ll_qq.setOnClickListener(this)
        ll_qq_group.setOnClickListener(this)
        piv_zfb_qrcode.setOnClickListener(this)
        piv_wx_qrcode.setOnClickListener(this)
        
        abc.setOnRightTextClickListener {
            val content = getString(R.string.your_friend_orders_you_a_coffee_for_two)
            val key = String.format(
                BuildConfig.WANPWD_FORMAT, BuildConfig.WANPWD_TYPE_ABOUTME, 10.randomLetter()
            )
            val s = String.format(content, key)

//            LogUtils.d("UserPageActivity", s)
            s.copy()
            ToastMaker.showShort(getString(R.string.copied))
        }
        
        changeVisible(View.INVISIBLE, civ_icon, tv_name, tv_sign)
        changeVisible(View.GONE, ll_github, ll_jianshu, ll_qq, ll_qq_group)
    }
    
    override fun loadData() {
        vm.getDeveloperInfo()
        
        val uri = Router.getUriFrom(intent)
        if (uri != null) {
            val secondFloor = uri.getBooleanQueryParameter("second_floor", false)
            if (secondFloor) {
                sl.post { sl.open(true, true, SwipeLayout.DragEdge.Bottom) }
            }
        }
    }
    
    override fun onSingleClick(v: View?) {
        when (v?.id) {
            R.id.ll_github -> UrlOpenUtils.with(tv_github.text.toString())
                .title(tv_name.text.toString()).open(this)
            
            R.id.ll_jianshu -> UrlOpenUtils.Companion.with(tv_jianshu.text.toString())
                .title(tv_name.text.toString()).open(this)
            
            R.id.ll_qq -> openQQChat()
            R.id.ll_qq_group -> openQQGroup()
            R.id.piv_zfb_qrcode -> saveQrCode(QrCodeType.WX_QRCODE)
            
            R.id.piv_wx_qrcode -> saveQrCode(QrCodeType.WX_QRCODE)
        }
    }
    
    private fun changeVisible(visible: Int, vararg views: View) {
        views.forEach { it.visibility = visible }
    }
    
    private fun changeViewSize(target: View, from: Float, to: Float, dur: Long) {
        ValueAnimator.ofFloat(from, to).apply {
            duration = dur
            interpolator = DecelerateInterpolator()
            addUpdateListener { animator ->
                val f = animator.animatedValue as Float
                target.scaleX = f
                target.scaleY = f
            }
            start()
        }
    }
    
    private fun changeViewAlpha(target: View, from: Float, to: Float, dur: Long) {
        ObjectAnimator.ofFloat(target, "alpha", from, to).apply {
            duration = dur
            interpolator = DecelerateInterpolator()
            start()
        }
    }
    
    private fun doDelayShowAnim(dur: Long, delay: Long, vararg targets: View) {
        targets.forEachIndexed { i, target ->
            target.alpha = 0f
            val animatorY = ObjectAnimator.ofFloat(target, "translationY", 100f, 0f)
            val animatorA = ObjectAnimator.ofFloat(target, "alpha", 0f, 1f)
            animatorY.duration = dur
            animatorA.duration = (dur * 0.618f).toLong()
            AnimatorSet().apply {
                playTogether(animatorA, animatorY)
                interpolator = DecelerateInterpolator()
                startDelay = delay * i
                addListener(object : Animator.AnimatorListener {
                    override fun onAnimationStart(animation: Animator) {
                        changeVisible(View.VISIBLE, target)
                    }
                    
                    override fun onAnimationEnd(animation: Animator) {}
                    override fun onAnimationCancel(animation: Animator) {}
                    override fun onAnimationRepeat(animation: Animator) {}
                })
                start()
            }
        }
    }
    
    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.aboutMeState.collectIn(scope) {
            it?.onSuccess { data ->
//                LogUtils.i(this::class.java.name,"getAboutMeSuccess")
                developerInfo = data
                getDeveloperInfoSuccess(data)
            }?.onFailure { e ->
//                LogUtils.i(this::class.java.name,"getAboutMeFailed")
                getAboutMeFailed(e.message ?: getString(R.string.unknown_error))
            }
        }
    }
    
    private fun getDeveloperInfoSuccess(data: DeveloperInfoMode) {
        ImageLoader.image(piv_zfb_qrcode, data.alipayQrUrl)
        ImageLoader.image(piv_wx_qrcode, data.wechatQrUrl)
        
        GlideHelper.with(this).asBitmap().load(data.avatar).getBitmap(onSuccess = {
            ImageLoader.userIcon(civ_icon, data.avatar)
            ImageLoader.userBlur(iv_blur, data.avatar)
            iv_blur.alpha = 0f
            iv_blur.post {
                changeViewAlpha(iv_blur, 0f, 1f, 600)
                changeViewSize(iv_blur, 2f, 1f, 1000)
            }
        })
        
        val targets = mutableListOf<View>()
        targets.add(civ_icon)
        if (!TextUtils.isEmpty(data.name)) {
            tv_name.text = data.name
            targets.add(tv_name)
        }
        if (!TextUtils.isEmpty(data.desc)) {
            tv_sign.text = data.desc
            targets.add(tv_sign)
        }
        if (!TextUtils.isEmpty(data.githubUrl)) {
            tv_github.text = data.githubUrl
            targets.add(ll_github)
        }
        if (!TextUtils.isEmpty(data.jianshuUrl)) {
            tv_jianshu.text = data.jianshuUrl
            targets.add(ll_jianshu)
        }
        if (!TextUtils.isEmpty(data.qq)) {
            tv_qq.text = data.qq
            targets.add(ll_qq)
        }
        if (!TextUtils.isEmpty(data.qqGroup)) {
            tv_qq_group.text = data.qqGroup
            targets.add(ll_qq_group)
        }
        
        civ_icon.post {
            changeViewSize(civ_icon, 0f, 1f, 300)
            doDelayShowAnim(800, 60, *targets.toTypedArray())
        }
    }
    
    private fun getAboutMeFailed(msg: String) {
        ToastMaker.showShort(msg)
    }
    
    private fun openQQChat() {
        val bean = developerInfo ?: return
        if (AppManager.isAppInstalled("com.tencent.mobileqq")) {
            if (AppOpenUtils.openQQChat(this, bean.qq)) return
        }
        bean.qq.copy()
        ToastMaker.showShort(getString(R.string.copied))
    }
    
    private fun openQQGroup() {
        val bean = developerInfo ?: return
        if (AppManager.isAppInstalled("com.tencent.mobileqq")) {
            if (!TextUtils.isEmpty(bean.qqGroupKey)) {
                if (AppOpenUtils.joinQQGroup(this, bean.qqGroupKey)) return
            }
        }
        bean.qqGroup.copy()
        ToastMaker.showShort(getString(R.string.copied))
    }
    
    enum class QrCodeType(val fileName: String) {
        WX_QRCODE("wx_qrcode"), ZFB_QRCODE("zfb_qrcode"), QQ_QRCODE("qq_qrcode")
    }
    
    
    private fun saveQrCode(type: QrCodeType) {
        val data = developerInfo ?: return
        fun saveBitmap() {
            val (url, action) = when (type) {
                QrCodeType.WX_QRCODE -> data.wechatQrUrl to { AppOpenUtils.openWechatQRCode(this) }
                QrCodeType.ZFB_QRCODE -> data.alipayQrUrl to { AppOpenUtils.openZFBScan(this) }
                QrCodeType.QQ_QRCODE -> data.qqQrUrl to { AppOpenUtils.openQQ(this) }
            }
            GlideHelper.with(this).asBitmap().load(url).getBitmap(onSuccess = {
                it.saveToGallery(
                    this, "${data.name}_${type.fileName}_${System.currentTimeMillis()}"
                )?.let {
                    ToastMaker.showShort(getString(R.string.save_successful))
                    action.invoke()
                } ?: run {
                    ToastMaker.showShort(getString(R.string.save_failed))
                }
            })
        }
        if (!XXPermissions.isGrantedPermission(
                this, PermissionLists.getManageExternalStoragePermission()
            )
        ) {
            XXPermissions.with(this)
                .permission(PermissionLists.getManageExternalStoragePermission())
                .request { grantedList, deniedList ->
                    if (deniedList.isEmpty()) {
                        saveBitmap()
                    } else {
                        ToastMaker.showShort(getString(R.string.save_failed))
                    }
                }
        } else {
            saveBitmap()
        }
        
    }
    
    
}