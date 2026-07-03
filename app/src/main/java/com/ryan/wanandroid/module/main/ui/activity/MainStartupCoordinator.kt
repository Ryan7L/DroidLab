package com.ryan.wanandroid.module.main.ui.activity

import android.text.TextUtils
import android.view.View
import android.widget.TextView
import com.hjq.permissions.XXPermissions
import com.hjq.permissions.permission.PermissionLists
import com.ryan.devdroid.common.core.wanpwd.IWanPwd
import com.ryan.devdroid.common.utils.CopiedTextProcessor
import com.ryan.devdroid.common.utils.PredefinedTaskQueen
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.dialog.UpdateDialog
import com.ryan.wanandroid.db.model.ReadLaterModel
import com.ryan.wanandroid.module.main.dialog.AdvertDialog
import com.ryan.wanandroid.module.main.dialog.CopiedLinkDialog
import com.ryan.wanandroid.module.main.dialog.DownloadDialog
import com.ryan.wanandroid.module.main.dialog.PasswordDialog
import com.ryan.wanandroid.module.main.dialog.PrivacyPolicyDialog
import com.ryan.wanandroid.module.main.model.AdvertBean
import com.ryan.wanandroid.module.main.model.UpdateBean
import com.ryan.wanandroid.utils.ADUtils
import com.ryan.wanandroid.utils.SettingUtils
import com.ryan.wanandroid.utils.UpdateUtils
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.ryan.wanandroid.utils.UserUtils
import com.ryan.wanandroid.utils.display.DisplayInfoUtils
import per.goweii.anylayer.Layer
import per.goweii.anylayer.notification.NotificationLayer
import per.goweii.anypermission.RuntimeRequester

/**
 * 负责 MainActivity 启动流程的编排：注册/驱动 [PredefinedTaskQueen]，
 * 处理隐私协议、更新、广告、口令弹窗、复制链接、稍后再读等一系列启动期弹窗的展示逻辑。
 *
 * MainActivity 只负责把 ViewModel 事件/CopiedTextProcessor 回调转发给这里对应的 on*() 方法，
 * 不再关心队列内部的任务名、级联关系、bind/done/skip 这些细节。
 */
class MainStartupCoordinator(private val host: MainActivity) {

    companion object {

        private const val TASK_PRIVACY_POLICY = "PrivacyPolicy"
        private const val TASK_UPDATE = "Update"
        private const val TASK_UPDATE_BETA = "BetaUpdate"
        private const val TASK_DOWNLOAD = "Download"
        private const val TASK_ADVERT = "Advert"
        private const val TASK_WAN_PWD = "WanPwd"
        private const val TASK_COPIED_LINK = "CopiedLink"
        private const val TASK_READ_LATER = "ReadLater"
    }

    private val queen = PredefinedTaskQueen()

    private var runtimeRequester: RuntimeRequester? = null
    private var copiedLinkDialog: CopiedLinkDialog? = null
    private var passwordDialog: PasswordDialog? = null

    /** 注册全部任务、启动队列、绑定隐私协议任务、接入 CopiedTextProcessor。应在 initViews() 里调用一次。 */
    fun start() {
        queen.append(TASK_PRIVACY_POLICY)
        queen.append(TASK_UPDATE, cascadeTo = listOf(TASK_UPDATE_BETA, TASK_DOWNLOAD))
        queen.append(TASK_UPDATE_BETA, cascadeTo = listOf(TASK_DOWNLOAD))
        queen.append(TASK_DOWNLOAD)
        queen.append(TASK_ADVERT)
        queen.append(TASK_WAN_PWD)
        queen.append(TASK_COPIED_LINK)
        queen.append(TASK_READ_LATER)
        queen.start()

        queen.get(TASK_PRIVACY_POLICY).bind { t ->
            PrivacyPolicyDialog.showIfFirst(host) { t.done() }
        }

        CopiedTextProcessor.onLink {
            showCopiedLinkDialog(it)
            queen.get(TASK_WAN_PWD).skip()
        }.onWanPwd {
            showWanPwdDialog(it)
            queen.get(TASK_COPIED_LINK).skip()
        }.onIgnored {
            queen.get(TASK_COPIED_LINK).skip()
            queen.get(TASK_WAN_PWD).skip()
        }
    }

    /** 与 onStart 配套，延迟触发复制文本检测。 */
    fun processCopiedText() {
        CopiedTextProcessor.process()
    }

    /** 宿主销毁时调用，释放队列持有的所有闭包引用。 */
    fun release() {
        queen.release()
        copiedLinkDialog = null
        passwordDialog = null
    }
    

    // ---------------- CopiedLink / WanPwd 弹窗 ----------------

    private fun showCopiedLinkDialog(link: String) {
        if (copiedLinkDialog != null) {
            if (!TextUtils.equals(copiedLinkDialog!!.link, link)) {
                copiedLinkDialog!!.dismiss()
                copiedLinkDialog = null
            }
        }
        if (copiedLinkDialog == null) {
            copiedLinkDialog = CopiedLinkDialog(host.containerForCoordinator(), link)
        }
        if (!queen.isCompleted) {
            val task = queen.get(TASK_COPIED_LINK)
            if (!task.isCompleted) {
                task.bind { t ->
                    copiedLinkDialog?.addOnDismissListener(object : Layer.OnDismissListener {
                        override fun onPreDismiss(layer: Layer) {}
                        override fun onPostDismiss(layer: Layer) {
                            t.done()
                        }
                    })
                    copiedLinkDialog?.show()
                }
                return
            }
        }
        copiedLinkDialog?.show()
    }

    private fun showWanPwdDialog(pwd: IWanPwd) {
        if (passwordDialog != null) {
            if (pwd != passwordDialog!!.password) {
                passwordDialog!!.dismiss()
                passwordDialog = null
            }
        }
        if (passwordDialog == null) {
            passwordDialog = PasswordDialog(host, pwd)
        }
        if (!queen.isCompleted) {
            val task = queen.get(TASK_WAN_PWD)
            if (!task.isCompleted) {
                task.bind { t ->
                    passwordDialog?.addOnDismissListener(object : Layer.OnDismissListener {
                        override fun onPreDismiss(layer: Layer) {}
                        override fun onPostDismiss(layer: Layer) {
                            passwordDialog = null
                            t.done()
                        }
                    })
                    passwordDialog?.show()
                }
                return
            }
        }
        passwordDialog?.show()
    }

    // ---------------- Update / BetaUpdate / Download ----------------

    fun onUpdateSuccess(data: UpdateBean) {
        val task = queen.get(TASK_UPDATE)
        task.bind { t ->
            val shouldForce = UpdateUtils.getInstance().shouldForceUpdate(data)
            if (shouldForce || UpdateUtils.getInstance().shouldUpdate(data)) {
                queen.get(TASK_UPDATE_BETA).skip()
                UpdateDialog.with(host).setUrl(data.url).setUrlBackup(data.url_backup)
                    .setVersionCode(data.version_code).setVersionName(data.version_name)
                    .setForce(shouldForce).setDescription(data.desc).setTime(data.time)
                    .setOnUpdateListener(object : UpdateDialog.OnUpdateListener {
                        override fun onDownload(url: String, urlBackup: String, isForce: Boolean) {
                            download(url, urlBackup, isForce)
                        }

                        override fun onIgnore(versionName: String, versionCode: Int) {
                            UpdateUtils.getInstance().ignore(versionCode)
                        }
                    }).setOnDismissListener {
                        t.done()
                        queen.get(TASK_DOWNLOAD).completeIfUnclaimed()
                    }.show()
            } else {
                if (!UpdateUtils.getInstance().isNewest(data) && UserUtils.getInstance().isLogin()) {
                    host.requestBetaUpdateForCoordinator()
                } else {
                    queen.get(TASK_UPDATE_BETA).skip()
                }
                t.done()
            }
        }
    }

    fun onUpdateFailed() {
        queen.get(TASK_UPDATE).failed("update api failed")
    }

    fun onBetaUpdateSuccess(data: UpdateBean) {
        val task = queen.get(TASK_UPDATE_BETA)
        task.bind { t ->
            val shouldForce = UpdateUtils.getInstance().shouldForceUpdate(data)
            if (shouldForce || UpdateUtils.getInstance().shouldUpdateBeta(data)) {
                UpdateDialog.with(host).setTest(true).setUrl(data.url).setUrlBackup(data.url_backup)
                    .setVersionCode(data.version_code).setVersionName(data.version_name)
                    .setForce(shouldForce).setDescription(data.desc).setTime(data.time)
                    .setOnUpdateListener(object : UpdateDialog.OnUpdateListener {
                        override fun onDownload(url: String, urlBackup: String, isForce: Boolean) {
                            download(url, urlBackup, isForce)
                        }

                        override fun onIgnore(versionName: String, versionCode: Int) {
                            UpdateUtils.getInstance().ignoreBeta(versionName, versionCode)
                        }
                    }).setOnDismissListener {
                        t.done()
                        queen.get(TASK_DOWNLOAD).completeIfUnclaimed()
                    }.show()
            } else {
                t.done()
                queen.get(TASK_DOWNLOAD).skip()
            }
        }
    }

    fun onBetaUpdateFailed() {
        queen.get(TASK_UPDATE_BETA).failed("beta update api failed")
    }

    private fun download(url: String, urlBackup: String, isForce: Boolean) {
        val task = queen.get(TASK_DOWNLOAD)
        task.bind { t ->
            XXPermissions.with(host)
                .permission(PermissionLists.getManageExternalStoragePermission())
                .request { grantedList, deniedList  ->
                    if (deniedList.isEmpty()){
                        DownloadDialog.with(host,isForce,url,urlBackup){t.done()}
                    }else{
                        if (isForce){
                            download(url,urlBackup,true)
                        }else{
                            t.skip()
                        }
                    }
                
                }
        }
    }

    // ---------------- Advert ----------------

    fun onAdvertSuccess(advertBean: AdvertBean) {
        if (!ADUtils.getInstance().shouldShowAD(advertBean)) {
            queen.get(TASK_ADVERT).skip()
            return
        }
        queen.get(TASK_ADVERT).bind { t ->
            AdvertDialog(host).setAdvertBean(advertBean)
                .addOnVisibleChangeListener(object : Layer.OnVisibleChangedListener {
                    override fun onShow(layer: Layer) {
                        ADUtils.getInstance().setAdShown()
                    }

                    override fun onDismiss(layer: Layer) {
                        t.done()
                    }
                }).show()
        }
    }

    fun onAdvertFailed() {
        queen.get(TASK_ADVERT).failed("advert api failed")
    }

    // ---------------- ReadLater ----------------

    fun onReadLaterSuccess(readLaterModel: ReadLaterModel) {
        queen.get(TASK_READ_LATER).bind { t ->
            if (!SettingUtils.getInstance().isShowReadLaterNotification) {
                t.skip()
                return@bind
            }
            NotificationLayer(host).setContentView(R.layout.dialog_read_later_notification)
                .addOnBindDataListener { layer ->
                    val child = layer.requireView<View>(R.id.dialog_read_later_notification)
                    child.setPadding(0, DisplayInfoUtils.getInstance().statusBarHeight, 0, 0)
                    val tvTitle =
                        layer.requireView<TextView>(R.id.dialog_read_later_notification_tv_title)
                    val tvDesc =
                        layer.requireView<TextView>(R.id.dialog_read_later_notification_tv_desc)
                    tvTitle.text = host.getString(R.string.read_on_or_not)
                    tvDesc.text = readLaterModel.title
                }.addOnClickToDismissListener({ _, _ ->
                    UrlOpenUtils.with(readLaterModel.link).open(host)
                }, R.id.dialog_read_later_notification_ll_content)
                .addOnDismissListener(object : Layer.OnDismissListener {
                    override fun onPreDismiss(layer: Layer) {}
                    override fun onPostDismiss(layer: Layer) {
                        t.done()
                    }
                }).show()
        }
    }

    fun onReadLaterFailed() {
        queen.get(TASK_READ_LATER).failed("read later api failed")
    }
}