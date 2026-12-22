package per.goweii.wanandroid.core.base;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.os.Bundle;

import androidx.viewbinding.ViewBinding;

import org.greenrobot.eventbus.EventBus;

import per.goweii.wanandroid.core.CoreInit;
import per.goweii.wanandroid.core.mvp.MvpActivity;
import per.goweii.wanandroid.core.receiver.LoginNotifier;
import per.goweii.wanandroid.core.ui.dialog.LoadingDialog;
import per.goweii.wanandroid.core.util.EdgeToEdgeUtils;
import per.goweii.wanandroid.core.util.listener.SimpleCallback;
import per.goweii.wanandroid.core.util.LoadingBarManager;

/**
 * @author Cuizhen
 * @version v1.0.0
 * @date 2018/4/4-下午1:23
 */
public abstract class BaseActivity<P extends BasePresenter, V extends ViewBinding> extends MvpActivity<P, V> {
    private LoadingDialog mLoadingDialog = null;
    private LoadingBarManager mLoadingBarManager = null;

    /**
     * 是否注册事件分发，默认不绑定
     */
    protected boolean isRegisterEventBus() {
        return false;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Resolve overlays before AppCompat restores fragments and inflates views.
        CoreInit.getInstance().initializeTheme(this);
        super.onCreate(savedInstanceState);
        LoginNotifier.observe(this, data -> {
            if (data == LoginNotifier.NOT_LOGIN) {
                SimpleCallback<Activity> callback = CoreInit.getInstance().getOnGoLoginCallback();
                if (callback != null) {
                    callback.onResult(getActivity());
                }
            }
        });
    }

    /**
     * 是否自动为根布局补充底部系统导航栏安全边距（适配 targetSdk >= 35 强制 Edge-to-Edge）
     * 已自行在底部栏或全屏页面处理 WindowInsets 的 Activity 可重写返回 false
     */
    protected boolean applyDefaultBottomSystemBarInset() {
        return true;
    }

    @Override
    protected void initialize() {
        if (binding != null && applyDefaultBottomSystemBarInset()) {
            EdgeToEdgeUtils.applyBottomSystemBarInset(binding.getRoot());
        }
        if (isRegisterEventBus()) {
            EventBus.getDefault().register(this);
        }
        super.initialize();
    }

    @Override
    protected void onDestroy() {
        clearLoading();
        super.onDestroy();
        if (isRegisterEventBus()) {
            EventBus.getDefault().unregister(this);
        }
    }

    @Override
    public void showLoadingDialog() {
        if (mLoadingDialog == null) {
            mLoadingDialog = LoadingDialog.with(getContext());
        }
        mLoadingDialog.show();
    }

    @Override
    public void dismissLoadingDialog() {
        if (mLoadingDialog != null) {
            mLoadingDialog.dismiss();
        }
    }

    @Override
    public void showLoadingBar() {
        if (mLoadingBarManager == null) {
            mLoadingBarManager = LoadingBarManager.attach(getWindow().getDecorView());
        }
        mLoadingBarManager.show();
    }

    @Override
    public void dismissLoadingBar() {
        if (mLoadingBarManager != null) {
            mLoadingBarManager.dismiss();
        }
    }

    @Override
    public void clearLoading() {
        if (mLoadingBarManager != null) {
            mLoadingBarManager.clear();
            mLoadingBarManager.detach();
        }
        mLoadingBarManager = null;
        if (mLoadingDialog != null) {
            mLoadingDialog.clear();
        }
        mLoadingDialog = null;
    }

}
