package com.ryan.wanandroid.ui.module.mine.ui.activity

import android.Manifest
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
import com.ryan.devdroid.core.glide.GlideHelper
import com.ryan.wanandroid.common.base.mvvm.ui.BaseMvvmActivity
import com.ryan.wanandroid.common.base.mvvm.vm.onError
import com.ryan.wanandroid.common.base.mvvm.vm.onSuccess
import com.ryan.wanandroid.common.permission.PermissionUtils
import com.ryan.wanandroid.common.utils.ext.collectIn
import com.ryan.wanandroid.common.utils.ext.viewBinding
import com.ryan.devdroid.common.ui.widget.ToastMaker
import com.ryan.wanandroid.BuildConfig
import com.ryan.wanandroid.R
import com.ryan.wanandroid.databinding.ActivityAboutMeBinding
import com.ryan.wanandroid.model.model.DeveloperInfoModel
import com.ryan.wanandroid.ui.module.mine.vm.DeveloperInfoViewModel
import com.ryan.wanandroid.utils.ImageLoader
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.ryan.wanandroid.utils.router.Router
import com.ryan.wanandroid.utils.utils.AppInfoUtils
import com.ryan.wanandroid.utils.utils.AppOpenUtils
import com.ryan.wanandroid.utils.utils.CopyUtils
import com.ryan.wanandroid.utils.utils.LogUtils
import com.ryan.wanandroid.utils.utils.RandomUtils
import com.ryan.wanandroid.utils.utils.bitmap.BitmapUtils
import kotlinx.coroutines.CoroutineScope
import per.goweii.actionbarex.common.ActionBarCommon
import per.goweii.anypermission.RequestListener
import per.goweii.anypermission.RuntimeRequester
import per.goweii.percentimageview.percentimageview.PercentImageView

/**
 * 开发者信息页面
 *
 */
class DeveloperInfoFragment : BaseMvvmActivity() {
    
    override val vb: ActivityAboutMeBinding by viewBinding(ActivityAboutMeBinding::inflate)
    override val vm: DeveloperInfoViewModel by viewModels()
    
    companion object {
        private const val REQUEST_CODE_PERMISSION = 1
        
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, DeveloperInfoFragment::class.java))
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
    
    private var developerInfoModel: DeveloperInfoModel? = null
    
    
    private var mRuntimeRequester: RuntimeRequester? = null
    
    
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
            val key = String.Companion.format(
                BuildConfig.WANPWD_FORMAT,
                BuildConfig.WANPWD_TYPE_ABOUTME,
                RandomUtils.randomLetter(10)
            )
            val s = String.format(content, key)
            LogUtils.d("UserPageActivity", s)
            CopyUtils.copyText(s)
            ToastMaker.showShort(getString(R.string.copied))
        }
        
        changeVisible(View.INVISIBLE, civ_icon, tv_name, tv_sign)
        changeVisible(View.GONE, ll_github, ll_jianshu, ll_qq, ll_qq_group)
    }
    
    override fun loadData() {
        vm.getAboutMe()
        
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
            R.id.piv_zfb_qrcode -> mRuntimeRequester = PermissionUtils.request(
                object : RequestListener {
                    override fun onSuccess() {
                        saveZFBQrcode()
                    }
                    
                    override fun onFailed() {}
                },
                this,
                REQUEST_CODE_PERMISSION,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
                Manifest.permission.READ_EXTERNAL_STORAGE
            )
            
            R.id.piv_wx_qrcode -> mRuntimeRequester = PermissionUtils.request(
                object : RequestListener {
                    override fun onSuccess() {
                        saveWXQrcode()
                    }
                    
                    override fun onFailed() {}
                },
                this,
                REQUEST_CODE_PERMISSION,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
                Manifest.permission.READ_EXTERNAL_STORAGE
            )
        }
    }
    
    
    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        mRuntimeRequester?.onActivityResult(requestCode)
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
            it.onSuccess { data ->
                developerInfoModel = data.data!!
                getAboutMeSuccess(data.data!!)
            }.onError { e ->
                getAboutMeFailed(e.message ?: " 未知错误")
            }
        }
    }
    
    private fun getAboutMeSuccess(data: DeveloperInfoModel) {
        ImageLoader.image(piv_zfb_qrcode, data.zfbQrCode)
        ImageLoader.image(piv_wx_qrcode, data.wxQrCode)
        
        GlideHelper.with(this).asBitmap().load(data.avatar).getBitmap {
                ImageLoader.userIcon(civ_icon, data.avatar)
                ImageLoader.userBlur(iv_blur, data.avatar)
                iv_blur.alpha = 0f
                iv_blur.post {
                    changeViewAlpha(iv_blur, 0f, 1f, 600)
                    changeViewSize(iv_blur, 2f, 1f, 1000)
                }
            }
        
        val targets = mutableListOf<View>()
        targets.add(civ_icon)
        if (!TextUtils.isEmpty(data.developerName)) {
            tv_name.text = data.developerName
            targets.add(tv_name)
        }
        if (!TextUtils.isEmpty(data.sign)) {
            tv_sign.text = data.sign
            targets.add(tv_sign)
        }
        if (!TextUtils.isEmpty(data.github)) {
            tv_github.text = data.github
            targets.add(ll_github)
        }
        if (!TextUtils.isEmpty(data.jianshu)) {
            tv_jianshu.text = data.jianshu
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
        val bean = developerInfoModel ?: return
        if (AppInfoUtils.isAppInstalled(this, AppInfoUtils.PackageName.QQ)) {
            if (AppOpenUtils.openQQChat(this, bean.qq)) return
        }
        CopyUtils.copyText(bean.qq)
        ToastMaker.showShort(getString(R.string.copied))
    }
    
    private fun openQQGroup() {
        val bean = developerInfoModel ?: return
        if (AppInfoUtils.isAppInstalled(this, AppInfoUtils.PackageName.QQ)) {
            if (!TextUtils.isEmpty(bean.qqGroupKey)) {
                if (AppOpenUtils.joinQQGroup(this, bean.qqGroupKey)) return
            }
        }
        CopyUtils.copyText(bean.qqGroup)
        ToastMaker.showShort(getString(R.string.copied))
    }
    
    private fun saveQQQrcode() {
        val bean = developerInfoModel ?: return
        GlideHelper.with(this).asBitmap().load(bean.qqQrCode).getBitmap { data ->
                if (BitmapUtils.saveGallery(
                        data, "${bean.developerName}_qq_qrcode_${System.currentTimeMillis()}"
                    )
                ) {
                    ToastMaker.showShort(getString(R.string.save_successful))
                    AppOpenUtils.openQQ(this)
                } else {
                    ToastMaker.showShort(getString(R.string.save_failed))
                }
            }
    }
    
    private fun saveZFBQrcode() {
        val bean = developerInfoModel ?: return
        GlideHelper.with(this).asBitmap().load(bean.zfbQrCode).getBitmap { data ->
                if (BitmapUtils.saveGallery(
                        data, "${bean.developerName}_zfb_qrcode_${System.currentTimeMillis()}"
                    )
                ) {
                    ToastMaker.showShort(getString(R.string.save_successful))
                    AppOpenUtils.openZFBScan(this)
                } else {
                    ToastMaker.showShort(getString(R.string.save_failed))
                }
            }
    }
    
    private fun saveWXQrcode() {
        val bean = developerInfoModel ?: return
        GlideHelper.with(this).asBitmap().load(bean.wxQrCode).getBitmap { data ->
                if (BitmapUtils.saveGallery(
                        data, "${bean.developerName}_wx_qrcode_${System.currentTimeMillis()}"
                    )
                ) {
                    ToastMaker.showShort(getString(R.string.save_successful))
                    AppOpenUtils.openWechatQRCode(this)
                } else {
                    ToastMaker.showShort(getString(R.string.save_failed))
                }
            }
    }
}