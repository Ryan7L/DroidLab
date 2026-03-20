package com.ryan.wanandroid.module.mine.activity;

import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.os.LocaleListCompat;

import com.ryan.droidlab.core.base.BaseActivity;
import com.ryan.droidlab.ui.dialog.ListDialog;
import com.ryan.droidlab.ui.dialog.TipDialog;
import com.ryan.droidlab.ui.toast.ToastMaker;
import com.ryan.droidlab.utils.listener.SimpleCallback;
import com.ryan.wanandroid.R;
import com.ryan.wanandroid.common.Constant;
import com.ryan.wanandroid.databinding.ActivitySettingBinding;
import com.ryan.wanandroid.event.LoginEvent;
import com.ryan.wanandroid.event.SettingChangeEvent;
import com.ryan.wanandroid.module.mine.presenter.SettingPresenter;
import com.ryan.wanandroid.module.mine.view.SettingView;
import com.ryan.wanandroid.utils.DarkModeUtils;
import com.ryan.wanandroid.utils.SettingUtils;
import com.ryan.wanandroid.utils.UrlOpenUtils;
import com.ryan.wanandroid.utils.UserUtils;
import com.ryan.wanandroid.utils.recreate_anim.RecreateAnimation;
import com.ryan.wanandroid.utils.web.HostInterceptUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import per.goweii.rxhttp.request.base.BaseBean;

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
public class SettingActivity extends BaseActivity<SettingPresenter, ActivitySettingBinding> implements SettingView {
    TextView tv_theme_mode;
    TextView tv_show_read_later_notification_title;
    TextView tv_show_read_later_notification_desc;
    SwitchCompat sc_show_read_later_notification;
    SwitchCompat sc_show_top;
    SwitchCompat sc_show_banner;
    SwitchCompat sc_show_qa;
    TextView tv_intercept_host;
    TextView tv_cache;
    TextView tv_curr_version;
    LinearLayout ll_logout;

    private boolean mShowQA;
    private boolean mShowBanner;
    private boolean mShowTop;
    private boolean mShowReadLaterNotification;
    private int mUrlIntercept;

    public static void start(Context context) {
        Intent intent = new Intent(context, SettingActivity.class);
        context.startActivity(intent);
    }

    @Nullable
    @Override
    protected ActivitySettingBinding initViewBinding(@NonNull LayoutInflater inflater) {
        return ActivitySettingBinding.inflate(inflater);
    }

    @Nullable
    @Override
    protected SettingPresenter initPresenter() {
        return new SettingPresenter();
    }
    @Override
    protected void initView() {
        tv_theme_mode = binding.tvThemeMode;
        tv_show_read_later_notification_title = binding.tvShowReadLaterNotificationTitle;
        tv_show_read_later_notification_desc = binding.tvShowReadLaterNotificationDesc;
        sc_show_read_later_notification = binding.scShowReadLaterNotification;
        sc_show_top = binding.scShowTop;
        sc_show_banner = binding.scShowBanner;
        sc_show_qa = binding.scShowQa;
        tv_intercept_host = binding.tvInterceptHost;
        tv_cache = binding.tvCache;
        tv_curr_version = binding.tvCurrVersion;
        ll_logout = binding.llLogout;
        binding.llLanguage.setOnClickListener(this);
        binding.llThemeMode.setOnClickListener(this);
        binding.llCache.setOnClickListener(this);
        binding.llAbout.setOnClickListener(this);
        binding.llPrivacyPolicy.setOnClickListener(this);
        binding.llLogout.setOnClickListener(this);
        binding.rlInterceptHost.setOnClickListener(this);
        binding.rlInterceptHost.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                switch (v.getId()) {
                    default:
                        break;
                    case R.id.rl_intercept_host:
                        HostInterruptActivity.start(getContext());
                        break;
                }
                return true;
            }
        });
        updateLanguage();
        updateThemeModeUI();
        mShowQA = SettingUtils.getInstance().isShowQA();
        sc_show_qa.setChecked(mShowQA);
        mShowTop = SettingUtils.getInstance().isShowTop();
        sc_show_top.setChecked(mShowTop);
        mShowBanner = SettingUtils.getInstance().isShowBanner();
        sc_show_banner.setChecked(mShowBanner);
        mShowReadLaterNotification = SettingUtils.getInstance().isShowReadLaterNotification();
        sc_show_read_later_notification.setChecked(mShowReadLaterNotification);
        mUrlIntercept = SettingUtils.getInstance().getUrlInterceptType();
        tv_intercept_host.setText(HostInterceptUtils.getName(mUrlIntercept));
        sc_show_qa.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton v, boolean isChecked) {
                SettingUtils.getInstance().setShowQA(isChecked);
            }
        });
        sc_show_top.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton v, boolean isChecked) {
                SettingUtils.getInstance().setShowTop(isChecked);
            }
        });
        sc_show_banner.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton v, boolean isChecked) {
                SettingUtils.getInstance().setShowBanner(isChecked);
            }
        });
        sc_show_read_later_notification.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton v, boolean isChecked) {
                SettingUtils.getInstance().setShowReadLaterNotification(isChecked);
            }
        });
        if (UserUtils.getInstance().isLogin()) {
            ll_logout.setVisibility(View.VISIBLE);
        } else {
            ll_logout.setVisibility(View.GONE);
        }
    }

    private void updateLanguage() {
        LocaleListCompat applicationLocales = AppCompatDelegate.getApplicationLocales();
        if (!applicationLocales.isEmpty()) {
            Locale locale = applicationLocales.get(0);
            Objects.requireNonNull(locale);
            String displayName = locale.getDisplayLanguage();
            binding.tvLanguage.setText(displayName);
        } else {
            binding.tvLanguage.setText(R.string.follow_the_system);
        }
    }

    private void updateThemeModeUI() {
        final SettingUtils.ThemeMode themeMode = SettingUtils.getInstance().getThemeMode();
        switch (themeMode) {
            case FOLLOW_SYSTEM:
                tv_theme_mode.setText(getString(R.string.follow_the_system));
                break;
            case LIGHT:
                tv_theme_mode.setText(getString(R.string.light_mode));
                break;
            case DARK:
                tv_theme_mode.setText(getString(R.string.dark_mode));
                break;
        }
    }

    @Override
    protected void loadData() {
        presenter.getCacheSize();
    }

    @Override
    protected void onStop() {
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        postSettingChangedEvent();
    }

    private void postSettingChangedEvent() {
        boolean showQAChanged = mShowQA != SettingUtils.getInstance().isShowQA();
        boolean showTopChanged = mShowTop != SettingUtils.getInstance().isShowTop();
        boolean showBannerChanged = mShowBanner != SettingUtils.getInstance().isShowBanner();
        boolean urlInterceptChanged = mUrlIntercept != SettingUtils.getInstance().getUrlInterceptType();
        if (showQAChanged || showTopChanged || showBannerChanged || urlInterceptChanged) {
            SettingChangeEvent event = new SettingChangeEvent();
            event.setShowQAChanged(showQAChanged);
            event.setShowTopChanged(showTopChanged);
            event.setShowBannerChanged(showBannerChanged);
            event.post();
        }
    }





    @Override
    public void onClick(View v) {
        super.onClick(v);
    }

    @Override
    protected void onClick2(View v) {
        switch (v.getId()) {
            case R.id.ll_language:
                LanguageActivity.start(getContext());
                break;
            case R.id.ll_theme_mode:
                final List<SettingUtils.ThemeMode> themeModes = Arrays.asList(SettingUtils.ThemeMode.values());
                final List<String> nameList = new ArrayList<>(themeModes.size());
                for (SettingUtils.ThemeMode themeMode : themeModes) {
                    switch (themeMode) {
                        case FOLLOW_SYSTEM:
                            nameList.add(getString(R.string.follow_the_system));
                            break;
                        case LIGHT:
                            nameList.add(getString(R.string.light_mode));
                            break;
                        case DARK:
                            nameList.add(getString(R.string.dark_mode));
                            break;
                    }
                }
                final SettingUtils.ThemeMode selectedThemeMode = SettingUtils.getInstance().getThemeMode();
                final int selectedPos = themeModes.indexOf(selectedThemeMode);

                ListDialog.with(getContext())
                        .cancelable(true)
                        .title(getString(R.string.theme_mode))
                        .datas(nameList)
                        .currSelectPos(selectedPos)
                        .onItemSelectedListener(new ListDialog.OnItemSelectedListener() {
                            @Override
                            public void onSelect(String data, int pos) {
                                if (selectedPos == pos) {
                                    return;
                                }
                                SettingUtils.ThemeMode themeMode = themeModes.get(pos);
                                SettingUtils.getInstance().setThemeMode(themeMode);
                            }
                        })
                        .onDismissListener(new ListDialog.OnDismissListener() {
                            @Override
                            public void onPreDismiss(String data, int pos) {
                            }

                            @Override
                            public void onPostDismiss(String data, int pos) {
                                if (selectedThemeMode == SettingUtils.getInstance().getThemeMode()) {
                                    return;
                                }
                                new RecreateAnimation(SettingActivity.this, new Runnable() {
                                    @Override
                                    public void run() {
                                        DarkModeUtils.initDarkMode(SettingActivity.this);
                                    }
                                }
                                ).start();
                            }
                        })
                        .show();
                break;
            case R.id.rl_intercept_host:
                ListDialog.with(getContext())
                        .cancelable(true)
                        .title(getString(R.string.web_blocking))
                        .datas(HostInterceptUtils.getName(HostInterceptUtils.TYPE_NOTHING),
                                HostInterceptUtils.getName(HostInterceptUtils.TYPE_ONLY_WHITE),
                                HostInterceptUtils.getName(HostInterceptUtils.TYPE_INTERCEPT_BLACK))
                        .currSelectPos(SettingUtils.getInstance().getUrlInterceptType())
                        .onItemSelectedListener(new ListDialog.OnItemSelectedListener() {
                            @Override
                            public void onSelect(String data, int pos) {
                                tv_intercept_host.setText(HostInterceptUtils.getName(pos));
                                SettingUtils.getInstance().setUrlInterceptType(pos);
                            }
                        })
                        .show();
                break;
            case R.id.ll_cache:
                TipDialog.with(getContext())
                        .message(R.string.are_you_sure_you_want_to_clear_your_cache)
                        .onYes(new SimpleCallback<Void>() {
                            @Override
                            public void onResult(Void data) {
                                presenter.clearCache();
                            }
                        })
                        .show();
                break;
            case R.id.ll_about:
                AboutActivity.start(getContext());
                break;
            case R.id.ll_privacy_policy:
                UrlOpenUtils.Companion
                        .with(Constant.PRIVACY_POLICY_URL)
                        .open(getContext());
                break;
            case R.id.ll_logout:
                TipDialog.with(getContext())
                        .message(R.string.are_you_sure_you_want_to_log_out)
                        .onYes(new SimpleCallback<Void>() {
                            @Override
                            public void onResult(Void data) {
                                presenter.logout();
                            }
                        })
                        .show();
                break;
            default:
                break;
        }
    }

    @Override
    public void logoutSuccess(int code, BaseBean data) {
        UserUtils.getInstance().logout();
        new LoginEvent(false).post();
        finish();
    }

    @Override
    public void logoutFailed(int code, String msg) {
        ToastMaker.showShort(msg);
    }

    @Override
    public void getCacheSizeSuccess(String size) {
        tv_cache.setText(size);
    }
}
