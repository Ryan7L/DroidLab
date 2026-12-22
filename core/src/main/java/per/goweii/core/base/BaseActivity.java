package per.goweii.core.base;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.os.Bundle;

import androidx.viewbinding.ViewBinding;

import org.greenrobot.eventbus.EventBus;

import per.goweii.core.CoreInit;
import per.goweii.core.mvp.MvpActivity;
import per.goweii.core.receiver.LoginReceiver;
import per.goweii.core.ui.dialog.LoadingDialog;
import per.goweii.core.util.listener.SimpleCallback;
import per.goweii.core.utils.LoadingBarManager;

/**
 * @author Cuizhen
 * @version v1.0.0
 * @date 2018/4/4-下午1:23
 */
public abstract class BaseActivity<P extends BasePresenter, V extends ViewBinding> extends MvpActivity<P, V> {
    private LoadingDialog mLoadingDialog = null;
    private LoadingBarManager mLoadingBarManager = null;
    private LoginReceiver mLoginReceiver;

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
    }

    @Override
    protected void initialize() {
        if (isRegisterEventBus()) {
            EventBus.getDefault().register(this);
        }
        super.initialize();
    }

    @SuppressLint("HandlerLeak")
    @Override
    protected void onResume() {
        super.onResume();
        mLoginReceiver = LoginReceiver.register(this, new SimpleCallback<Integer>() {
            @Override
            public void onResult(Integer data) {
                if (data == LoginReceiver.NOT_LOGIN) {
                    SimpleCallback<Activity> callback = CoreInit.getInstance().getOnGoLoginCallback();
                    if (callback != null) {
                        callback.onResult(getActivity());
                    }
                }
            }
        });
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (mLoginReceiver != null) {
            mLoginReceiver.unregister();
        }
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
