package com.ryan.droidlab.core.base;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.viewbinding.ViewBinding;

import com.ryan.droidlab.core.CoreInit;
import com.ryan.droidlab.core.receiver.LoginReceiver;
import com.ryan.droidlab.core.utils.LoadingBarManager;
import com.ryan.droidlab.ui.dialog.LoadingDialog;
import com.ryan.droidlab.utils.ClickHelper;
import com.ryan.droidlab.utils.listener.SimpleCallback;

import org.greenrobot.eventbus.EventBus;

public abstract class BaseActivity<P extends BasePresenter, V extends ViewBinding> extends AppCompatActivity implements BaseView, View.OnClickListener {

    protected P presenter;
    protected V binding;

    private LoadingDialog mLoadingDialog;
    private LoadingBarManager mLoadingBarManager;
    private LoginReceiver mLoginReceiver;

    /**
     * 是否注册 EventBus
     */
    protected boolean isRegisterEventBus() {
        return false;
    }

    /**
     * 初始化 ViewBinding
     */
    @Nullable
    protected abstract V initViewBinding(@NonNull LayoutInflater inflater);

    /**
     * 初始化 Presenter
     */
    @Nullable
    protected abstract P initPresenter();

    protected abstract void initView();

    protected abstract void loadData();

    protected void initWindow() {
    }

    // ================= 生命周期 =================

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        initWindow();

        binding = initViewBinding(getLayoutInflater());
        if (binding != null) {
            setContentView(binding.getRoot());
        }

        attachPresenter();

        if (isRegisterEventBus()) {
            EventBus.getDefault().register(this);
        }

        initView();
        loadData();
    }

    private void attachPresenter() {
        if (presenter == null) {
            presenter = initPresenter();
        }
        if (presenter != null) {
            presenter.attach(this);
        }
    }

    @SuppressLint("HandlerLeak")
    @Override
    protected void onResume() {
        super.onResume();

        mLoginReceiver = LoginReceiver.register(this, data -> {
            if (data == LoginReceiver.NOT_LOGIN) {
                SimpleCallback<Activity> callback = CoreInit.getInstance().getOnGoLoginCallback();
                if (callback != null) {
                    callback.onResult(this);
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

        if (presenter != null) {
            presenter.detach();
        }

        if (isRegisterEventBus()) {
            EventBus.getDefault().unregister(this);
        }

        super.onDestroy();
    }

    // ================= 点击 =================

    protected boolean onClick1(View v) {
        return false;
    }

    protected void onClick2(View v) {
    }

    @Override
    public void onClick(View v) {
        if (!onClick1(v)) {
            ClickHelper.onlyFirstSameView(v, this::onClick2);
        }
    }

    // ================= Loading =================

    @Override
    public void showLoadingDialog() {
        if (mLoadingDialog == null) {
            mLoadingDialog = LoadingDialog.with(this);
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

    // ================= Utils =================

    @Override
    public Context getContext() {
        return this;
    }

    protected Activity getActivity() {
        return this;
    }
}