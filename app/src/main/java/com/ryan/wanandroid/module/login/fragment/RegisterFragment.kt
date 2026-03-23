package com.ryan.wanandroid.module.login.fragment;

import android.content.Context;
import android.os.Bundle;
import android.text.TextUtils;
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
import com.ryan.wanandroid.databinding.FragmentRegisterBinding;
import com.ryan.wanandroid.event.LoginEvent;
import com.ryan.wanandroid.module.login.activity.AuthActivity;
import com.ryan.wanandroid.module.login.model.UserEntity;
import com.ryan.wanandroid.module.login.presenter.RegisterPresenter;
import com.ryan.wanandroid.module.login.view.RegisterView;
import com.ryan.wanandroid.widget.InputView;
import com.ryan.wanandroid.widget.PasswordInputView;
import com.ryan.wanandroid.widget.SubmitView;

/**
 * @author CuiZhen
 * @date 2019/5/16
 * GitHub: https://github.com/goweii
 */
public class RegisterFragment extends BaseFragment<RegisterPresenter, FragmentRegisterBinding> implements RegisterView {

    LinearLayout ll_go_login;
    InputView piv_account;
    PasswordInputView piv_password;
    PasswordInputView piv_password_again;
    SubmitView sv_register;

    private AuthActivity mActivity;

    public static RegisterFragment create() {
        return new RegisterFragment();
    }

    @Nullable
    @Override
    protected FragmentRegisterBinding initViewBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentRegisterBinding.inflate(inflater, container, false);
    }

    @Nullable
    @Override
    protected RegisterPresenter initPresenter() {
        return new RegisterPresenter();
    }

    @Override
    public void onAttach(Context context) {
        super.onAttach(context);
        mActivity = (AuthActivity) context;
    }

    @Override
    protected void initView() {
        ll_go_login = binding.llGoLogin;
        piv_account = binding.pivRegisterAccount;
        piv_password = binding.pivRegisterPassword;
        piv_password_again = binding.pivRegisterPasswordAgain;
        sv_register = binding.svRegister;
        ll_go_login.setOnClickListener(this);
        sv_register.setOnClickListener(this);
        piv_password.setOnPwdFocusChangedListener(new PasswordInputView.OnPwdFocusChangedListener() {
            @Override
            public void onFocusChanged(boolean focus) {
                mActivity.doEyeAnim(focus);
            }
        });
        piv_password_again.setOnPwdFocusChangedListener(new PasswordInputView.OnPwdFocusChangedListener() {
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
        mActivity.getSoftInputHelper().moveWith(
                sv_register,
                piv_account.getEditText(),
                piv_password.getEditText(),
                piv_password_again.getEditText());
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
            case R.id.ll_go_login:
                mActivity.changeToLogin();
                break;
            case R.id.sv_register:
                InputMethodUtils.hide(sv_register);
                register();
                break;
        }
        return true;
    }

    private void register() {
        String password = piv_password.getText();
        String repassword = piv_password_again.getText();
        if (!TextUtils.equals(password, repassword)) {
            ToastMaker.showShort(getString(R.string.make_sure_that_the_password_is_the_same_for_the_two_times));
            return;
        }
        String username = piv_account.getText();
        presenter.register(username, password, repassword);
    }

    @Override
    public void registerSuccess(int code, UserEntity data, String username, String password) {
        new LoginEvent(true).post();
        mActivity.tryOpenLoginByBiometric(username, password);
        //finish();
    }

    @Override
    public void registerFailed(int code, String msg) {
        ToastMaker.showShort(msg);
    }
}
