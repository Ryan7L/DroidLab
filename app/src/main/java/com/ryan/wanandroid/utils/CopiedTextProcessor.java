package com.ryan.wanandroid.utils;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.net.Uri;
import android.text.TextUtils;

import androidx.annotation.NonNull;

import com.ryan.devdroid.common.core.wanpwd.IWanPwd;
import com.ryan.devdroid.common.core.wanpwd.WanPwdParser;
import com.ryan.devdroid.common.utils.AppContextHolder;

/**
 * @author CuiZhen
 * @date 2019/12/28
 * GitHub: https://github.com/goweii
 */
public class CopiedTextProcessor {

    private final ClipboardManager mClipboardManager;

    private ProcessCallback mProcessCallback = null;

    private String mLastCopiedText = null;
    private String mCurrProcessText = null;

    private static class Holder {
        private static CopiedTextProcessor sInstance = new CopiedTextProcessor();
    }

    private CopiedTextProcessor() {
        mClipboardManager = (ClipboardManager) AppContextHolder.INSTANCE.getApplicationContext().getSystemService(Context.CLIPBOARD_SERVICE);
    }

    public static CopiedTextProcessor getInstance() {
        return Holder.sInstance;
    }

    public void processed() {
        if (TextUtils.isEmpty(mCurrProcessText)) {
            return;
        }
        mLastCopiedText = mCurrProcessText;
    }

    public void setProcessCallback(ProcessCallback processCallback) {
        mProcessCallback = processCallback;
    }

    public void process() {
        mCurrProcessText = getPrimaryClipText();
        if (!TextUtils.isEmpty(mCurrProcessText)) {
            if (isDiff(mCurrProcessText)) {
                if (isLink(mCurrProcessText)) {
                    if (mProcessCallback != null) {
                        mProcessCallback.isLink(mCurrProcessText);
                    }
                    return;
                }
                IWanPwd pwd = WanPwdParser.INSTANCE.match(mCurrProcessText);
                if (pwd != null) {
                    if (mProcessCallback != null) {
                        mProcessCallback.isWanPwd(pwd);
                    }
                    return;
                }
            }
        }
        if (mProcessCallback != null) {
            mProcessCallback.ignored();
        }
//        LogUtils.d("CopiedTextProcessor", "nothing");
    }

    @NonNull
    private String getPrimaryClipText() {
        ClipData clip = mClipboardManager.getPrimaryClip();
        if (clip == null || clip.getItemCount() <= 0) {
            return "";
        }
        ClipData.Item item = clip.getItemAt(0);
        if (TextUtils.isEmpty(item.getText())) {
            return "";
        }
        return item.getText().toString();
    }

    private boolean isDiff(String text) {
        return !TextUtils.equals(mLastCopiedText, text);
    }

    private boolean isLink(String text) {
        try {
            Uri uri = Uri.parse(text);
            return TextUtils.equals(uri.getScheme(), "http") || TextUtils.equals(uri.getScheme(), "https");
        } catch (Exception e) {
            return false;
        }
    }

    public interface ProcessCallback {
        void isLink(String link);

        void isWanPwd(IWanPwd pwd);

        void ignored();
    }

}
