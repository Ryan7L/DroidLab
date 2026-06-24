package com.ryan.wanandroid.utils;

import com.ryan.wanandroid.model.model.SplashAdModel;
import com.ryan.wanandroid.utils.utils.SPUtils;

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

    public boolean shouldShowAD(SplashAdModel splashAdModel) {
        boolean shouldShow = switch (splashAdModel.getShowMode()) {
            case DO_NOT_SHOW -> false;
            case ONCE_OF_DAY -> !ADUtils.getInstance().isADShownToday();
            case EVERY_TIME -> true;
        };
        if (shouldShow) {
            shouldShow = splashAdModel.getShouldShowNow();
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
