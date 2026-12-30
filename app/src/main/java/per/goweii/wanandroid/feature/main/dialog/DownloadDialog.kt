package per.goweii.wanandroid.feature.main.dialog

import java.io.File
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.R
import android.annotation.SuppressLint
import per.goweii.wanandroid.ui.base.BaseBindingDialogFragment
import android.app.Activity
import android.content.DialogInterface
import android.os.Bundle
import android.view.View
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.core.download.ApkDownloader
import per.goweii.wanandroid.core.download.DownloadState
import per.goweii.wanandroid.core.ext.showSafely
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.core.ext.md5
import per.goweii.wanandroid.core.util.file.CacheUtils
import per.goweii.wanandroid.core.util.file.FileUtils
import per.goweii.wanandroid.databinding.DialogDownloadBinding
import per.goweii.wanandroid.feature.main.activity.InstallApkActivity

/**
 * 版本更新下载弹窗（M3 28dp 圆角进度卡片 + OkHttp 5 协程 [ApkDownloader] 流式下载）。
 */
class DownloadDialog private constructor(
    private val fragment: DownloadDialogFragment,
) {
    fun setAutoInstall(autoInstall: Boolean): DownloadDialog = apply {
        fragment.isAutoInstall = autoInstall
    }

    class DownloadDialogFragment :
        BaseBindingDialogFragment<DialogDownloadBinding>(DialogDownloadBinding::inflate) {

            override val centerInWindow: Boolean = true

        internal var isAutoInstall: Boolean = true
        internal var onDismissListener: OnDismissListener? = null

        private var isForce: Boolean = false
        private var url: String = ""
        private var urlBackup: String? = null
        private var apkFile: File? = null
        private var downloadJob: Job? = null
        private var dismissNotified: Boolean = false

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            isCancelable = false
            val args = arguments
            if (args == null) {
                dismissAllowingStateLoss()
                return
            }
            isForce = args.getBoolean(ARG_FORCE, false)
            url = args.getString(ARG_URL).orEmpty()
            urlBackup = args.getString(ARG_URL_BACKUP)
        }

        override fun initView(savedInstanceState: Bundle?) {
            binding.ivDialogDownloadClose.visibility = if (isForce) View.GONE else View.VISIBLE
            binding.ivDialogDownloadClose.setOnClickListener {
                if (!isForce) {
                    dismissAllowingStateLoss()
                }
            }
            binding.tvDialogDownloadState.setOnClickListener {
                val file = apkFile ?: return@setOnClickListener
                val hostActivity = activity ?: return@setOnClickListener
                if (!isForce) {
                    dismissAllowingStateLoss()
                }
                InstallApkActivity.start(hostActivity, file)
            }
        }

        override fun loadData() {
            if (url.isBlank() && urlBackup.isNullOrBlank()) {
                dismissAllowingStateLoss()
                return
            }
            startDownload()
        }

        override fun onDestroyView() {
            downloadJob?.cancel()
            downloadJob = null
            super.onDestroyView()
        }

        override fun onDismiss(dialog: DialogInterface) {
            downloadJob?.cancel()
            downloadJob = null
            super.onDismiss(dialog)
            if (!dismissNotified) {
                dismissNotified = true
                onDismissListener?.onDismiss()
            }
        }

        private fun startDownload() {
            val hostContext = context ?: return
            val urls = listOfNotNull(url.takeIf { it.isNotBlank() }, urlBackup?.takeIf { it.isNotBlank() })
            val fileName = "${url.md5()}.apk"
            val targetFile = File(CacheUtils.getApkCacheDir(hostContext), fileName)

            downloadJob?.cancel()
            downloadJob = viewLifecycleOwner.lifecycleScope.launch {
                hostContext.appContainer.apkDownloader.download(urls = urls, targetFile = targetFile)
                    .collect { state ->
                        if (view == null) return@collect
                        when (state) {
                            DownloadState.Starting -> preDownload()
                            is DownloadState.Downloading -> {
                                if (state.contentLength > 0L) {
                                    binding.tvDialogDownloadApkSize.text = getString(
                                        R.string.download_size_fmt,
                                        FileUtils.formatSize(state.contentLength.toDouble()),
                                    )
                                }
                                setProgress(state.progressPercent)
                                val speedText = ApkDownloader.formatSpeed(state.bytesPerSecond)
                                if (speedText.isNotEmpty()) {
                                    binding.tvDialogDownloadSpeed.text = speedText
                                }
                            }

                            is DownloadState.Completed -> {
                                apkFile = state.file
                                setProgress(100)
                                if (isAutoInstall) {
                                    binding.tvDialogDownloadState.performClick()
                                }
                            }

                            is DownloadState.Failed -> {
                                ToastMaker.showShort(getString(R.string.download_update_failed_tips))
                                dismissAllowingStateLoss()
                            }
                        }
                    }
            }
        }

        private fun preDownload() {
            binding.pbDialogDownload.max = 100
            binding.pbDialogDownload.progress = 0
            binding.tvDialogDownloadApkSize.text = ""
            binding.tvDialogDownloadProgress.text = ""
            binding.tvDialogDownloadSpeed.text = ""
            binding.tvDialogDownloadState.setText(R.string.dialog_download_state_downloading)
        }

        @SuppressLint("SetTextI18n")
        private fun setProgress(progress: Int) {
            binding.pbDialogDownload.progress = progress
            binding.tvDialogDownloadProgress.text = "$progress%"
            if (progress >= 100) {
                binding.tvDialogDownloadState.setText(R.string.dialog_download_state_install)
                binding.tvDialogDownloadState.setTextColor(
                    binding.tvDialogDownloadState.themeColor(androidx.appcompat.R.attr.colorPrimary),
                )
            }
        }
    }

    fun interface OnDismissListener {
        fun onDismiss()
    }

    companion object {
        private const val TAG = "DownloadDialogFragment"
        private const val ARG_FORCE = "arg_force"
        private const val ARG_URL = "arg_url"
        private const val ARG_URL_BACKUP = "arg_url_backup"

        @JvmStatic
        fun with(
            activity: Activity,
            isForce: Boolean,
            url: String,
            urlBackup: String?,
            onDismissListener: OnDismissListener?,
        ): DownloadDialog {
            val fragment = DownloadDialogFragment().apply {
                arguments = Bundle().apply {
                    putBoolean(ARG_FORCE, isForce)
                    putString(ARG_URL, url)
                    putString(ARG_URL_BACKUP, urlBackup)
                }
                this.onDismissListener = onDismissListener
            }
            if (!fragment.showSafely(activity, TAG)) {
                onDismissListener?.onDismiss()
            }
            return DownloadDialog(fragment)
        }
    }
}
