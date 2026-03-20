package com.ryan.wanandroid.module.mine.presenter;

import android.graphics.Bitmap;
import android.text.TextUtils;

import com.ryan.droidlab.core.base.BasePresenter;
import com.ryan.droidlab.core.glide.GlideHelper;
import com.ryan.droidlab.ui.toast.ToastMaker;
import com.ryan.droidlab.utils.AppInfoUtils;
import com.ryan.droidlab.utils.AppOpenUtils;
import com.ryan.droidlab.utils.CopyUtils;
import com.ryan.droidlab.utils.bitmap.BitmapUtils;
import com.ryan.droidlab.utils.listener.SimpleCallback;
import com.ryan.wanandroid.R;
import com.ryan.wanandroid.http.RequestCallback;
import com.ryan.wanandroid.module.mine.model.AboutMeBean;
import com.ryan.wanandroid.module.mine.model.MineRequest;
import com.ryan.wanandroid.module.mine.view.AboutMeView;

/**
 * @author CuiZhen
 * @date 2019/5/23
 * GitHub: https://github.com/goweii
 */
public class AboutMePresenter extends BasePresenter<AboutMeView> {

    private AboutMeBean mAboutMeBean = null;

    public void getAboutMe() {
        MineRequest.getAboutMe(getRxLife(), new RequestCallback<AboutMeBean>() {
            @Override
            public void onSuccess(int code, AboutMeBean data) {
                mAboutMeBean = data;
                if (isAttach()) {
                    getBaseView().getAboutMeSuccess(code, data);
                }
            }

            @Override
            public void onFailed(int code, String msg) {
                if (isAttach()) {
                    getBaseView().getAboutMeFailed(code, msg);
                }
            }
        });
    }

    public void openQQChat() {
        if (mAboutMeBean == null) {
            return;
        }
        if (AppInfoUtils.isAppInstalled(getContext(), AppInfoUtils.PackageName.QQ)) {
            if (AppOpenUtils.openQQChat(getContext(), mAboutMeBean.getQq())) {
                return;
            }
        }
        CopyUtils.copyText(mAboutMeBean.getQq());
        ToastMaker.showShort(getContext().getString(R.string.copied));
    }

    public void openQQGroup() {
        if (mAboutMeBean == null) {
            return;
        }
        if (AppInfoUtils.isAppInstalled(getContext(), AppInfoUtils.PackageName.QQ)) {
            if (!TextUtils.isEmpty(mAboutMeBean.getQq_group_key())) {
                if (AppOpenUtils.joinQQGroup(getContext(), mAboutMeBean.getQq_group_key())) {
                    return;
                }
            }
        }
        CopyUtils.copyText(mAboutMeBean.getQq_group());
        ToastMaker.showShort(getContext().getString(R.string.copied));
    }

    public void saveQQQrcode() {
        if (mAboutMeBean == null) {
            return;
        }
        GlideHelper.with(getContext())
                .asBitmap()
                .load(mAboutMeBean.getQq_qrcode())
                .getBitmap(new SimpleCallback<Bitmap>() {
                    @Override
                    public void onResult(Bitmap data) {
                        if (BitmapUtils.saveGallery(data, mAboutMeBean.getName() + "_qq_qrcode_" + System.currentTimeMillis())) {
                            ToastMaker.showShort(getContext().getString(R.string.save_successful));
                            AppOpenUtils.openQQ(getContext());
                        } else {
                            ToastMaker.showShort(getContext().getString(R.string.save_failed));
                        }
                    }
                });
    }

    public void saveZFBQrcode() {
        if (mAboutMeBean == null) {
            return;
        }
        GlideHelper.with(getContext())
                .asBitmap()
                .load(mAboutMeBean.getZfb_qrcode())
                .getBitmap(new SimpleCallback<Bitmap>() {
                    @Override
                    public void onResult(Bitmap data) {
                        if (BitmapUtils.saveGallery(data, mAboutMeBean.getName() + "_qq_qrcode_" + System.currentTimeMillis())) {
                            ToastMaker.showShort(getContext().getString(R.string.save_successful));
                            AppOpenUtils.openZFBScan(getContext());
                        } else {
                            ToastMaker.showShort(getContext().getString(R.string.save_failed));
                        }
                    }
                });
    }

    public void saveWXQrcode() {
        if (mAboutMeBean == null) {
            return;
        }
        GlideHelper.with(getContext())
                .asBitmap()
                .load(mAboutMeBean.getWx_qrcode())
                .getBitmap(new SimpleCallback<Bitmap>() {
                    @Override
                    public void onResult(Bitmap data) {
                        if (BitmapUtils.saveGallery(data, mAboutMeBean.getName() + "_wx_qrcode_" + System.currentTimeMillis())) {
                            ToastMaker.showShort(getContext().getString(R.string.save_successful));
                            AppOpenUtils.openWechatQRCode(getContext());
                        } else {
                            ToastMaker.showShort(getContext().getString(R.string.save_failed));
                        }
                    }
                });
    }

}
