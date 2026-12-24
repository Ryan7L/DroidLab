package per.goweii.wanandroid.ui.dialog

import android.content.Context
import android.os.Bundle
import android.view.View
import per.goweii.wanandroid.ui.base.BaseBindingDialogFragment
import per.goweii.wanandroid.core.ext.showSafely
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.util.ResUtils
import per.goweii.wanandroid.core.util.listener.SimpleCallback
import per.goweii.wanandroid.databinding.BasicUiDialogPermissionBinding

/**
 * 权限说明/跳转设置居中弹窗（底层基于 [PermissionDialogFragment]）。
 */
class PermissionDialog private constructor(
    private val context: Context,
) {
    private var isGoSetting: Boolean = false
    private var groupType: GroupType? = null
    private var onNextListener: SimpleCallback<Void?>? = null
    private var onCloseListener: SimpleCallback<Void?>? = null

    fun setGoSetting(goSetting: Boolean): PermissionDialog = apply { isGoSetting = goSetting }

    fun setGroupType(groupType: GroupType?): PermissionDialog = apply { this.groupType = groupType }

    fun setOnNextListener(onNextListener: SimpleCallback<Void?>?): PermissionDialog = apply {
        this.onNextListener = onNextListener
    }

    fun setOnCloseListener(onCloseListener: SimpleCallback<Void?>?): PermissionDialog = apply {
        this.onCloseListener = onCloseListener
    }

    fun show() {
        PermissionDialogFragment().apply {
            arguments = Bundle().apply {
                putBoolean(ARG_GO_SETTING, isGoSetting)
                putString(ARG_GROUP_TYPE, groupType?.name)
            }
            this.onNextListener = this@PermissionDialog.onNextListener
            this.onCloseListener = this@PermissionDialog.onCloseListener
        }.showSafely(context, TAG)
    }

    class PermissionDialogFragment :
        BaseBindingDialogFragment<BasicUiDialogPermissionBinding>(
            BasicUiDialogPermissionBinding::inflate,
        ) {

        override val centerInWindow: Boolean = true

        internal var onNextListener: SimpleCallback<Void?>? = null
        internal var onCloseListener: SimpleCallback<Void?>? = null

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
            if (iconResId > 0) {
                binding.basicUiIvDialogPermission.setImageResource(iconResId)
                binding.basicUiIvDialogPermission.visibility = View.VISIBLE
            } else {
                binding.basicUiIvDialogPermission.visibility = View.GONE
            }

            val titleResId = resolveTitleResId(groupType)
            if (titleResId > 0) {
                binding.basicUiTvDialogPermissionTitle.setText(titleResId)
                binding.basicUiTvDialogPermissionTitle.visibility = View.VISIBLE
            } else {
                binding.basicUiTvDialogPermissionTitle.visibility = View.GONE
            }

            binding.basicUiTvDialogPermissionDescription.text = resolveDescription(isGoSetting, titleResId)
            binding.basicUiTvDialogPermissionNext.setText(
                if (isGoSetting) R.string.dialog_permission_next_go_setting else R.string.dialog_permission_next,
            )

            binding.basicUiTvDialogPermissionClose.setOnClickListener {
                dismissAllowingStateLoss()
                onCloseListener?.onResult(null)
            }
            binding.basicUiTvDialogPermissionNext.setOnClickListener {
                dismissAllowingStateLoss()
                onNextListener?.onResult(null)
            }
        }

        private fun resolveIconResId(groupType: GroupType?): Int = when (groupType) {
            GroupType.CALENDAR -> R.drawable.basic_ui_dialog_permission_calendar
            GroupType.CAMERA -> R.drawable.basic_ui_dialog_permission_camera
            GroupType.CONTACTS -> R.drawable.basic_ui_dialog_permission_contacts
            GroupType.LOCATION -> R.drawable.basic_ui_dialog_permission_location
            GroupType.MICROPHONE -> R.drawable.basic_ui_dialog_permission_microphone
            GroupType.PHONE -> R.drawable.basic_ui_dialog_permission_phone
            GroupType.SMS -> R.drawable.basic_ui_dialog_permission_sms
            GroupType.SENSORS -> R.drawable.basic_ui_dialog_permission_sensors
            GroupType.STORAGE -> R.drawable.basic_ui_dialog_permission_storage
            null -> R.drawable.basic_ui_dialog_permission_unknow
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
            val template = ResUtils.getString(
                if (isGoSetting) {
                    R.string.dialog_permission_description_go_setting
                } else {
                    R.string.dialog_permission_description
                },
            )
            val holder = ResUtils.getString(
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
