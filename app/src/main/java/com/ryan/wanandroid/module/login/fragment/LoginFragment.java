package com.ryan.wanandroid.module.login.fragment;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.ryan.droidlab.core.base.BaseFragment;
import com.ryan.droidlab.ui.toast.ToastMaker;
import com.ryan.droidlab.utils.InputMethodUtils;
import com.ryan.wanandroid.R;
import com.ryan.wanandroid.databinding.FragmentLoginBinding;
import com.ryan.wanandroid.event.LoginEvent;
import com.ryan.wanandroid.module.login.activity.AuthActivity;
import com.ryan.wanandroid.module.login.model.UserEntity;
import com.ryan.wanandroid.module.login.presenter.LoginPresenter;
import com.ryan.wanandroid.module.login.view.LoginView;
import com.ryan.wanandroid.widget.InputView;
import com.ryan.wanandroid.widget.PasswordInputView;
import com.ryan.wanandroid.widget.SubmitView;

/**
 * @author CuiZhen
 * @date 2019/5/16
 * GitHub: https://github.com/goweii
 */
public class LoginFragment extends BaseFragment<LoginPresenter, FragmentLoginBinding> implements LoginView {

    LinearLayout ll_go_register;
    InputView piv_account;
    PasswordInputView piv_password;
    SubmitView sv_login;

    private AuthActivity mActivity;

    public static LoginFragment create() {
        return new LoginFragment();
    }

    @Nullable
    @Override
    protected FragmentLoginBinding initViewBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentLoginBinding.inflate(inflater, container, false);
    }

    @Nullable
    @Override
    protected LoginPresenter initPresenter() {
        return new LoginPresenter();
    }

    @Override
    public void onAttach(Context context) {
        super.onAttach(context);
        mActivity = (AuthActivity) context;
    }

    @Override
    protected void initView() {
        ll_go_register = binding.llGoRegister;
        piv_account = binding.pivLoginAccount;
        piv_password = binding.pivLoginPassword;
        sv_login = binding.svLogin;
        ll_go_register.setOnClickListener(this);
        sv_login.setOnClickListener(this);
        piv_password.setOnPwdFocusChangedListener(new PasswordInputView.OnPwdFocusChangedListener() {
            @Override
            public void onFocusChanged(boolean focus) {
                mActivity.doEyeAnim(focus);
            }
        });
    }

    @Override
    protected void loadData() {
    }

    @Override
    public void onActivityCreated(@Nullable Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);
        mActivity.getSoftInputHelper().moveWith(sv_login,
                piv_account.getEditText(), piv_password.getEditText());
    }

    @Override
    public void onVisible(boolean isFirstVisible) {
        super.onVisible(isFirstVisible);
    }

    @Override
    public void onInvisible() {
        super.onInvisible();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
    }

    @Override
    public void onClick(View v) {
        super.onClick(v);
    }

    @Override
    protected boolean onClick1(View v) {
        switch (v.getId()) {
            default:
                return false;
            case R.id.ll_go_register:
                mActivity.changeToRegister();
                break;
            case R.id.sv_login:
                InputMethodUtils.hide(sv_login);
                String userName = piv_account.getText();
                String password = piv_password.getText();
                presenter.login(userName, password, false);
                break;
        }
        return true;
    }

    public void loginByBiometric(String username, String password) {
        presenter.login(username, password, true);
    }

    @Override
    public void loginSuccess(int code, UserEntity data, String username, String password, boolean isBiometric) {
        new LoginEvent(true).post();
        if (isBiometric) {
            finish();
        } else {
            mActivity.tryOpenLoginByBiometric(username, password);
        }
    }

    @Override
    public void loginFailed(int code, String msg) {
        ToastMaker.showShort(msg);
    }
}
