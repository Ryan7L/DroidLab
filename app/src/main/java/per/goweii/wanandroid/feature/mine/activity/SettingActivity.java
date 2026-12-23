package per.goweii.wanandroid.feature.mine.activity;

import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.CompoundButton;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import per.goweii.wanandroid.core.base.BaseActivity;
import per.goweii.wanandroid.core.l10n.L10nManager;
import per.goweii.wanandroid.core.ui.dialog.ListDialog;
import per.goweii.wanandroid.core.ui.dialog.TipDialog;
import per.goweii.wanandroid.core.ui.toast.ToastMaker;
import per.goweii.wanandroid.core.util.listener.SimpleCallback;
import per.goweii.rxhttp.request.base.BaseBean;
import per.goweii.wanandroid.R;
import per.goweii.wanandroid.common.Constant;
import per.goweii.wanandroid.core.ai.AiModel;
import per.goweii.wanandroid.core.ai.AiProvider;
import per.goweii.wanandroid.core.recreate_anim.RecreateAnimation;
import per.goweii.refactory.web.policy.HostInterceptUtils;
import per.goweii.wanandroid.databinding.ActivitySettingBinding;
import per.goweii.wanandroid.event.LoginEvent;
import per.goweii.wanandroid.event.SettingChangeEvent;
import per.goweii.wanandroid.feature.mine.presenter.SettingPresenter;
import per.goweii.wanandroid.feature.mine.view.SettingView;
import per.goweii.wanandroid.core.theme.Skin;
import per.goweii.wanandroid.core.theme.SkinManager;
import per.goweii.wanandroid.core.theme.ThemeModeManager;
import per.goweii.wanandroid.utils.SettingUtils;
import per.goweii.wanandroid.utils.UrlOpenUtils;
import per.goweii.wanandroid.utils.UserUtils;

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
public class SettingActivity extends BaseActivity<SettingPresenter, ActivitySettingBinding> implements SettingView {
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
        binding.llLanguage.setOnClickListener(this);
        binding.rlInterceptHost.setOnClickListener(this);
        binding.llThemeMode.setOnClickListener(this);
        binding.llSkin.setOnClickListener(this);
        binding.llAi.setOnClickListener(this);
        binding.llCache.setOnClickListener(this);
        binding.llAbout.setOnClickListener(this);
        binding.llPrivacyPolicy.setOnClickListener(this);
        binding.llLogout.setOnClickListener(this);
        binding.rlInterceptHost.setOnLongClickListener(v -> { HostInterruptActivity.start(getContext()); return true; });
        updateLanguage();
        updateThemeModeUI();
        updateSkinUI();
        mShowQA = SettingUtils.getInstance().isShowQA();
        binding.scShowQa.setChecked(mShowQA);
        mShowTop = SettingUtils.getInstance().isShowTop();
        binding.scShowTop.setChecked(mShowTop);
        mShowBanner = SettingUtils.getInstance().isShowBanner();
        binding.scShowBanner.setChecked(mShowBanner);
        mShowReadLaterNotification = SettingUtils.getInstance().isShowReadLaterNotification();
        binding.scShowReadLaterNotification.setChecked(mShowReadLaterNotification);
        mUrlIntercept = SettingUtils.getInstance().getUrlInterceptType();
        binding.tvInterceptHost.setText(HostInterceptUtils.getName(mUrlIntercept));
        binding.scShowQa.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton v, boolean isChecked) {
                SettingUtils.getInstance().setShowQA(isChecked);
            }
        });
        binding.scShowTop.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton v, boolean isChecked) {
                SettingUtils.getInstance().setShowTop(isChecked);
            }
        });
        binding.scShowBanner.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton v, boolean isChecked) {
                SettingUtils.getInstance().setShowBanner(isChecked);
            }
        });
        binding.scShowReadLaterNotification.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton v, boolean isChecked) {
                SettingUtils.getInstance().setShowReadLaterNotification(isChecked);
            }
        });
        if (UserUtils.getInstance().isLogin()) {
            binding.llLogout.setVisibility(View.VISIBLE);
        } else {
            binding.llLogout.setVisibility(View.GONE);
        }
    }

    private void updateLanguage() {
        Locale locale = L10nManager.getApplicationLocale();
        if (locale != null) {
            binding.tvLanguage.setText(L10nManager.getDisplayName(locale));
        } else {
            binding.tvLanguage.setText(R.string.follow_the_system);
        }
    }

    private void updateThemeModeUI() {
        final SettingUtils.ThemeMode themeMode = SettingUtils.getInstance().getThemeMode();
        switch (themeMode) {
            case FOLLOW_SYSTEM:
                binding.tvThemeMode.setText(getString(R.string.follow_the_system));
                break;
            case LIGHT:
                binding.tvThemeMode.setText(getString(R.string.light_mode));
                break;
            case DARK:
                binding.tvThemeMode.setText(getString(R.string.dark_mode));
                break;
        }
    }

    private void updateSkinUI() {
        binding.tvSkin.setText(SkinManager.current().getLabelRes());
    }

    @Override
    protected void loadData() {
        presenter.getCacheSize();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (SettingUtils.getInstance().isAiEnabled()) {
            AiProvider aiProvider = AiProvider.getProvider(SettingUtils.getInstance().getAiProvider());
            AiModel aiModel = aiProvider.getModel(SettingUtils.getInstance().getAiModel());
            binding.tvAi.setText(String.format("%s (%s)", aiModel.getName(), aiProvider.getName()));
        } else {
            binding.tvAi.setText(R.string.disabled);
        }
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
    protected void onClick2(View v) {
        int id = v.getId();
        if (id == R.id.ll_language) {
                LanguageActivity.start(getContext());
        } else if (id == R.id.ll_theme_mode) {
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
                                        ThemeModeManager.applyMode(SettingActivity.this);
                                    }
                                }
                                ).start();
                            }
                        })
                        .show();
        } else if (id == R.id.ll_skin) {
                final List<Skin> skins = Arrays.asList(Skin.values());
                final List<String> nameList = new ArrayList<>(skins.size());
                for (Skin skin : skins) {
                    nameList.add(getString(skin.getLabelRes()));
                }
                final Skin selectedSkin = SkinManager.current();
                final int selectedPos = skins.indexOf(selectedSkin);

                ListDialog.with(getContext())
                        .cancelable(true)
                        .title(getString(R.string.skin))
                        .datas(nameList)
                        .currSelectPos(selectedPos)
                        .onItemSelectedListener(new ListDialog.OnItemSelectedListener() {
                            @Override
                            public void onSelect(String data, int pos) {
                                if (selectedPos == pos) {
                                    return;
                                }
                                SkinManager.select(skins.get(pos));
                            }
                        })
                        .onDismissListener(new ListDialog.OnDismissListener() {
                            @Override
                            public void onPreDismiss(String data, int pos) {
                            }

                            @Override
                            public void onPostDismiss(String data, int pos) {
                                if (selectedSkin == SkinManager.current()) {
                                    return;
                                }
                                new RecreateAnimation(SettingActivity.this, new Runnable() {
                                    @Override
                                    public void run() {
                                        SkinManager.recreateActivities();
                                    }
                                }).start();
                            }
                        })
                        .show();
        } else if (id == R.id.rl_intercept_host) {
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
                                binding.tvInterceptHost.setText(HostInterceptUtils.getName(pos));
                                SettingUtils.getInstance().setUrlInterceptType(pos);
                            }
                        })
                        .show();
        } else if (id == R.id.ll_cache) {
                TipDialog.with(getContext())
                        .message(R.string.are_you_sure_you_want_to_clear_your_cache)
                        .onYes(new SimpleCallback<Void>() {
                            @Override
                            public void onResult(Void data) {
                                presenter.clearCache();
                            }
                        })
                        .show();
        } else if (id == R.id.ll_ai) {
                AiSettingActivity.start(getContext());
        } else if (id == R.id.ll_about) {
                AboutActivity.start(getContext());
        } else if (id == R.id.ll_privacy_policy) {
                UrlOpenUtils.Companion
                        .with(Constant.PRIVACY_POLICY_URL)
                        .open(getContext());
        } else if (id == R.id.ll_logout) {
                TipDialog.with(getContext())
                        .message(R.string.are_you_sure_you_want_to_log_out)
                        .onYes(new SimpleCallback<Void>() {
                            @Override
                            public void onResult(Void data) {
                                presenter.logout();
                            }
                        })
                        .show();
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
        binding.tvCache.setText(size);
    }
}
