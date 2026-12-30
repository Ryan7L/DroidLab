package per.goweii.wanandroid.ui.dialog

import androidx.core.view.isGone
import androidx.core.view.isVisible
import android.content.Context
import android.content.DialogInterface
import android.os.Bundle
import android.view.View
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.ext.showSafely
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.app.runtime.AppManager
import per.goweii.wanandroid.databinding.DialogUpdateBinding
import per.goweii.wanandroid.ui.base.BaseBindingDialogFragment

/**
 * 版本更新提示弹窗（M3 设计对齐版：向上升级图标 + 版本标题与渠道副标题 + 可滚动更新日志 + 当前版本/发布日期对比信息条）。
 */
class UpdateDialog private constructor(
    private val context: Context,
) {
    private var test: Boolean = false
    private var url: String? = null
    private var urlBackup: String? = null
    private var versionCode: Int = 0
    private var versionName: String? = null
    private var time: String? = null
    private var description: String? = null
    private var force: Boolean = false

    private var onDismissListener: OnDismissListener? = null
    private var onUpdateListener: OnUpdateListener? = null

    fun setTest(test: Boolean): UpdateDialog = apply { this.test = test }

    fun setUrl(url: String?): UpdateDialog = apply { this.url = url }

    fun setUrlBackup(urlBackup: String?): UpdateDialog = apply { this.urlBackup = urlBackup }

    fun setForce(force: Boolean): UpdateDialog = apply { this.force = force }

    fun setVersionCode(versionCode: Int): UpdateDialog = apply { this.versionCode = versionCode }

    fun setVersionName(versionName: String?): UpdateDialog = apply { this.versionName = versionName }

    fun setTime(time: String?): UpdateDialog = apply { this.time = time }

    fun setDescription(description: String?): UpdateDialog = apply { this.description = description }

    fun setOnUpdateListener(onUpdateListener: OnUpdateListener?): UpdateDialog = apply {
        this.onUpdateListener = onUpdateListener
    }

    fun setOnDismissListener(onDismissListener: OnDismissListener?): UpdateDialog = apply {
        this.onDismissListener = onDismissListener
    }

    fun show() {
        UpdateDialogFragment().apply {
            arguments = Bundle().apply {
                putBoolean(ARG_TEST, test)
                putString(ARG_URL, url)
                putString(ARG_URL_BACKUP, urlBackup)
                putInt(ARG_VERSION_CODE, versionCode)
                putString(ARG_VERSION_NAME, versionName)
                putString(ARG_TIME, time)
                putString(ARG_DESCRIPTION, description)
                putBoolean(ARG_FORCE, force)
            }
            this.onUpdateListener = this@UpdateDialog.onUpdateListener
            this.onDismissListener = this@UpdateDialog.onDismissListener
        }.showSafely(context, TAG)
    }

    class UpdateDialogFragment :
        BaseBindingDialogFragment<DialogUpdateBinding>(DialogUpdateBinding::inflate) {

            override val centerInWindow: Boolean = true

        internal var onUpdateListener: OnUpdateListener? = null
        internal var onDismissListener: OnDismissListener? = null
        private var dismissNotified: Boolean = false

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            val args = arguments
            if (args == null) {
                dismissAllowingStateLoss()
                return
            }
            isCancelable = !args.getBoolean(ARG_FORCE, false)
        }

        override fun initView(savedInstanceState: Bundle?) {
            val args = arguments ?: return
            val isTest = args.getBoolean(ARG_TEST, false)
            val url = args.getString(ARG_URL)
            val urlBackup = args.getString(ARG_URL_BACKUP)
            val versionCode = args.getInt(ARG_VERSION_CODE, 0)
            val versionName = args.getString(ARG_VERSION_NAME).orEmpty().trim()
            val time = args.getString(ARG_TIME).orEmpty().trim()
            val description = args.getString(ARG_DESCRIPTION)
            val isForce = args.getBoolean(ARG_FORCE, false)

            val baseTitle = getString(
                if (isTest) R.string.dialog_update_test_title else R.string.dialog_update_title,
            )
            val formattedVersion = versionName.takeIf { it.isNotEmpty() }
                ?.let { if (it.startsWith("v", ignoreCase = true)) it else "v$it" }
            binding.tvDialogUpdateTitle.text = if (formattedVersion != null) {
                "$baseTitle $formattedVersion"
            } else {
                baseTitle
            }

            binding.tvDialogUpdateSubtitle.setText(
                if (isTest) R.string.update_type_beta else R.string.update_type_stable,
            )
            binding.tvDialogUpdateSubtitle.setTextColor(
                binding.tvDialogUpdateSubtitle.themeColor(
                    if (isTest) {
                        com.google.android.material.R.attr.colorTertiary
                    } else {
                        androidx.appcompat.R.attr.colorPrimary
                    },
                ),
            )

            binding.tvDialogUpdateDescription.text = description

            binding.tvDialogUpdateCurrentVersion.text = getString(
                R.string.update_current_version_fmt,
                AppManager.versionName,
            )
            if (time.isEmpty()) {
                binding.tvDialogUpdateTime.isGone = true
            } else {
                binding.tvDialogUpdateTime.isVisible = true
                binding.tvDialogUpdateTime.text = getString(R.string.update_release_date_fmt, time)
            }

            binding.tvDialogUpdateNo.visibility = if (isForce) View.GONE else View.VISIBLE

            binding.tvDialogUpdateYes.setOnClickListener {
                dismissAllowingStateLoss()
                onUpdateListener?.onDownload(url.orEmpty(), urlBackup.orEmpty(), isForce)
            }
            binding.tvDialogUpdateNo.setOnClickListener {
                dismissAllowingStateLoss()
                onUpdateListener?.onIgnore(versionName, versionCode)
            }
        }

        override fun onDismiss(dialog: DialogInterface) {
            super.onDismiss(dialog)
            if (!dismissNotified) {
                dismissNotified = true
                onDismissListener?.onDismiss()
            }
        }
    }

    interface OnUpdateListener {
        fun onDownload(url: String, urlBackup: String, isForce: Boolean)
        fun onIgnore(versionName: String, versionCode: Int)
    }

    fun interface OnDismissListener {
        fun onDismiss()
    }

    companion object {
        private const val TAG = "UpdateDialogFragment"
        private const val ARG_TEST = "arg_test"
        private const val ARG_URL = "arg_url"
        private const val ARG_URL_BACKUP = "arg_url_backup"
        private const val ARG_VERSION_CODE = "arg_version_code"
        private const val ARG_VERSION_NAME = "arg_version_name"
        private const val ARG_TIME = "arg_time"
        private const val ARG_DESCRIPTION = "arg_description"
        private const val ARG_FORCE = "arg_force"

        @JvmStatic
        fun with(context: Context): UpdateDialog = UpdateDialog(context)
    }
}
