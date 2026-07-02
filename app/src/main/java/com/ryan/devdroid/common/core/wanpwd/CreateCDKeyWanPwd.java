package com.ryan.devdroid.common.core.wanpwd;

import android.text.TextUtils;

import androidx.annotation.Nullable;

import com.ryan.devdroid.common.core.cdkey.CDKeyUtils;
import com.ryan.devdroid.common.ext.StringExtKt;
import com.ryan.devdroid.common.utils.ResUtils;
import com.ryan.wanandroid.BuildConfig;
import com.ryan.wanandroid.R;
import com.ryan.wanandroid.common.toast.ToastMaker;
import com.ryan.wanandroid.utils.UserUtils;

/**
 * @author CuiZhen
 * @date 2020/1/1
 * GitHub: https://github.com/goweii
 */
public class CreateCDKeyWanPwd implements IWanPwd {

    private final Runnable mRunnable;

    public CreateCDKeyWanPwd(String content) {
        mRunnable = new Runnable() {
            @SuppressWarnings("StringBufferReplaceableByString")
            @Override
            public void run() {
                if (!UserUtils.getInstance().isLogin()) {
                    ToastMaker.showShort(ResUtils.INSTANCE.getString(R.string.please_sign_in_to_use_this_feature));
                    return;
                }
                int id = UserUtils.getInstance().getWanId();
                if (!TextUtils.equals(String.valueOf(id), BuildConfig.DEVELOPER_ID)) {
                    ToastMaker.showShort(ResUtils.INSTANCE.getString(R.string.this_feature_is_only_available_to_developer_accounts));
                    return;
                }
                String cdkey = CDKeyUtils.getInstance().create(content);
                StringBuilder s = new StringBuilder();
                s.append(ResUtils.INSTANCE.getString(R.string.this_is_an_activation_code_passcode));
                s.append(String.format(BuildConfig.WANPWD_FORMAT, BuildConfig.WANPWD_TYPE_CDKEY, cdkey));
                s.append(ResUtils.INSTANCE.getString(R.string.open_the_most_beautiful_android_client_to_activate));
                StringExtKt.copy(s.toString());
                ToastMaker.showShort(ResUtils.INSTANCE.getString(R.string.copied));
            }
        };
    }

    @Nullable
    @Override
    public Runnable getRunnable() {
        return mRunnable;
    }

    @Override
    public String getShowText() {
        return ResUtils.INSTANCE.getString(R.string.activation_code_generation_warning);
    }

    @Override
    public String getBtnText() {
        return ResUtils.INSTANCE.getString(R.string.copy);
    }
}
