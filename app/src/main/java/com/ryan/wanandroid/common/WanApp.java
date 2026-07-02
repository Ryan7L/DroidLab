package com.ryan.wanandroid.common;

import android.app.Application;

import com.ryan.devdroid.common.utils.ActivityStackManager;
import com.ryan.devdroid.common.utils.AppManager;
import com.ryan.devdroid.common.utils.InitTaskRunner;

import io.reactivex.plugins.RxJavaPlugins;

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
public class WanApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        AppManager.INSTANCE.init(this);
        ActivityStackManager.INSTANCE.init(this);
        RxJavaPlugins.setErrorHandler(throwable -> throwable.printStackTrace());
        new InitTaskRunner(this)
                .add(new SmartRefreshInitTask())
                .add(new CookieManagerInitTask())
                .add(new NightModeInitTask())
                .add(new ThemeInitTask())
                .add(new SwipeBackInitTask())
                .add(new CoreInitTask())
                .add(new RxHttpInitTask())
                .add(new WanDbInitTask())
                .add(new WanCacheInitTask())
                .add(new CrashInitTask())
                .add(new ReadingModeTask())
                .run();

    }
}
