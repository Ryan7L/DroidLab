package per.goweii.wanandroid.core.permission

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import com.hjq.permissions.XXPermissions
import com.hjq.permissions.permission.PermissionLists
import com.hjq.permissions.permission.base.IPermission
import per.goweii.wanandroid.core.ui.dialog.PermissionDialog

/**
 * 统一权限请求封装（基于 XXPermissions 28.x，自动感知 Activity 生命周期）
 */
object PermissionUtils {

    interface PermissionCallback {
        fun onGranted()
        fun onDenied() {}
    }

    /**
     * 请求存储权限（用于下载缓存或保存图片至相册）
     * Android 10+ 使用 MediaStore / 应用私有目录无需申请旧版存储权限
     */
    @JvmStatic
    fun requestStorage(context: Context, callback: PermissionCallback) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            callback.onGranted()
            return
        }
        requestWithDialog(
            context = context,
            permissions = listOf(PermissionLists.getWriteExternalStoragePermission()),
            groupType = PermissionDialog.GroupType.STORAGE,
            callback = callback,
        )
    }

    /**
     * 请求安装未知应用权限（APK 更新安装）
     */
    @JvmStatic
    fun requestInstallPackages(context: Context, callback: PermissionCallback) {
        val permission = PermissionLists.getRequestInstallPackagesPermission()
        if (XXPermissions.isGrantedPermission(context, permission)) {
            callback.onGranted()
            return
        }
        XXPermissions.with(context)
            .permission(permission)
            .request { _, deniedList ->
                if (deniedList.isEmpty()) {
                    callback.onGranted()
                } else {
                    callback.onDenied()
                }
            }
    }

    /**
     * 通用权限请求，带前置说明弹窗及永久拒绝跳转设置引导
     */
    @JvmStatic
    fun requestWithDialog(
        context: Context,
        permissions: List<IPermission>,
        groupType: PermissionDialog.GroupType?,
        callback: PermissionCallback,
    ) {
        if (XXPermissions.isGrantedPermissions(context, permissions)) {
            callback.onGranted()
            return
        }
        PermissionDialog.with(context)
            .setGoSetting(false)
            .setGroupType(groupType)
            .setOnNextListener {
                launchRequest(context, permissions, groupType, callback)
            }
            .setOnCloseListener {
                callback.onDenied()
            }
            .show()
    }

    private fun launchRequest(
        context: Context,
        permissions: List<IPermission>,
        groupType: PermissionDialog.GroupType?,
        callback: PermissionCallback,
    ) {
        XXPermissions.with(context)
            .permissions(permissions)
            .request { _, deniedList ->
                if (deniedList.isEmpty()) {
                    callback.onGranted()
                    return@request
                }
                val activity = context.findActivity()
                val doNotAskAgain = activity != null &&
                    XXPermissions.isDoNotAskAgainPermissions(activity, deniedList)
                if (doNotAskAgain) {
                    PermissionDialog.with(context)
                        .setGoSetting(true)
                        .setGroupType(groupType)
                        .setOnNextListener {
                            XXPermissions.startPermissionActivity(activity, deniedList) { _, stillDenied ->
                                if (stillDenied.isEmpty()) {
                                    callback.onGranted()
                                } else {
                                    callback.onDenied()
                                }
                            }
                        }
                        .setOnCloseListener {
                            callback.onDenied()
                        }
                        .show()
                } else {
                    callback.onDenied()
                }
            }
    }

    @JvmStatic
    fun Context.findActivity(): Activity? {
        var current: Context? = this
        while (current != null) {
            if (current is Activity) return current
            current = (current as? ContextWrapper)?.baseContext
        }
        return null
    }
}
