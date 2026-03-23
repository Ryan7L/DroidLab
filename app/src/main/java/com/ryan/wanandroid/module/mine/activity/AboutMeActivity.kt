package com.ryan.wanandroid.module.mine.activity

import android.Manifest
import android.animation.Animator
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.text.TextUtils
import android.view.LayoutInflater
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.TextView
import com.daimajia.swipe.SwipeLayout
import com.ryan.droidlab.core.base.BaseActivity
import com.ryan.droidlab.core.glide.GlideHelper
import com.ryan.droidlab.core.permission.PermissionUtils
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.droidlab.utils.CopyUtils
import com.ryan.droidlab.utils.LogUtils
import com.ryan.droidlab.utils.RandomUtils
import com.ryan.droidlab.utils.listener.SimpleCallback
import com.ryan.wanandroid.BuildConfig
import com.ryan.wanandroid.R
import com.ryan.wanandroid.databinding.ActivityAboutMeBinding
import com.ryan.wanandroid.module.mine.model.AboutMeBean
import com.ryan.wanandroid.module.mine.presenter.AboutMePresenter
import com.ryan.wanandroid.module.mine.view.AboutMeView
import com.ryan.wanandroid.utils.ImageLoader
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.ryan.wanandroid.utils.router.Router
import per.goweii.actionbarex.common.ActionBarCommon
import per.goweii.anypermission.RuntimeRequester
import per.goweii.percentimageview.percentimageview.PercentImageView

class AboutMeActivity : BaseActivity<AboutMePresenter, ActivityAboutMeBinding>(), AboutMeView {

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

    private var mRuntimeRequester: RuntimeRequester? = null

    override fun initViewBinding(inflater: LayoutInflater) =
        ActivityAboutMeBinding.inflate(inflater)

    override fun initPresenter() = AboutMePresenter()

    override fun initView() {
        abc = binding.abc
        sl = binding.sl
        iv_blur = binding.ivBlur
        civ_icon = binding.developerInfo.civIcon
        tv_name = binding.developerInfo.tvName
        tv_sign = binding.developerInfo.tvSign
        tv_github = binding.developerInfo.tvGithub
        tv_jianshu = binding.developerInfo.tvJianshu
        ll_github = binding.developerInfo.llGithub
        ll_jianshu = binding.developerInfo.llJianshu
        ll_qq = binding.developerInfo.llQq
        ll_qq_group = binding.developerInfo.llQqGroup
        tv_qq = binding.developerInfo.tvQq
        tv_qq_group = binding.developerInfo.tvQqGroup
        rl_info = binding.developerInfo.rlInfo
        rl_reward = binding.sponsor.rlReward
        piv_zfb_qrcode = binding.sponsor.pivZfbQrcode
        piv_wx_qrcode = binding.sponsor.pivWxQrcode

        ll_github.setOnClickListener(this)
        ll_jianshu.setOnClickListener(this)
        ll_qq.setOnClickListener(this)
        ll_qq_group.setOnClickListener(this)
        piv_zfb_qrcode.setOnClickListener(this)
        piv_wx_qrcode.setOnClickListener(this)

        abc.setOnRightTextClickListener {
            val content = getString(R.string.your_friend_orders_you_a_coffee_for_two)
            val key = String.format(BuildConfig.WANPWD_FORMAT, BuildConfig.WANPWD_TYPE_ABOUTME, RandomUtils.randomLetter(10))
            val s = String.format(content, key)
            LogUtils.d("UserPageActivity", s)
            CopyUtils.copyText(s)
            ToastMaker.showShort(getString(R.string.copied))
        }

        changeVisible(View.INVISIBLE, civ_icon, tv_name, tv_sign)
        changeVisible(View.GONE, ll_github, ll_jianshu, ll_qq, ll_qq_group)
    }

    override fun loadData() {
        presenter.getAboutMe()

        val uri = Router.getUriFrom(intent)
        if (uri != null) {
            val secondFloor = uri.getBooleanQueryParameter("second_floor", false)
            if (secondFloor) {
                sl.post { sl.open(true, true, SwipeLayout.DragEdge.Bottom) }
            }
        }
    }

    override fun onClick(v: View) {
        super.onClick(v)
    }

    override fun onClick2(v: View) {
        when (v.id) {
            R.id.ll_github ->
                UrlOpenUtils.with(tv_github.text.toString())
                    .title(tv_name.text.toString())
                    .open(context)
            R.id.ll_jianshu ->
                UrlOpenUtils.with(tv_jianshu.text.toString())
                    .title(tv_name.text.toString())
                    .open(context)
            R.id.ll_qq -> presenter.openQQChat()
            R.id.ll_qq_group -> presenter.openQQGroup()
            R.id.piv_zfb_qrcode ->
                mRuntimeRequester = PermissionUtils.request(
                    object : per.goweii.anypermission.RequestListener {
                        override fun onSuccess() { presenter.saveZFBQrcode() }
                        override fun onFailed() {}
                    },
                    context, REQUEST_CODE_PERMISSION,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE,
                    Manifest.permission.READ_EXTERNAL_STORAGE
                )
            R.id.piv_wx_qrcode ->
                mRuntimeRequester = PermissionUtils.request(
                    object : per.goweii.anypermission.RequestListener {
                        override fun onSuccess() { presenter.saveWXQrcode() }
                        override fun onFailed() {}
                    },
                    context, REQUEST_CODE_PERMISSION,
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

    override fun getAboutMeSuccess(code: Int, data: AboutMeBean) {
        ImageLoader.image(piv_zfb_qrcode, data.zfb_qrcode)
        ImageLoader.image(piv_wx_qrcode, data.wx_qrcode)

        GlideHelper.with(context)
            .asBitmap()
            .load(data.icon)
            .getBitmap(object : SimpleCallback<Bitmap> {
                override fun onResult(bitmap: Bitmap) {
                    ImageLoader.userIcon(civ_icon, data.icon)
                    ImageLoader.userBlur(iv_blur, data.icon)
                    iv_blur.alpha = 0f
                    iv_blur.post {
                        changeViewAlpha(iv_blur, 0f, 1f, 600)
                        changeViewSize(iv_blur, 2f, 1f, 1000)
                    }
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
        if (!TextUtils.isEmpty(data.qq_group)) {
            tv_qq_group.text = data.qq_group
            targets.add(ll_qq_group)
        }

        civ_icon.post {
            changeViewSize(civ_icon, 0f, 1f, 300)
            doDelayShowAnim(800, 60, *targets.toTypedArray())
        }
    }

    override fun getAboutMeFailed(code: Int, msg: String) {
        ToastMaker.showShort(msg)
    }
}