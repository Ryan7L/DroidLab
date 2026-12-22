package per.goweii.wanandroid.feature.login.fragment;

import android.content.Context;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import per.goweii.core.base.BaseFragment;
import per.goweii.core.ui.toast.ToastMaker;
import per.goweii.core.util.InputMethodUtils;
import per.goweii.wanandroid.R;
import per.goweii.wanandroid.databinding.FragmentRegisterBinding;
import per.goweii.wanandroid.event.LoginEvent;
import per.goweii.wanandroid.feature.login.activity.AuthActivity;
import per.goweii.wanandroid.feature.login.model.UserEntity;
import per.goweii.wanandroid.feature.login.presenter.RegisterPresenter;
import per.goweii.wanandroid.feature.login.view.RegisterView;
import per.goweii.wanandroid.widget.InputView;
import per.goweii.wanandroid.widget.PasswordInputView;
import per.goweii.wanandroid.widget.SubmitView;

/**
 * @author CuiZhen
 * @date 2019/5/16
 * GitHub: https://github.com/goweii
 */
public class RegisterFragment extends BaseFragment<RegisterPresenter, FragmentRegisterBinding> implements RegisterView {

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
        binding.llGoLogin.setOnClickListener(this);
        binding.svRegister.setOnClickListener(this);
        binding.pivRegisterPassword.setOnPwdFocusChangedListener(new PasswordInputView.OnPwdFocusChangedListener() {
            @Override
            public void onFocusChanged(boolean focus) {
                mActivity.doEyeAnim(focus);
            }
        });
        binding.pivRegisterPasswordAgain.setOnPwdFocusChangedListener(new PasswordInputView.OnPwdFocusChangedListener() {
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
                binding.svRegister,
                binding.pivRegisterAccount.getEditText(),
                binding.pivRegisterPassword.getEditText(),
                binding.pivRegisterPasswordAgain.getEditText());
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
        if (id == R.id.ll_go_login) {
                mActivity.changeToLogin();
        } else if (id == R.id.sv_register) {
                InputMethodUtils.hide(binding.svRegister);
                register();
        } else {
                return false;
        }
        return true;
    }

    private void register() {
        String password = binding.pivRegisterPassword.getText();
        String repassword = binding.pivRegisterPasswordAgain.getText();
        if (!TextUtils.equals(password, repassword)) {
            ToastMaker.showShort(getString(R.string.make_sure_that_the_password_is_the_same_for_the_two_times));
            return;
        }
        String username = binding.pivRegisterAccount.getText();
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
