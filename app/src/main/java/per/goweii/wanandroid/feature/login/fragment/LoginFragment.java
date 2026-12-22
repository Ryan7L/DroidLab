package per.goweii.wanandroid.feature.login.fragment;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import per.goweii.core.base.BaseFragment;
import per.goweii.core.ui.toast.ToastMaker;
import per.goweii.core.util.InputMethodUtils;
import per.goweii.wanandroid.R;
import per.goweii.wanandroid.databinding.FragmentLoginBinding;
import per.goweii.wanandroid.event.LoginEvent;
import per.goweii.wanandroid.feature.login.activity.AuthActivity;
import per.goweii.wanandroid.feature.login.model.UserEntity;
import per.goweii.wanandroid.feature.login.presenter.LoginPresenter;
import per.goweii.wanandroid.feature.login.view.LoginView;
import per.goweii.wanandroid.widget.InputView;
import per.goweii.wanandroid.widget.PasswordInputView;
import per.goweii.wanandroid.widget.SubmitView;

/**
 * @author CuiZhen
 * @date 2019/5/16
 * GitHub: https://github.com/goweii
 */
public class LoginFragment extends BaseFragment<LoginPresenter, FragmentLoginBinding> implements LoginView {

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
        binding.llGoRegister.setOnClickListener(this);
        binding.svLogin.setOnClickListener(this);
        binding.pivLoginPassword.setOnPwdFocusChangedListener(new PasswordInputView.OnPwdFocusChangedListener() {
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
        mActivity.getSoftInputHelper().moveWith(binding.svLogin,
                binding.pivLoginAccount.getEditText(), binding.pivLoginPassword.getEditText());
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
    protected boolean onClick1(View v) {
        int id = v.getId();
        if (id == R.id.ll_go_register) {
                mActivity.changeToRegister();
        } else if (id == R.id.sv_login) {
                InputMethodUtils.hide(binding.svLogin);
                String userName = binding.pivLoginAccount.getText();
                String password = binding.pivLoginPassword.getText();
                presenter.login(userName, password, false);
        } else {
                return false;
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
