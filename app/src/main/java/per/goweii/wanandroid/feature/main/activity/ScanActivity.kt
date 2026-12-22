package per.goweii.wanandroid.feature.main.activity

import android.animation.Animator
import android.animation.ObjectAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.os.Build
import android.view.LayoutInflater
import android.view.View
import android.view.animation.DecelerateInterpolator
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
import per.goweii.wanandroid.core.base.BaseActivity
import per.goweii.wanandroid.core.util.LogUtils
import per.goweii.wanandroid.core.util.bitmap.BitmapUtils
import per.goweii.wanandroid.core.util.ext.gone
import per.goweii.wanandroid.core.util.ext.invisible
import per.goweii.wanandroid.core.util.ext.visible
import per.goweii.statusbarcompat.StatusBarCompat
import per.goweii.swipeback.SwipeBackAbility
import per.goweii.swipeback.SwipeBackDirection
import per.goweii.swipeback.SwipeBackTransformer
import per.goweii.wanandroid.R
import per.goweii.wanandroid.databinding.ActivityScanBinding
import per.goweii.wanandroid.feature.main.presenter.ScanPresenter
import per.goweii.wanandroid.feature.main.view.ScanView
import per.goweii.wanandroid.utils.PictureSelector
import per.goweii.wanandroid.utils.UrlOpenUtils

/**
 * @author CuiZhen
 * @date 2020/2/26
 */
class ScanActivity : BaseActivity<ScanPresenter, ActivityScanBinding>(), ScanView,
    SwipeBackAbility.Direction, SwipeBackAbility.Transformer {

    companion object {
        private const val REQ_CODE_SELECT_PIC = 3

        @JvmStatic
        fun start(activity: Activity) {
            val intent = Intent(activity, ScanActivity::class.java)
            activity.startActivity(intent)
            activity.overridePendingTransition(
                R.anim.swipeback_activity_open_bottom_in,
                R.anim.swipeback_activity_open_alpha_out
            )
        }

        @JvmStatic
        fun startForResult(activity: Activity, requestCode: Int) {
            val intent = Intent(activity, ScanActivity::class.java)
            activity.startActivityForResult(intent, requestCode)
            activity.overridePendingTransition(
                R.anim.swipeback_activity_open_bottom_in,
                R.anim.swipeback_activity_open_alpha_out
            )
        }
    }

    private var tvTipAnim: Animator? = null

    private var codeScanner: CodeScanner? = null

    @SwipeBackDirection
    override fun swipeBackDirection(): Int = SwipeBackDirection.BOTTOM

    override fun swipeBackTransformer(): SwipeBackTransformer? = null

    override fun applyDefaultBottomSystemBarInset(): Boolean = false

    override fun initViewBinding(inflater: LayoutInflater): ActivityScanBinding {
        return ActivityScanBinding.inflate(inflater)
    }

    override fun initPresenter(): ScanPresenter = ScanPresenter()

    override fun initView() {
        StatusBarCompat.transparent(this)
        binding.ivClose.setOnClickListener {
            finish()
        }
        binding.ivTorch.invisible()
        binding.ivAlbum.setOnClickListener {
            startAlbum()
        }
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
            R.anim.swipeback_activity_close_alpha_in,
            R.anim.swipeback_activity_close_bottom_out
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
            getString(R.string.scanning_the_qr_code_requires_camera_permission),
            getString(R.string.click_apply),
            {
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
                        getString(R.string.camera_permission_always_denied_tips),
                        getString(R.string.go_to_settings),
                        {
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
                        getString(R.string.camera_permission_denied_tips),
                        getString(R.string.reapply),
                        {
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            PictureSelector.select(this, REQ_CODE_SELECT_PIC)
            return
        }
        val storagePermission = PermissionLists.getReadExternalStoragePermission()
        if (XXPermissions.isGrantedPermission(this, storagePermission)) {
            PictureSelector.select(this, REQ_CODE_SELECT_PIC)
            return
        }
        showTip(
            getString(R.string.selecting_an_image_requires_storage_permissions),
            getString(R.string.click_apply),
            {
                hideTip()
                requestAlbumPermission()
            },
            getString(R.string.return_to_scan_the_code),
            {
                hideTip()
                startScan()
            },
        )
    }

    private fun requestAlbumPermission() {
        val storagePermission = PermissionLists.getReadExternalStoragePermission()
        XXPermissions.with(this)
            .permission(storagePermission)
            .request { _, deniedList ->
                if (deniedList.isEmpty()) {
                    PictureSelector.select(this, REQ_CODE_SELECT_PIC)
                    return@request
                }
                if (XXPermissions.isDoNotAskAgainPermissions(this, deniedList)) {
                    showTip(
                        getString(R.string.storage_permission_always_denied_tips),
                        getString(R.string.go_to_settings),
                        {
                            hideTip()
                            XXPermissions.startPermissionActivity(this, deniedList) { _, stillDenied ->
                                if (stillDenied.isEmpty()) {
                                    PictureSelector.select(this, REQ_CODE_SELECT_PIC)
                                } else {
                                    startScan()
                                }
                            }
                        },
                        getString(R.string.return_to_scan_the_code),
                        {
                            hideTip()
                            startScan()
                        },
                    )
                } else {
                    showTip(
                        getString(R.string.storage_permission_denied_tips),
                        getString(R.string.reapply),
                        {
                            hideTip()
                            requestAlbumPermission()
                        },
                        getString(R.string.return_to_scan_the_code),
                        {
                            hideTip()
                            startScan()
                        },
                    )
                }
            }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        when (requestCode) {
            REQ_CODE_SELECT_PIC -> {
                PictureSelector.result(resultCode, data)?.let {
                    BitmapUtils.getBitmapFromUri(context, it)?.let { bitmap ->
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
            UrlOpenUtils.with(result).open(context)
            finish()
        }, 300L)
    }

    private fun onAlbumQRCodeSuccess(result: String) {
        LogUtils.d("ScanActivity", "result=$result")
        window.decorView.postDelayed({
            UrlOpenUtils.with(result).open(context)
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
        binding.llTip ?: return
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
        tvTipAnim = ObjectAnimator.ofFloat(binding.llTip, "alpha", 0F, 1F).apply {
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
                    binding.llTip.visible()
                }
            })
            start()
        }
    }

    private fun hideTip() {
        cancelTipAnim()
        if (binding.llTip.visibility != View.VISIBLE) {
            return
        }
        binding.tvTipText.text = ""
        binding.tvTipBtnSure.text = ""
        binding.tvTipBtnCancel.text = ""
        binding.tvTipBtnCancel.gone()
        binding.tvTipBtnCancel.setOnClickListener(null)
        binding.llTip.setOnClickListener(null)
        tvTipAnim = ObjectAnimator.ofFloat(binding.llTip, "alpha", 1F, 0F).apply {
            duration = 300
            interpolator = DecelerateInterpolator()
            addListener(object : Animator.AnimatorListener {
                override fun onAnimationRepeat(animation: Animator) {
                }

                override fun onAnimationEnd(animation: Animator) {
                    binding.llTip.gone()
                }

                override fun onAnimationCancel(animation: Animator) {
                }

                override fun onAnimationStart(animation: Animator) {
                    binding.llTip.visible()
                }
            })
            start()
        }
    }
}