package com.ryan.wanandroid.common;

import com.ryan.devdroid.common.utils.InitTaskRunner;
import com.ryan.wanandroid.core.base.BaseApp;

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
public class WanApp extends BaseApp {
    @Override
    public void onCreate() {
        super.onCreate();
        new InitTaskRunner(this)
                .add(new SmartRefreshInitTask())
                .add(new CookieManagerInitTask())
                .add(new NightModeInitTask())
                .add(new ThemeInitTask())
                .add(new GrayFilterInitTask())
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
