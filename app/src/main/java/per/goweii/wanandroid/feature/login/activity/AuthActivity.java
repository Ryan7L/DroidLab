package per.goweii.wanandroid.feature.login.activity;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.viewpager.widget.ViewPager;

import kotlin.Unit;
import kotlin.jvm.functions.Function0;
import per.goweii.actionbarex.common.ActionBarCommon;
import per.goweii.core.adapter.FixedFragmentPagerAdapter;
import per.goweii.core.base.BaseActivity;
import per.goweii.core.ui.toast.ToastMaker;
import per.goweii.core.util.SoftInputHelper;
import per.goweii.core.util.display.DisplayInfoUtils;
import per.goweii.swipeback.SwipeBackAbility;
import per.goweii.swipeback.SwipeBackDirection;
import per.goweii.wanandroid.R;
import per.goweii.wanandroid.databinding.ActivityAuthBinding;
import per.goweii.wanandroid.feature.login.fragment.LoginFragment;
import per.goweii.wanandroid.feature.login.fragment.RegisterFragment;
import per.goweii.wanandroid.feature.login.model.LoginInfoEntity;
import per.goweii.wanandroid.feature.login.presenter.AuthPresenter;
import per.goweii.wanandroid.feature.login.view.AuthView;
import per.goweii.wanandroid.widget.LogoAnimView;
import per.goweii.wanandroid.widget.ParallaxStackLayout;

/**
 * @author CuiZhen
 * @date 2019/5/15
 * GitHub: https://github.com/goweii
 */
public class AuthActivity extends BaseActivity<AuthPresenter, ActivityAuthBinding> implements AuthView, SwipeBackAbility.Direction {

    private static final int REQ_CODE_OPEN_QUICK_LOGIN = 1;
    private static final int REQ_CODE_USE_QUICK_LOGIN = 2;

    private SoftInputHelper mSoftInputHelper;

    private LoginFragment loginFragment = null;
    private RegisterFragment registerFragment = null;

    public static void startPasswordLogin(Context context) {
        Intent intent = new Intent(context, AuthActivity.class);
        context.startActivity(intent);
        if (context instanceof Activity) {
            Activity activity = (Activity) context;
            activity.overridePendingTransition(R.anim.swipeback_activity_open_bottom_in,
                    R.anim.swipeback_activity_open_alpha_out);
        }
    }

    public static void startQuickLogin(Context context) {
        QuickLoginActivity.Companion.startForUse(context, true);
    }

    @SwipeBackDirection
    @Override
    public int swipeBackDirection() {
        return SwipeBackDirection.BOTTOM;
    }

    @Nullable
    @Override
    protected ActivityAuthBinding initViewBinding(@NonNull LayoutInflater inflater) {
        return ActivityAuthBinding.inflate(inflater);
    }

    @Nullable
    @Override
    protected AuthPresenter initPresenter() {
        return new AuthPresenter();
    }

    @Override
    protected void initView() {
        int pt = DisplayInfoUtils.getInstance().getStatusBarHeight() + getResources().getDimensionPixelSize(R.dimen.action_bar_height);
        binding.rlInput.setPadding(0, pt, 0, 0);
        mSoftInputHelper = SoftInputHelper.attach(this).moveBy(binding.rlInput).moveWithScroll();
        FixedFragmentPagerAdapter adapter = new FixedFragmentPagerAdapter(getSupportFragmentManager());
        binding.vp.setAdapter(adapter);
        loginFragment = LoginFragment.create();
        registerFragment = RegisterFragment.create();
        adapter.setFragmentList(loginFragment, registerFragment);
    }

    @Override
    protected void loadData() {
        //tryUseLoginByBiometric();
    }

    @Override
    protected void onStart() {
        super.onStart();
    }

    @Override
    protected void onStop() {
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(
                R.anim.swipeback_activity_close_alpha_in,
                R.anim.swipeback_activity_close_bottom_out
        );
    }

    public SoftInputHelper getSoftInputHelper() {
        return mSoftInputHelper;
    }

    public void changeToRegister() {
        if (binding.vp != null) {
            binding.vp.setCurrentItem(1);
        }
    }

    public void changeToLogin() {
        if (binding.vp != null) {
            binding.vp.setCurrentItem(0);
        }
    }

    public void tryOpenLoginByBiometric(String username, String password) {
        QuickLoginActivity.Companion
                .startForOpen(this, new LoginInfoEntity(username, password), REQ_CODE_OPEN_QUICK_LOGIN);
    }

    public void tryUseLoginByBiometric() {
        QuickLoginActivity.Companion
                .startForUse(this, false, REQ_CODE_USE_QUICK_LOGIN);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        switch (requestCode) {
            case REQ_CODE_OPEN_QUICK_LOGIN:
                if (resultCode == RESULT_OK) {
                    ToastMaker.showShort(getString(R.string.enabled_quick_sign_in_successfully));
                }
                finish();
                break;
            case REQ_CODE_USE_QUICK_LOGIN:
                if (resultCode == RESULT_OK) {
                    ToastMaker.showShort(getString(R.string.quick_sign_in_successful));
                    finish();
                } else {
                    ToastMaker.showShort(getString(R.string.quick_sign_in_failed));
                }
                break;
            default:
                break;
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        binding.lav.randomBlink();
    }

    public void doEyeAnim(boolean close) {
        if (close) {
            binding.lav.close(null);
        } else {
            binding.lav.open(new Function0<Unit>() {
                @Override
                public Unit invoke() {
                    if (binding.lav != null) {
                        binding.lav.randomBlink();
                    }
                    return null;
                }
            });
        }
    }
}
