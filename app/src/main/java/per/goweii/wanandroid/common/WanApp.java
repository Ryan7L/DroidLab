package per.goweii.wanandroid.common;

import androidx.annotation.NonNull;
import androidx.startup.AppInitializer;

import per.goweii.wanandroid.di.AppContainer;
import per.goweii.wanandroid.startup.LoggerInitializer;
import per.goweii.wanandroid.core.base.BaseApp;

/**
 * 应用入口 Application。
 *
 * 主进程启动期初始化已统一交由 Jetpack App Startup（{@link per.goweii.wanandroid.startup.AppStartupInitializer}）
 * 按依赖图自动调度；此处仅负责提供手动 DI 容器 {@link AppContainer}，并在辅助进程补齐日志/崩溃初始化。
 */
public class WanApp extends BaseApp {

    private volatile AppContainer mAppContainer;

    @Override
    public void onCreate() {
        super.onCreate();
        if (!isMainProcess()) {
            AppInitializer.getInstance(this).initializeComponent(LoggerInitializer.class);
        }
    }

    @NonNull
    public AppContainer getAppContainer() {
        if (mAppContainer == null) {
            synchronized (this) {
                if (mAppContainer == null) {
                    mAppContainer = new AppContainer(this);
                }
            }
        }
        return mAppContainer;
    }
}
