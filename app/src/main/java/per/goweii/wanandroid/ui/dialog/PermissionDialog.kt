package per.goweii.wanandroid.ui.dialog

import androidx.core.os.bundleOf
import android.content.Context
import android.os.Bundle
import androidx.core.view.isVisible
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.ext.showSafely
import per.goweii.wanandroid.databinding.DialogPermissionBinding
import per.goweii.wanandroid.ui.base.BaseBindingBottomSheetDialogFragment

/**
 * 权限说明/跳转设置 M3 底部弹层（对齐 `m3_permission/screen.png`，保持原 builder 调用链完全兼容）。
 */
class PermissionDialog private constructor(
    private val context: Context,
) {
    private var isGoSetting: Boolean = false
    private var groupType: GroupType? = null
    private var onNextListener: (() -> Unit)? = null
    private var onCloseListener: (() -> Unit)? = null

    fun setGoSetting(goSetting: Boolean): PermissionDialog = apply { isGoSetting = goSetting }

    fun setGroupType(groupType: GroupType?): PermissionDialog = apply { this.groupType = groupType }

    fun setOnNextListener(onNextListener: (() -> Unit)?): PermissionDialog = apply {
        this.onNextListener = onNextListener
    }

    fun setOnCloseListener(onCloseListener: (() -> Unit)?): PermissionDialog = apply {
        this.onCloseListener = onCloseListener
    }

    fun show() {
        PermissionDialogFragment().apply {
            arguments = bundleOf(
                ARG_GO_SETTING to isGoSetting,
                ARG_GROUP_TYPE to groupType?.name,
            )
            this.onNextListener = this@PermissionDialog.onNextListener
            this.onCloseListener = this@PermissionDialog.onCloseListener
        }.showSafely(context, TAG)
    }

    class PermissionDialogFragment :
        BaseBindingBottomSheetDialogFragment<DialogPermissionBinding>(
            DialogPermissionBinding::inflate,
        ) {

    
        internal var onNextListener: (() -> Unit)? = null
        internal var onCloseListener: (() -> Unit)? = null

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            isCancelable = false
        }

        override fun initView(savedInstanceState: Bundle?) {
            val args = arguments
            val isGoSetting = args?.getBoolean(ARG_GO_SETTING, false) ?: false
            val groupType = args?.getString(ARG_GROUP_TYPE)?.let { name ->
                GroupType.entries.firstOrNull { it.name == name }
            }

            val iconResId = resolveIconResId(groupType)
            binding.flPermissionIcon.isVisible = iconResId > 0
            if (iconResId > 0) {
                binding.ivDialogPermission.setImageResource(iconResId)
            }

            val titleResId = resolveTitleResId(groupType)
            val titleText = if (titleResId > 0) {
                getString(titleResId)
            } else {
                getString(R.string.dialog_permission_description_title_holder)
            }
            binding.tvDialogPermissionTitle.text = titleText
            binding.tvPermissionSubtitle.text = getString(R.string.permission_subtitle_fmt, titleText)

            binding.tvDialogPermissionDescription.text = resolveDescription(isGoSetting, titleResId)
            binding.tvDialogPermissionNext.setText(
                if (isGoSetting) R.string.dialog_permission_next_go_setting else R.string.dialog_permission_next,
            )

            binding.tvDialogPermissionClose.setOnClickListener {
                dismissAllowingStateLoss()
                onCloseListener?.invoke()
            }
            binding.tvDialogPermissionNext.setOnClickListener {
                dismissAllowingStateLoss()
                onNextListener?.invoke()
            }
        }

        private fun resolveIconResId(groupType: GroupType?): Int = when (groupType) {
            GroupType.CALENDAR -> R.drawable.ic_calendar
            GroupType.CAMERA -> R.drawable.ic_camera
            GroupType.CONTACTS -> R.drawable.ic_contacts
            GroupType.LOCATION -> R.drawable.ic_location
            GroupType.MICROPHONE -> R.drawable.ic_mic
            GroupType.PHONE -> R.drawable.ic_phone
            GroupType.SMS -> R.drawable.ic_sms
            GroupType.SENSORS -> R.drawable.ic_sensors
            GroupType.STORAGE -> R.drawable.ic_image
            null -> R.drawable.ic_shield
        }

        private fun resolveTitleResId(groupType: GroupType?): Int = when (groupType) {
            GroupType.CALENDAR -> R.string.dialog_permission_title_calendar
            GroupType.CAMERA -> R.string.dialog_permission_title_camera
            GroupType.CONTACTS -> R.string.dialog_permission_title_contacts
            GroupType.LOCATION -> R.string.dialog_permission_title_location
            GroupType.MICROPHONE -> R.string.dialog_permission_title_microphone
            GroupType.PHONE -> R.string.dialog_permission_title_phone
            GroupType.SMS -> R.string.dialog_permission_title_sms
            GroupType.SENSORS -> R.string.dialog_permission_title_sensors
            GroupType.STORAGE -> R.string.dialog_permission_title_storage
            null -> R.string.dialog_permission_title_unknown
        }

        private fun resolveDescription(isGoSetting: Boolean, titleResId: Int): String {
            val template = getString(
                if (isGoSetting) {
                    R.string.dialog_permission_description_go_setting
                } else {
                    R.string.dialog_permission_description
                },
            )
            val holder = getString(
                if (titleResId > 0) titleResId else R.string.dialog_permission_description_title_holder,
            )
            return String.format(template, holder)
        }
    }

    enum class GroupType {
        CALENDAR,
        CAMERA,
        CONTACTS,
        LOCATION,
        MICROPHONE,
        PHONE,
        SMS,
        SENSORS,
        STORAGE,
    }

    companion object {
        private const val TAG = "PermissionDialogFragment"
        private const val ARG_GO_SETTING = "arg_go_setting"
        private const val ARG_GROUP_TYPE = "arg_group_type"

        @JvmStatic
        fun with(context: Context): PermissionDialog = PermissionDialog(context)
    }
}
