package per.goweii.wanandroid.feature.main.dialog

import android.annotation.SuppressLint
import android.app.Activity
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import per.goweii.anylayer.AnyLayer
import per.goweii.anylayer.Layer
import per.goweii.refactory.di.appContainer
import per.goweii.refactory.download.ApkDownloader
import per.goweii.refactory.download.DownloadState
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.core.ui.toast.ToastMaker
import per.goweii.wanandroid.core.util.coder.MD5Coder
import per.goweii.wanandroid.core.util.file.CacheUtils
import per.goweii.wanandroid.core.util.file.FileUtils
import per.goweii.wanandroid.feature.main.activity.InstallApkActivity
import java.io.File

/**
 * 版本更新下载弹窗（基于 OkHttp 5 + 协程 [ApkDownloader] 流式下载，替换旧 `RxDownload`）。
 */
class DownloadDialog private constructor(
    private val activity: Activity,
    private val isForce: Boolean,
    private val url: String,
    private val urlBackup: String?,
    private val onDismissListener: OnDismissListener?,
) {
    private var anyLayer: Layer? = null
    private var isAutoInstall: Boolean = true

    private var progressBar: ProgressBar? = null
    private var tvProgress: TextView? = null
    private var tvApkSize: TextView? = null
    private var tvState: TextView? = null
    private var tvSpeed: TextView? = null
    private var tvLine: TextView? = null
    private var apkFile: File? = null

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var downloadJob: Job? = null

    init {
        showDialog()
        startDownload()
    }

    fun setAutoInstall(autoInstall: Boolean): DownloadDialog = apply {
        isAutoInstall = autoInstall
    }

    private fun startDownload() {
        val urls = listOfNotNull(url.takeIf { it.isNotBlank() }, urlBackup?.takeIf { it.isNotBlank() })
        val fileName = "${MD5Coder.encode(url)}.apk"
        val targetFile = File(CacheUtils.getCacheDir(), fileName)

        downloadJob?.cancel()
        downloadJob = scope.launch {
            activity.appContainer.apkDownloader.download(urls = urls, targetFile = targetFile)
                .collect { state ->
                    when (state) {
                        DownloadState.Starting -> preDownload()
                        is DownloadState.Downloading -> {
                            if (state.contentLength > 0L) {
                                tvApkSize?.text = FileUtils.formatSize(state.contentLength.toDouble())
                                tvLine?.visibility = View.VISIBLE
                            }
                            setProgress(state.progressPercent)
                            val speedText = ApkDownloader.formatSpeed(state.bytesPerSecond)
                            if (speedText.isNotEmpty()) {
                                tvSpeed?.text = speedText
                            }
                        }

                        is DownloadState.Completed -> {
                            apkFile = state.file
                            setProgress(100)
                            if (isAutoInstall) {
                                tvState?.performClick()
                            }
                        }

                        is DownloadState.Failed -> {
                            ToastMaker.showShort(activity.getString(R.string.download_update_failed_tips))
                            dismiss()
                        }
                    }
                }
        }
    }

    private fun showDialog() {
        anyLayer = AnyLayer.dialog(activity)
            .setContentView(R.layout.dialog_download)
            .setBackgroundDimDefault()
            .setGravity(Gravity.CENTER)
            .setCancelableOnTouchOutside(false)
            .setCancelableOnClickKeyBack(false)
            .addOnBindDataListener { layer ->
                val ivClose = layer.requireView<ImageView>(R.id.iv_dialog_download_close)
                ivClose.visibility = if (isForce) View.GONE else View.VISIBLE
                progressBar = layer.requireView(R.id.pb_dialog_download)
                tvProgress = layer.requireView(R.id.tv_dialog_download_progress)
                tvApkSize = layer.requireView(R.id.tv_dialog_download_apk_size)
                tvState = layer.requireView(R.id.tv_dialog_download_state)
                tvSpeed = layer.requireView(R.id.tv_dialog_download_speed)
                tvLine = layer.requireView(R.id.tv_dialog_download_line)
            }
            .addOnClickListener({ _, _ ->
                val file = apkFile ?: return@addOnClickListener
                if (!isForce) {
                    dismiss()
                }
                InstallApkActivity.start(activity, file)
            }, R.id.tv_dialog_download_state)
            .addOnClickListener({ _, _ ->
                if (!isForce) {
                    dismiss()
                }
            }, R.id.iv_dialog_download_close)
            .addOnDismissListener(object : Layer.OnDismissListener {
                override fun onPreDismiss(layer: Layer) = Unit

                override fun onPostDismiss(layer: Layer) {
                    scope.cancel()
                    onDismissListener?.onDismiss()
                }
            })
        anyLayer?.show()
    }

    private fun preDownload() {
        progressBar?.max = 100
        progressBar?.progress = 0
        tvApkSize?.text = ""
        tvProgress?.text = ""
        tvSpeed?.text = ""
        tvState?.setText(R.string.dialog_download_state_downloading)
    }

    @SuppressLint("SetTextI18n")
    private fun setProgress(progress: Int) {
        progressBar?.progress = progress
        tvProgress?.text = "$progress%"
        if (progress >= 100) {
            tvState?.let { stateView ->
                stateView.setText(R.string.dialog_download_state_install)
                stateView.setTextColor(stateView.themeColor(R.attr.colorTextBrand))
            }
        }
    }

    private fun dismiss() {
        downloadJob?.cancel()
        anyLayer?.dismiss()
    }

    fun interface OnDismissListener {
        fun onDismiss()
    }

    companion object {
        @JvmStatic
        fun with(
            activity: Activity,
            isForce: Boolean,
            url: String,
            urlBackup: String?,
            onDismissListener: OnDismissListener?,
        ): DownloadDialog = DownloadDialog(activity, isForce, url, urlBackup, onDismissListener)
    }
}
