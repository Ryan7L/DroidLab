package per.goweii.wanandroid.feature.mine.presenter;

import android.graphics.Bitmap;
import android.text.TextUtils;

import per.goweii.wanandroid.core.base.BasePresenter;
import per.goweii.wanandroid.core.glide.GlideHelper;
import per.goweii.wanandroid.core.ui.toast.ToastMaker;
import per.goweii.wanandroid.core.util.AppInfoUtils;
import per.goweii.wanandroid.core.util.AppOpenUtils;
import per.goweii.wanandroid.core.util.CopyUtils;
import per.goweii.wanandroid.core.util.bitmap.BitmapUtils;
import per.goweii.wanandroid.core.util.listener.SimpleCallback;
import per.goweii.wanandroid.R;
import per.goweii.wanandroid.data.remote.RequestCallback;
import per.goweii.wanandroid.feature.mine.model.AboutMeBean;
import per.goweii.wanandroid.feature.mine.model.MineRequest;
import per.goweii.wanandroid.feature.mine.view.AboutMeView;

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
