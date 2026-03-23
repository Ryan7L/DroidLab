package com.ryan.droidlab.core.base;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.viewbinding.ViewBinding;

import org.greenrobot.eventbus.EventBus;

import com.ryan.droidlab.core.utils.LoadingBarManager;
import com.ryan.droidlab.ui.dialog.LoadingDialog;
import com.ryan.droidlab.utils.ClickHelper;

/**
 * @author Cuizhen
 * @version v1.0.0
 * @date 2018/3/10-下午12:38
 */
public abstract class BaseFragment<P extends BasePresenter, V extends ViewBinding>
        extends LazyFragment implements BaseView, View.OnClickListener {

    protected P presenter;
    protected V binding;

    private LoadingDialog mLoadingDialog;
    private LoadingBarManager mLoadingBarManager;

    /**
     * 是否注册 EventBus
     */
    protected boolean isRegisterEventBus() {
        return false;
    }

    @Nullable
    protected abstract P initPresenter();

    @Nullable
    protected abstract V initViewBinding(@NonNull LayoutInflater inflater,
                                         @Nullable ViewGroup container);

    protected abstract void initView();

    protected abstract void loadData();

    // ================= 生命周期 =================

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {

        View view = super.onCreateView(inflater, container, savedInstanceState);

        binding = initViewBinding(inflater, container);
        if (binding != null) {
            view = binding.getRoot();
        }

        setRootView(view);
        return view;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        attachPresenter();

        if (isRegisterEventBus()) {
            EventBus.getDefault().register(this);
        }

        initView();
    }

    @Override
    protected void onVisible(boolean isFirstVisible) {
        super.onVisible(isFirstVisible);

        attachPresenter();

        if (isFirstVisible) {
            loadData();
        }
    }
    public void finish() {
        if (getActivity() != null) {
            getActivity().finish();
        }
    }
    private void attachPresenter() {
        if (presenter == null) {
            presenter = initPresenter();
        }
        if (presenter != null) {
            presenter.attach(this);
        }
    }

    @Override
    protected int getLayoutRes() {
        return 0;
    }

    @Override
    public void onDestroyView() {
        clearLoading();

        if (presenter != null) {
            presenter.detach();
        }

        if (isRegisterEventBus()) {
            EventBus.getDefault().unregister(this);
        }

        binding = null;

        super.onDestroyView();
    }

    // ================= 点击 =================

    protected boolean onClick1(View v) {
        return false;
    }

    protected void onClick2(View v) {}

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
            mLoadingBarManager = LoadingBarManager.attach(getRootView());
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
