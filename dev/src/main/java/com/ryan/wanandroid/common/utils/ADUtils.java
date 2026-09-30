package com.ryan.wanandroid.common.utils;


import com.ryan.dev.domain.model.AdvertModel;

import java.util.Date;

/**
 * @author CuiZhen
 * @date 2019/5/18
 * GitHub: https://github.com/goweii
 */
public class ADUtils {
    private static final String SP_NAME = "ad";
    private static final String KEY_AD = "KEY_AD";

    private final SPUtils mSPUtils = SPUtils.newInstance(SP_NAME);

    private static class Holder {
        private static final ADUtils INSTANCE = new ADUtils();
    }

    public static ADUtils getInstance() {
        return Holder.INSTANCE;
    }

    private ADUtils() {
    }

    public boolean shouldShowAD(AdvertModel model) {
        boolean shouldShow = false;
        switch (model.getDisplayMode()){
            case 0:
                shouldShow = false;
                break;
            case 1:
                shouldShow = !ADUtils.getInstance().isADShownToday();
                break;
            case 2:
                shouldShow = true;
                break;
        }
        if (shouldShow) {
            shouldShow = model.getEnable();
        }
        return shouldShow;
    }

    public boolean isADShownToday() {
        long showTime = mSPUtils.get(KEY_AD, 0L);
        long currTime = System.currentTimeMillis();
        if (currTime - showTime > 24 * 60 * 60 * 1000L) {
            return false;
        }
        Date currDate = new Date(currTime);
        Date showDate = new Date(showTime);
        if (currDate.getYear() != showDate.getYear()) {
            return false;
        }
        if (currDate.getMonth() != showDate.getMonth()) {
            return false;
        }
        if (currDate.getDay() != showDate.getDay()) {
            return false;
        }
        return true;
    }

    public void setAdShown() {
        mSPUtils.save(KEY_AD, System.currentTimeMillis());
    }
}
