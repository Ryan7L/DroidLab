package com.ryan.wanandroid.module.mine.presenter

import android.graphics.Bitmap
import android.text.TextUtils
import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.droidlab.core.glide.GlideHelper
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.droidlab.utils.AppInfoUtils
import com.ryan.droidlab.utils.AppOpenUtils
import com.ryan.droidlab.utils.CopyUtils
import com.ryan.droidlab.utils.bitmap.BitmapUtils
import com.ryan.droidlab.utils.listener.SimpleCallback
import com.ryan.wanandroid.R
import com.ryan.wanandroid.http.RequestCallback
import com.ryan.wanandroid.module.mine.model.AboutMeBean
import com.ryan.wanandroid.module.mine.model.MineRequest
import com.ryan.wanandroid.module.mine.view.AboutMeView

class AboutMePresenter : BasePresenter<AboutMeView>() {

    private var mAboutMeBean: AboutMeBean? = null

    fun getAboutMe() {
        MineRequest.getAboutMe(rxLife, object : RequestCallback<AboutMeBean>() {
            override fun onSuccess(code: Int, data: AboutMeBean) {
                mAboutMeBean = data
                if (isAttach) baseView.getAboutMeSuccess(code, data)
            }

            override fun onFailed(code: Int, msg: String) {
                if (isAttach) baseView.getAboutMeFailed(code, msg)
            }
        })
    }

    fun openQQChat() {
        val bean = mAboutMeBean ?: return
        if (AppInfoUtils.isAppInstalled(context, AppInfoUtils.PackageName.QQ)) {
            if (AppOpenUtils.openQQChat(context, bean.qq)) return
        }
        CopyUtils.copyText(bean.qq)
        ToastMaker.showShort(context.getString(R.string.copied))
    }

    fun openQQGroup() {
        val bean = mAboutMeBean ?: return
        if (AppInfoUtils.isAppInstalled(context, AppInfoUtils.PackageName.QQ)) {
            if (!TextUtils.isEmpty(bean.qq_group_key)) {
                if (AppOpenUtils.joinQQGroup(context, bean.qq_group_key)) return
            }
        }
        CopyUtils.copyText(bean.qq_group)
        ToastMaker.showShort(context.getString(R.string.copied))
    }

    fun saveQQQrcode() {
        val bean = mAboutMeBean ?: return
        GlideHelper.with(context)
            .asBitmap()
            .load(bean.qq_qrcode)
            .getBitmap { data ->
                if (BitmapUtils.saveGallery(
                        data,
                        "${bean.name}_qq_qrcode_${System.currentTimeMillis()}"
                    )
                ) {
                    ToastMaker.showShort(context.getString(R.string.save_successful))
                    AppOpenUtils.openQQ(context)
                } else {
                    ToastMaker.showShort(context.getString(R.string.save_failed))
                }
            }
    }

    fun saveZFBQrcode() {
        val bean = mAboutMeBean ?: return
        GlideHelper.with(context)
            .asBitmap()
            .load(bean.zfb_qrcode)
            .getBitmap { data ->
                if (BitmapUtils.saveGallery(
                        data,
                        "${bean.name}_zfb_qrcode_${System.currentTimeMillis()}"
                    )
                ) {
                    ToastMaker.showShort(context.getString(R.string.save_successful))
                    AppOpenUtils.openZFBScan(context)
                } else {
                    ToastMaker.showShort(context.getString(R.string.save_failed))
                }
            }
    }

    fun saveWXQrcode() {
        val bean = mAboutMeBean ?: return
        GlideHelper.with(context)
            .asBitmap()
            .load(bean.wx_qrcode)
            .getBitmap { data ->
                if (BitmapUtils.saveGallery(
                        data,
                        "${bean.name}_wx_qrcode_${System.currentTimeMillis()}"
                    )
                ) {
                    ToastMaker.showShort(context.getString(R.string.save_successful))
                    AppOpenUtils.openWechatQRCode(context)
                } else {
                    ToastMaker.showShort(context.getString(R.string.save_failed))
                }
            }
    }
}