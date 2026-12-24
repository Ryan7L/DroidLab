package per.goweii.wanandroid.feature.main.activity

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.WindowCompat
import com.hjq.permissions.XXPermissions
import com.hjq.permissions.permission.PermissionLists
import per.goweii.codex.decoder.CodeDecoder
import per.goweii.codex.decorator.beep.BeepDecorator
import per.goweii.codex.decorator.gesture.GestureDecorator
import per.goweii.codex.decorator.vibrate.VibrateDecorator
import per.goweii.codex.processor.zxing.ZXingMultiDecodeQRCodeProcessor
import per.goweii.codex.processor.zxing.ZXingMultiScanQRCodeProcessor
import per.goweii.codex.scanner.CameraProxy
import per.goweii.codex.scanner.CodeScanner
import per.goweii.wanandroid.base.BaseBindingActivity
import per.goweii.wanandroid.ext.applySystemBarsPadding
import per.goweii.swipeback.SwipeBackAbility
import per.goweii.swipeback.SwipeBackDirection
import per.goweii.swipeback.SwipeBackTransformer
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.util.LogUtils
import per.goweii.wanandroid.core.util.bitmap.BitmapUtils
import per.goweii.wanandroid.core.util.ext.gone
import per.goweii.wanandroid.core.util.ext.invisible
import per.goweii.wanandroid.core.util.ext.visible
import per.goweii.wanandroid.databinding.ActivityScanBinding
import per.goweii.wanandroid.utils.UrlOpenUtils

/**
 * 二维码扫描页（Kotlin + `BaseBindingActivity` + Activity Result `PickVisualMedia` 免存储权限选图）。
 */
class ScanActivity :
    BaseBindingActivity<ActivityScanBinding>(ActivityScanBinding::inflate),
    SwipeBackAbility.Direction,
    SwipeBackAbility.Transformer {

    private var tvTipAnim: Animator? = null
    private var codeScanner: CodeScanner? = null

    private val pickMediaLauncher =
        registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            handlePickedImage(uri)
        }

    override val applyDefaultBottomSystemBarInset: Boolean = false

    @SwipeBackDirection
    override fun swipeBackDirection(): Int = SwipeBackDirection.BOTTOM

    override fun swipeBackTransformer(): SwipeBackTransformer? = null

    override fun initView(savedInstanceState: Bundle?) {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        binding.scanControls.applySystemBarsPadding(left = true, right = true, bottom = true)
        binding.llTip.applySystemBarsPadding(left = true, top = true, right = true, bottom = true)
        binding.ivClose.setOnClickListener { finish() }
        binding.ivTorch.invisible()
        binding.ivAlbum.setOnClickListener { startAlbum() }
        binding.ivTorch.setOnClickListener {
            codeScanner?.enableTorch(!binding.ivTorch.isSelected)
        }
        codeScanner = binding.codeScanner.apply {
            cameraProxyLiveData.observe(this@ScanActivity) { cameraProxy ->
                cameraProxy?.torchState?.observe(this@ScanActivity) { torchState ->
                    when (torchState) {
                        CameraProxy.TORCH_ON -> binding.ivTorch.isSelected = true
                        CameraProxy.TORCH_OFF -> binding.ivTorch.isSelected = false
                    }
                }
            }
            addProcessor(ZXingMultiScanQRCodeProcessor())
            addDecorator(
                binding.frozenView,
                binding.finderView,
                BeepDecorator(),
                VibrateDecorator(),
                GestureDecorator(),
            )
            onFound { results ->
                onQRCodeSuccess(results.first().text)
            }
            bindToLifecycle(this@ScanActivity)
        }
        startScan()
    }

    override fun onDestroy() {
        super.onDestroy()
        cancelTipAnim()
    }

    override fun finish() {
        super.finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(
            R.anim.swipeback_activity_close_alpha_in,
            R.anim.swipeback_activity_close_bottom_out,
        )
    }

    @SuppressLint("MissingPermission")
    private fun startScan() {
        val cameraPermission = PermissionLists.getCameraPermission()
        if (XXPermissions.isGrantedPermission(this, cameraPermission)) {
            binding.ivTorch.visible()
            binding.finderView.visible()
            codeScanner?.startScan()
            return
        }
        showTip(
            text = getString(R.string.scanning_the_qr_code_requires_camera_permission),
            btnSure = getString(R.string.click_apply),
            onSure = {
                hideTip()
                requestCameraPermission()
            },
        )
    }

    @SuppressLint("MissingPermission")
    private fun requestCameraPermission() {
        val cameraPermission = PermissionLists.getCameraPermission()
        XXPermissions.with(this)
            .permission(cameraPermission)
            .request { _, deniedList ->
                if (deniedList.isEmpty()) {
                    binding.ivTorch.visible()
                    binding.finderView.visible()
                    codeScanner?.startScan()
                    return@request
                }
                if (XXPermissions.isDoNotAskAgainPermissions(this, deniedList)) {
                    showTip(
                        text = getString(R.string.camera_permission_always_denied_tips),
                        btnSure = getString(R.string.go_to_settings),
                        onSure = {
                            hideTip()
                            XXPermissions.startPermissionActivity(this, deniedList) { _, stillDenied ->
                                if (stillDenied.isEmpty()) {
                                    binding.ivTorch.visible()
                                    binding.finderView.visible()
                                    codeScanner?.startScan()
                                } else {
                                    startScan()
                                }
                            }
                        },
                    )
                } else {
                    showTip(
                        text = getString(R.string.camera_permission_denied_tips),
                        btnSure = getString(R.string.reapply),
                        onSure = {
                            hideTip()
                            requestCameraPermission()
                        },
                    )
                }
            }
    }

    private fun stopScan() {
        binding.ivTorch.invisible()
        binding.finderView.invisible()
        codeScanner?.stopScan()
    }

    private fun startAlbum() {
        stopScan()
        pickMediaLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    private fun handlePickedImage(uri: Uri?) {
        if (uri == null) {
            startScan()
            return
        }
        val bitmap = BitmapUtils.getBitmapFromUri(this, uri)
        if (bitmap == null) {
            showTip(
                text = getString(R.string.failed_to_open_the_image),
                btnSure = getString(R.string.return_to_scan_the_code),
                onSure = {
                    hideTip()
                    startScan()
                },
            )
            return
        }
        val decoder = CodeDecoder(ZXingMultiDecodeQRCodeProcessor())
        decoder.decode(
            bitmap,
            onSuccess = { results ->
                onQRCodeSuccess(results.first().text)
            },
            onFailure = {
                showTip(
                    text = getString(R.string.no_qr_code_is_recognized),
                    btnSure = getString(R.string.return_to_scan_the_code),
                    onSure = {
                        hideTip()
                        startScan()
                    },
                )
            },
        )
    }

    private fun onQRCodeSuccess(result: String) {
        LogUtils.d("ScanActivity", "result=$result")
        window.decorView.postDelayed({
            if (!isFinishing && !isDestroyed) {
                UrlOpenUtils.with(result).open(this)
                finish()
            }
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
        onCancel: View.OnClickListener? = null,
    ) {
        binding.tvTipText.text = text
        binding.tvTipBtnSure.text = btnSure
        if (btnCancel.isNullOrEmpty()) {
            binding.tvTipBtnCancel.gone()
        } else {
            binding.tvTipBtnCancel.visible()
            binding.tvTipBtnCancel.text = btnCancel
            binding.tvTipBtnCancel.setOnClickListener(onCancel)
        }
        binding.llTip.setOnClickListener(onSure)
        cancelTipAnim()
        tvTipAnim = ObjectAnimator.ofFloat(binding.llTip, "alpha", 0f, 1f).apply {
            duration = 300L
            interpolator = DecelerateInterpolator()
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationStart(animation: Animator) {
                    binding.llTip.visible()
                }
            })
            start()
        }
    }

    private fun hideTip() {
        cancelTipAnim()
        if (binding.llTip.visibility != View.VISIBLE) return
        binding.tvTipText.text = ""
        binding.tvTipBtnSure.text = ""
        binding.tvTipBtnCancel.text = ""
        binding.tvTipBtnCancel.gone()
        binding.tvTipBtnCancel.setOnClickListener(null)
        binding.llTip.setOnClickListener(null)
        tvTipAnim = ObjectAnimator.ofFloat(binding.llTip, "alpha", 1f, 0f).apply {
            duration = 300L
            interpolator = DecelerateInterpolator()
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationStart(animation: Animator) {
                    binding.llTip.visible()
                }

                override fun onAnimationEnd(animation: Animator) {
                    binding.llTip.gone()
                }
            })
            start()
        }
    }

    companion object {
        @JvmStatic
        fun start(activity: Activity) {
            activity.startActivity(Intent(activity, ScanActivity::class.java))
            @Suppress("DEPRECATION")
            activity.overridePendingTransition(
                R.anim.swipeback_activity_open_bottom_in,
                R.anim.swipeback_activity_open_alpha_out,
            )
        }
    }
}
