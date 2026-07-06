package com.ryan.wanandroid.utils;

import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import com.ryan.devdroid.common.utils.GrayFilterHelper;
import com.ryan.devdroid.common.utils.SPUtils;
import com.ryan.devdroid.domain.model.ThemeMode;

/**
 * @author CuiZhen
 * @date 2019/5/18
 * GitHub: https://github.com/goweii
 */
public class ConfigUtils {
    private static final String SP_NAME = "config";
    private static final String KEY_CONFIG = "KEY_CONFIG";

    private final SPUtils mSPUtils = SPUtils.newInstance(SP_NAME);
    private final Gson mGson = new Gson();

    private ThemeMode mConfigBean = null;

    private static class Holder {
        private static final ConfigUtils INSTANCE = new ConfigUtils();
    }

    public static ConfigUtils getInstance() {
        return Holder.INSTANCE;
    }

    private ConfigUtils() {
    }

    @NonNull
    public ThemeMode getConfig() {
        if (mConfigBean != null) {
            return mConfigBean;
        }
        String json = mSPUtils.get(KEY_CONFIG, "");
        try {
            mConfigBean = mGson.fromJson(json, ThemeMode.class);
        } catch (JsonSyntaxException e) {
            e.printStackTrace();
        }
        if (mConfigBean == null) {
            setConfig(null);
        }
        return mConfigBean;
    }

    public void setConfig(@Nullable ThemeMode configBean) {
        mConfigBean = configBean == null ? ThemeMode.DEFAULT : configBean;
        mSPUtils.save(KEY_CONFIG, mGson.toJson(mConfigBean));
        GrayFilterHelper.INSTANCE.refresh();
    }

    @Nullable
    public String getThemeName() {
        ThemeMode configBean = getConfig();
        if (configBean.getEnableAtNow() && !TextUtils.isEmpty(configBean.getTheme())) {
            return configBean.getTheme();
        }
        return null;
    }

    public int getTheme() {
        return ThemeUtils.getTheme(getThemeName());
    }

}
