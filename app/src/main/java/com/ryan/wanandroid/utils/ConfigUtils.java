package com.ryan.wanandroid.utils;

import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import com.ryan.wanandroid.model.model.DynamicThemeConfigModel;
import com.ryan.wanandroid.utils.utils.SPUtils;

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

    private DynamicThemeConfigModel mConfigModel = null;

    private static class Holder {
        private static final ConfigUtils INSTANCE = new ConfigUtils();
    }

    public static ConfigUtils getInstance() {
        return Holder.INSTANCE;
    }

    private ConfigUtils() {
    }

    @NonNull
    public DynamicThemeConfigModel getConfig() {
        if (mConfigModel != null) {
            return mConfigModel;
        }
        String json = mSPUtils.get(KEY_CONFIG, "");
        try {
            mConfigModel = mGson.fromJson(json, DynamicThemeConfigModel.class);
        } catch (JsonSyntaxException e) {
            e.printStackTrace();
        }
        if (mConfigModel == null) {
            setConfig(null);
        }
        return mConfigModel;
    }

    public void setConfig(@Nullable DynamicThemeConfigModel configModel) {
        if (configModel == null) {
            mConfigModel = new DynamicThemeConfigModel(false,"",null,"","","",0,false);
        } else {
            mConfigModel = configModel;
        }
        mSPUtils.save(KEY_CONFIG, mGson.toJson(mConfigModel));
        GrayFilterHelper.INSTANCE.refresh();
    }

    @Nullable
    public String getThemeName() {
        DynamicThemeConfigModel configModel = getConfig();
        if (configModel.getEnableNow() && !TextUtils.isEmpty(configModel.getTheme())) {
            return configModel.getTheme();
        }
        return null;
    }

    public int getTheme() {
        return ThemeUtils.getTheme(getThemeName());
    }

}
