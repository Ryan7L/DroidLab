package com.ryan.wanandroid.ui.module.main.ui.activity

import android.Manifest
import android.animation.Animator
import android.animation.ObjectAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.activity.viewModels
import com.ryan.wanandroid.common.base.mvvm.ui.BaseMvvmActivity
import com.ryan.wanandroid.common.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.common.utils.ext.viewBinding
import com.ryan.wanandroid.R
import com.ryan.wanandroid.databinding.ActivityScanBinding
import com.ryan.wanandroid.utils.PictureSelector
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.ryan.wanandroid.utils.utils.LogUtils
import com.ryan.wanandroid.utils.utils.bitmap.BitmapUtils
import com.ryan.wanandroid.utils.utils.ext.gone
import com.ryan.wanandroid.utils.utils.ext.invisible
import com.ryan.wanandroid.utils.utils.ext.visible
import per.goweii.anypermission.AnyPermission
import per.goweii.anypermission.RequestListener
import per.goweii.anypermission.RuntimeRequester
import per.goweii.codex.decoder.CodeDecoder
import per.goweii.codex.decorator.beep.BeepDecorator
import per.goweii.codex.decorator.gesture.GestureDecorator
import per.goweii.codex.decorator.vibrate.VibrateDecorator
import per.goweii.codex.processor.zxing.ZXingMultiDecodeQRCodeProcessor
import per.goweii.codex.processor.zxing.ZXingMultiScanQRCodeProcessor
import per.goweii.codex.scanner.CameraProxy
import per.goweii.codex.scanner.CodeScanner
import per.goweii.statusbarcompat.StatusBarCompat
import per.goweii.swipeback.SwipeBackAbility
import per.goweii.swipeback.SwipeBackDirection
import per.goweii.swipeback.SwipeBackTransformer
import kotlin.math.min

/**
 * 二维码扫描页面
 */
class ScanActivity : BaseMvvmActivity(), SwipeBackAbility.Direction, SwipeBackAbility.Transformer {
    override val vb: ActivityScanBinding by viewBinding(ActivityScanBinding::inflate)
    override val vm: BaseViewModel by viewModels()

    companion object {
        private const val REQ_CODE_PERMISSION_CAMERA = 1
        private const val REQ_CODE_PERMISSION_ALBUM = 2
        private const val REQ_CODE_SELECT_PIC = 3

        @JvmStatic
        fun start(activity: Activity) {
            val intent = Intent(activity, ScanActivity::class.java)
            activity.startActivity(intent)
            activity.overridePendingTransition(
                R.anim.swipeback_activity_open_bottom_in, R.anim.swipeback_activity_open_alpha_out
            )
        }

        @JvmStatic
        fun startForResult(activity: Activity, requestCode: Int) {
            val intent = Intent(activity, ScanActivity::class.java)
            activity.startActivityForResult(intent, requestCode)
            activity.overridePendingTransition(
                R.anim.swipeback_activity_open_bottom_in, R.anim.swipeback_activity_open_alpha_out
            )
        }
    }

    private var mRuntimeRequester: RuntimeRequester? = null
    private var tvTipAnim: Animator? = null

    private var codeScanner: CodeScanner? = null

    @SwipeBackDirection
    override fun swipeBackDirection(): Int = SwipeBackDirection.BOTTOM

    override fun swipeBackTransformer(): SwipeBackTransformer? = null


    override fun initViews() {
        StatusBarCompat.transparent(this)
        vb.ivClose.setOnClickListener {
            finish()
        }
        vb.ivTorch.invisible()
        vb.ivAlbum.setOnClickListener {
            startAlbum()
        }
        vb.ivTorch.setOnClickListener {
            codeScanner?.enableTorch(!vb.ivTorch.isSelected)
        }
        codeScanner = vb.codeScanner.apply {
            cameraProxyLiveData.observe(this@ScanActivity) { cameraProxy ->
                cameraProxy?.torchState?.observe(this@ScanActivity) { torchState ->
                    when (torchState) {
                        CameraProxy.TORCH_ON -> vb.ivTorch.isSelected = true
                        CameraProxy.TORCH_OFF -> vb.ivTorch.isSelected = false
                    }
                }
            }
            addProcessor(ZXingMultiScanQRCodeProcessor())
            addDecorator(
                vb.frozenView,
                vb.finderView,
                BeepDecorator(),
                VibrateDecorator(),
                GestureDecorator()
            )
            onFound {
                onScanQRCodeSuccess(it.first().text)
            }
            bindToLifecycle(this@ScanActivity)
        }
        startScan()
    }

    override fun loadData() {
    }

    override fun onDestroy() {
        super.onDestroy()
        cancelTipAnim()
    }

    override fun finish() {
        super.finish()
        overridePendingTransition(
            R.anim.swipeback_activity_close_alpha_in, R.anim.swipeback_activity_close_bottom_out
        )
    }

    private fun startScan() {
        mRuntimeRequester = AnyPermission.with(this).runtime(REQ_CODE_PERMISSION_CAMERA)
            .permissions(Manifest.permission.CAMERA).onBeforeRequest { _, executor ->
                showTip(
                    getString(R.string.scanning_the_qr_code_requires_camera_permission),
                    getString(R.string.click_apply),
                    {
                        hideTip()
                        executor.execute()
                    })
            }.onBeenDenied { _, executor ->
                showTip(
                    getString(R.string.camera_permission_denied_tips),
                    getString(R.string.reapply),
                    {
                        hideTip()
                        executor.execute()
                    })
            }.onGoSetting { _, executor ->
                showTip(
                    getString(R.string.camera_permission_always_denied_tips),
                    getString(R.string.go_to_settings),
                    {
                        hideTip()
                        executor.execute()
                    })
            }.request(object : RequestListener {
                @SuppressLint("MissingPermission")
                override fun onSuccess() {
                    vb.ivTorch.visible()
                    vb.finderView.visible()
                    codeScanner?.startScan()
                }

                override fun onFailed() {
                    showTip(
                        getString(R.string.unable_to_get_camera_permissions),
                        getString(R.string.click_get),
                        {
                            hideTip()
                            startScan()
                        })
                }
            })
    }

    private fun stopScan() {
        vb.ivTorch.invisible()
        vb.finderView.invisible()
        codeScanner?.stopScan()
    }

    private fun startAlbum() {
        stopScan()
        mRuntimeRequester = AnyPermission.with(this).runtime(REQ_CODE_PERMISSION_ALBUM)
            .permissions(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            .onBeforeRequest { _, executor ->
                showTip(
                    getString(R.string.selecting_an_image_requires_storage_permissions),
                    getString(R.string.click_apply),
                    {
                        hideTip()
                        executor.execute()
                    },
                    getString(R.string.return_to_scan_the_code),
                    {
                        hideTip()
                        executor.cancel()
                    })
            }.onBeenDenied { _, executor ->
                showTip(
                    getString(R.string.storage_permission_denied_tips),
                    getString(R.string.reapply),
                    {
                        hideTip()
                        executor.execute()
                    },
                    getString(R.string.return_to_scan_the_code),
                    {
                        hideTip()
                        executor.cancel()
                    })
            }.onGoSetting { _, executor ->
                showTip(
                    getString(R.string.storage_permission_always_denied_tips),
                    getString(R.string.go_to_settings),
                    {
                        hideTip()
                        executor.execute()
                    },
                    getString(R.string.return_to_scan_the_code),
                    {
                        hideTip()
                        executor.cancel()
                    })
            }.request(object : RequestListener {
                override fun onSuccess() {
                    PictureSelector.select(this@ScanActivity, REQ_CODE_SELECT_PIC)
                }

                override fun onFailed() {
                    startScan()
                }
            })
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        when (requestCode) {
            REQ_CODE_PERMISSION_CAMERA -> {
                mRuntimeRequester?.onActivityResult(requestCode)
            }

            REQ_CODE_PERMISSION_ALBUM -> {
                mRuntimeRequester?.onActivityResult(requestCode)
            }

            REQ_CODE_SELECT_PIC -> {
                PictureSelector.result(resultCode, data)?.let {
                    BitmapUtils.getBitmapFromUri(this, it)?.let { bitmap ->
                        val decoder = CodeDecoder(ZXingMultiDecodeQRCodeProcessor())
                        decoder.decode(bitmap, onSuccess = { results ->
                            onAlbumQRCodeSuccess(results.first().text)
                        }, onFailure = {
                            showTip(
                                getString(R.string.no_qr_code_is_recognized),
                                getString(R.string.return_to_scan_the_code),
                                {
                                    hideTip()
                                    startScan()
                                })
                        })
                    } ?: showTip(
                        getString(R.string.failed_to_open_the_image),
                        getString(R.string.return_to_scan_the_code),
                        {
                            hideTip()
                            startScan()
                        })
                } ?: startScan()
            }
        }
    }

    private fun onScanQRCodeSuccess(result: String) {
        LogUtils.d("ScanActivity", "result=$result")
        window.decorView.postDelayed({
            UrlOpenUtils.with(result).open(this)
            finish()
        }, 300L)
    }

    private fun onAlbumQRCodeSuccess(result: String) {
        LogUtils.d("ScanActivity", "result=$result")
        window.decorView.postDelayed({
            UrlOpenUtils.with(result).open(this)
            finish()
        }, 300L)
    }

    private fun cancelTipAnim() {
        tvTipAnim?.cancel()
        tvTipAnim = null
    }

    private fun showTip(
        text: String,
        btnSure: String,
        onSure: View.OnClickListener,
        btnCancel: String? = null,
        onCancel: View.OnClickListener? = null
    ) {
        vb.llTip ?: return
        vb.tvTipText.text = text
        vb.tvTipBtnSure.text = btnSure
        if (btnCancel.isNullOrEmpty()) {
            vb.tvTipBtnCancel.gone()
        } else {
            vb.tvTipBtnCancel.visible()
            vb.tvTipBtnCancel.text = btnCancel
            vb.tvTipBtnCancel.setOnClickListener(onCancel)
        }
        vb.llTip.setOnClickListener(onSure)
        cancelTipAnim()
        tvTipAnim = ObjectAnimator.ofFloat(vb.llTip, "alpha", 0F, 1F).apply {
            duration = 300
            interpolator = DecelerateInterpolator()
            addListener(object : Animator.AnimatorListener {
                override fun onAnimationRepeat(animation: Animator) {
                }

                override fun onAnimationEnd(animation: Animator) {
                }

                override fun onAnimationCancel(animation: Animator) {
                }

                override fun onAnimationStart(animation: Animator) {
                    vb.llTip.visible()
                }
            })
            start()
        }
    }

    private fun hideTip() {
        cancelTipAnim()
        if (vb.llTip.visibility != View.VISIBLE) {
            return
        }
        vb.tvTipText.text = ""
        vb.tvTipBtnSure.text = ""
        vb.tvTipBtnCancel.text = ""
        vb.tvTipBtnCancel.gone()
        vb.tvTipBtnCancel.setOnClickListener(null)
        vb.llTip.setOnClickListener(null)
        tvTipAnim = ObjectAnimator.ofFloat(vb.llTip, "alpha", 1F, 0F).apply {
            duration = 300
            interpolator = DecelerateInterpolator()
            addListener(object : Animator.AnimatorListener {
                override fun onAnimationRepeat(animation: Animator) {
                }

                override fun onAnimationEnd(animation: Animator) {
                    vb.llTip.gone()
                }

                override fun onAnimationCancel(animation: Animator) {
                }

                override fun onAnimationStart(animation: Animator) {
                    vb.llTip.visible()
                }
            })
            start()
        }
    }

    fun getBitmapFromPath(path: String): Bitmap? {
        val uri = BitmapUtils.getImageContentUri(this, path)
        uri ?: return null
        val bm = getBitmapFromUri(this, uri)
        bm ?: return null
        return bm
    }

    private fun getBitmapFromUri(context: Context, uri: Uri): Bitmap? {
        try {
            val parcelFileDescriptor = context.contentResolver.openFileDescriptor(uri, "r")
            parcelFileDescriptor ?: return null
            val fileDescriptor = parcelFileDescriptor.fileDescriptor
            val newOpts = BitmapFactory.Options()
            newOpts.inJustDecodeBounds = true
            BitmapFactory.decodeFileDescriptor(fileDescriptor, null, newOpts)// 此时返回bm为空
            val w = newOpts.outWidth.toFloat()
            val h = newOpts.outHeight.toFloat()
            val s = 720f
            var be = (min(w, h) / s).toInt()
            if (be < 1) be = 1
            newOpts.inSampleSize = be
            newOpts.inJustDecodeBounds = false
            val image = BitmapFactory.decodeFileDescriptor(fileDescriptor, null, newOpts)
            parcelFileDescriptor.close()
            return image
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return null
    }
}