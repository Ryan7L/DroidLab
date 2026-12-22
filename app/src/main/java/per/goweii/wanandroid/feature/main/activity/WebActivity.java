package per.goweii.wanandroid.feature.main.activity;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.text.TextUtils;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.OnApplyWindowInsetsListener;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.net.URLEncoder;
import java.util.Arrays;
import java.util.List;

import per.goweii.actionbarex.ActionBarEx;
import per.goweii.anylayer.Layer;
import per.goweii.core.base.BaseActivity;
import per.goweii.core.ui.toast.ToastMaker;
import per.goweii.core.util.CopyUtils;
import per.goweii.core.util.InputMethodUtils;
import per.goweii.core.util.IntentUtils;
import per.goweii.core.util.LogUtils;
import per.goweii.core.util.listener.OnClickListener2;
import per.goweii.swipeback.SwipeBackAbility;
import per.goweii.wanandroid.BuildConfig;
import per.goweii.wanandroid.R;
import per.goweii.wanandroid.databinding.ActivityWebBinding;
import per.goweii.wanandroid.data.local.model.ReadLaterModel;
import per.goweii.wanandroid.feature.main.dialog.ArticleShareDialog;
import per.goweii.wanandroid.feature.main.dialog.WebGuideDialog;
import per.goweii.wanandroid.feature.main.dialog.WebMenuDialog;
import per.goweii.wanandroid.feature.main.dialog.WebQuickDialog;
import per.goweii.wanandroid.feature.main.model.CollectArticleEntity;
import per.goweii.wanandroid.feature.main.presenter.WebPresenter;
import per.goweii.wanandroid.utils.GuideSPUtils;
import per.goweii.wanandroid.core.router.Router;
import per.goweii.wanandroid.core.tts.TtsManager;
import per.goweii.wanandroid.core.tts.TtsSource;
import per.goweii.wanandroid.core.web.WebHolder;
import per.goweii.wanandroid.widget.CollectView;
import per.goweii.wanandroid.core.web.view.WebContainer;

/**
 * @author CuiZhen
 * @date 2019/5/15
 * GitHub: https://github.com/goweii
 */
public class WebActivity extends BaseActivity<WebPresenter, ActivityWebBinding> implements per.goweii.wanandroid.feature.main.view.WebView, SwipeBackAbility.OnlyEdge, SwipeBackAbility.ForceEdge {

    private int mArticleId = -1;
    private int mCollectId = -1;
    private String mTitle = "";
    private String mAuthor = "";
    private String mUrl = "";

    private WebGuideDialog mWebGuideDialog = null;
    private WebHolder mWebHolder;
    private WebQuickDialog mWebQuickDialog;
    private EditText mEtTitle;
    private ImageView mIvInto;
    private CollectView mCvCollect;

    public static void start(Context context, String url, String title,
                             int articleId, int collectId, boolean collected) {
        Intent intent = new Intent(context, WebActivity.class);
        intent.putExtra("url", url);
        intent.putExtra("title", title);
        intent.putExtra("articleId", articleId);
        intent.putExtra("collectId", collectId);
        intent.putExtra("collected", collected);
        context.startActivity(intent);
    }

    public void refreshSwipeBackOnlyEdge() {
    }

    @Override
    public boolean swipeBackOnlyEdge() {
        return true;
    }

    @Override
    public boolean swipeBackForceEdge() {
        return true;
    }

    @Nullable
    @Override
    protected ActivityWebBinding initViewBinding(@NonNull LayoutInflater inflater) {
        return ActivityWebBinding.inflate(inflater);
    }

    @Nullable
    @Override
    protected WebPresenter initPresenter() {
        return new WebPresenter();
    }

    @Override
    protected void initView() {
        mEtTitle = binding.ab.getView(R.id.et_title);
        mIvInto = binding.ab.getView(R.id.iv_into);
        mCvCollect = binding.ab.getView(R.id.cv_collect);
        Uri uri = Router.getUriFrom(getIntent());
        if (uri != null) {
            mUrl = uri.toString();
        } else {
            mArticleId = getIntent().getIntExtra("articleId", -1);
            mCollectId = getIntent().getIntExtra("collectId", -1);
            mTitle = getIntent().getStringExtra("title");
            mAuthor = getIntent().getStringExtra("author");
            mUrl = getIntent().getStringExtra("url");
        }
        mTitle = mTitle == null ? "" : mTitle;
        mAuthor = mAuthor == null ? "" : mAuthor;
        mUrl = mUrl == null ? "" : mUrl;
        boolean collected = getIntent().getBooleanExtra("collected", false);
        if (collected) {
            CollectArticleEntity entity = new CollectArticleEntity();
            entity.setArticleId(mArticleId);
            entity.setCollectId(mCollectId);
            entity.setTitle(mTitle);
            entity.setAuthor(mAuthor);
            entity.setUrl(mUrl);
            entity.setCollect(true);
            presenter.addCollected(entity);
        }
        binding.ivMenu.setOnClickListener(new OnClickListener2() {
            @Override
            public void onClick2(View v) {
                showMenuDialog();
            }
        });
        binding.ivBack.setOnClickListener(new OnClickListener2() {
            @Override
            public void onClick2(View v) {
                if (mWebHolder.canGoBack()) {
                    mWebHolder.goBack();
                } else {
                    finish();
                }
            }
        });
        binding.ivForward.setOnClickListener(new OnClickListener2() {
            @Override
            public void onClick2(View v) {
                if (mWebHolder.canGoForward()) {
                    mWebHolder.goForward();
                }
            }
        });
        binding.wc.setOnTouchDownListener(new WebContainer.OnTouchDownListener() {
            @Override
            public void onTouchDown() {
                mEtTitle.clearFocus();
            }
        });
        binding.wc.setOnDoubleClickListener(new WebContainer.OnDoubleClickListener() {
            @Override
            public void onDoubleClick(float x, float y) {
                collect();
            }
        });
        mIvInto.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String url = mEtTitle.getText().toString();
                if (!TextUtils.isEmpty(url)) {
                    Uri uri = Uri.parse(url);
                    if (TextUtils.equals(uri.getScheme(), "http") || TextUtils.equals(uri.getScheme(), "https")) {
                        mWebHolder.loadUrl(url);
                    }
                }
                mEtTitle.clearFocus();
            }
        });
        mEtTitle.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_GO) {
                    mIvInto.performClick();
                    return true;
                }
                return false;
            }
        });
        mEtTitle.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                updateTitle();
                if (hasFocus) {
                    InputMethodUtils.show(mEtTitle);
                    showQuickDialog();
                } else {
                    InputMethodUtils.hide(mEtTitle);
                    dismissQuickDialog();
                }
            }
        });
        mCvCollect.setOnClickListener(new CollectView.OnClickListener() {
            @Override
            public void onClick(CollectView v) {
                if (v.isChecked()) {
                    collect();
                } else {
                    uncollect();
                }
            }
        });

        ViewCompat.setOnApplyWindowInsetsListener(binding.flBottomBar, new OnApplyWindowInsetsListener() {
            @NonNull
            @Override
            public WindowInsetsCompat onApplyWindowInsets(@NonNull View v, @NonNull WindowInsetsCompat insets) {
                final int b = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom;
                binding.flBottomBar.setPadding(0, 0, 0, b);
                return insets;
            }
        });
    }

    @Override
    protected void loadData() {
        mWebHolder = WebHolder.with(this, binding.wc)
                .setOnPageTitleCallback(new WebHolder.OnPageTitleCallback() {
                    @Override
                    public void onReceivedTitle(@NonNull String title) {
                        updateTitle();
                        presenter.updateReadRecordTitle(mWebHolder.getUrl(), title);
                    }
                })
                .setOnPageLoadCallback(new WebHolder.OnPageLoadCallback() {
                    @Override
                    public void onPageStarted() {
                        mEtTitle.clearFocus();
                        presenter.addReadRecord(mWebHolder.getUrl(), mWebHolder.getTitle(), mWebHolder.getPercent());
                    }

                    @Override
                    public void onPageFinished() {
                        presenter.updateReadRecordTitle(mWebHolder.getUrl(), mWebHolder.getTitle());
                        showWebGuideDialogIfNeeded();
                        Uri uri = Uri.parse(mWebHolder.getUrl());
                        String message = uri.getQueryParameter("scrollToKeywords");
                        if (!TextUtils.isEmpty(message)) {
                            mWebHolder.scrollToKeywords(Arrays.asList(message.split(",")));
                        }
                    }
                })
                .setOnHistoryUpdateCallback(new WebHolder.OnHistoryUpdateCallback() {
                    @Override
                    public void onHistoryUpdate(boolean isReload) {
                        resetCollect();
                        if (mWebHolder.canGoBack()) {
                            binding.ivBack.setImageResource(R.drawable.ic_back);
                        } else {
                            binding.ivBack.setImageResource(R.drawable.ic_close);
                        }
                        switchIconEnable(binding.ivForward, mWebHolder.canGoForward());
                    }
                })
                .setOnPageProgressCallback(new WebHolder.OnPageProgressCallback() {
                    @Override
                    public void onShowProgress() {
                    }

                    @Override
                    public void onProgressChanged(int progress) {
                    }

                    @Override
                    public void onHideProgress() {
                        presenter.isAddedReadLater(mWebHolder.getUrl());
                    }
                });
        mWebHolder.loadUrl(mUrl);
        mWebHolder.setOnPageScrollEndListener(new WebHolder.OnPageScrollEndListener() {
            @Override
            public void onPageScrollEnd() {
                if (isReadLater()) {
                    presenter.deleteReadLater(mWebHolder.getUrl());
                }
            }
        });
        mWebHolder.setOnPageScrollChangeListener(new WebHolder.OnPageScrollChangeListener() {
            @Override
            public void onPageScrolled(float percent) {
                presenter.updateReadRecordPercent(mWebHolder.getUrl(), percent);
            }
        });
    }

    private void showWebGuideDialogIfNeeded() {
        if (GuideSPUtils.getInstance().isWebGuideShown()) {
            return;
        }
        if (mWebGuideDialog != null) {
            return;
        }
        mWebGuideDialog = new WebGuideDialog(getContext());
        mWebGuideDialog.addOnVisibleChangeListener(new Layer.OnVisibleChangedListener() {
            @Override
            public void onShow(@NonNull Layer layer) {
            }

            @Override
            public void onDismiss(@NonNull Layer layer) {
                GuideSPUtils.getInstance().setWebGuideShown();
                mWebGuideDialog = null;
            }
        });
        mWebGuideDialog.show();
    }

    private void showQuickDialog() {
        if (mWebQuickDialog == null) {
            mWebQuickDialog = new WebQuickDialog(binding.ab, new WebQuickDialog.OnQuickClickListener() {
                @Override
                public void onCopyLink() {
                    CopyUtils.copyText(mWebHolder.getUrl());
                    ToastMaker.showShort(getString(R.string.copied));
                }

                @Override
                public void onBrowser() {
                    IntentUtils.openBrowser(getContext(), mUrl);
                }

                @Override
                public void onWanPwd() {
                    String url = URLEncoder.encode(mWebHolder.getUrl());
                    StringBuilder s = new StringBuilder();
                    String content = getString(R.string.your_friend_shared_a_link_with_you);
                    String key = String.format(BuildConfig.WANPWD_FORMAT, BuildConfig.WANPWD_TYPE_WEB, url);
                    s.append(String.format(content, key));
                    LogUtils.d("UserPageActivity", s);
                    CopyUtils.copyText(s.toString());
                    ToastMaker.showShort(getString(R.string.copied));
                }
            });
            mWebQuickDialog.addOnDismissListener(new Layer.OnDismissListener() {
                @Override
                public void onPreDismiss(@NonNull Layer layer) {
                }

                @Override
                public void onPostDismiss(@NonNull Layer layer) {
                    mEtTitle.clearFocus();
                }
            });
        }
        mWebQuickDialog.show();
    }

    private void dismissQuickDialog() {
        if (mWebQuickDialog != null) {
            mWebQuickDialog.dismiss();
        }
    }

    private void showMenuDialog() {
        WebMenuDialog.show(getContext(), mWebHolder.getUrl(),
                isCollect(), isReadLater(),
                new WebMenuDialog.OnMenuClickListener() {
                    @Override
                    public void onShareArticle() {
                        ShareArticleActivity.start(getContext(), mWebHolder.getTitle(), mWebHolder.getUrl());
                    }

                    @Override
                    public void onCollect() {
                        toggleCollect();
                    }

                    @Override
                    public void onReadLater() {
                        if (isReadLater()) {
                            presenter.deleteReadLater(mWebHolder.getUrl());
                        } else {
                            presenter.addReadLater(mWebHolder.getUrl(), mWebHolder.getTitle());
                        }
                    }

                    @Override
                    public void onHome() {
                        int step = 0;
                        while (mWebHolder.canGoBackOrForward(step - 1)) step--;
                        mWebHolder.goBackOrForward(step);
                    }

                    @Override
                    public void onRefresh() {
                        mWebHolder.reload();
                    }

                    @Override
                    public void onGoTop() {
                        mWebHolder.goTop();
                    }

                    @Override
                    public void onCloseActivity() {
                        finish();
                    }

                    @Override
                    public void onShare() {
                        mWebHolder.getShareInfo(new WebHolder.OnShareInfoCallback() {
                            @Override
                            public void onShareInfo(@NonNull String url,
                                                    @NonNull List<String> covers,
                                                    @NonNull String title,
                                                    @NonNull String desc) {
                                new ArticleShareDialog(getContext(), covers, title, desc, url).show();
                            }
                        });
                    }

                    @Override
                    public void onOpenInBrowser() {
                        IntentUtils.openBrowser(getContext(), mUrl);
                    }

                    @Override
                    public void onListen() {
                        startListen();
                    }
                });
    }

    private void updateTitle() {
        mEtTitle.setTag(mWebHolder.getUrl());
        if (mEtTitle.hasFocus()) {
            mEtTitle.setText(mWebHolder.getUrl());
        } else {
            if (!TextUtils.isEmpty(mWebHolder.getTitle())) {
                mEtTitle.setText(mWebHolder.getTitle());
            } else {
                mEtTitle.setText(mWebHolder.getUrl());
            }
        }
    }

    private void resetCollect() {
        mCvCollect.setChecked(isCollect(), true);
    }

    private void switchIconEnable(View view, boolean enable) {
        if (enable) {
            view.setEnabled(true);
            view.setAlpha(1.0F);
        } else {
            view.setEnabled(false);
            view.setAlpha(0.382F);
        }
    }

    @Override
    protected void onPause() {
        mWebHolder.onPause();
        super.onPause();
    }

    @Override
    protected void onResume() {
        mWebHolder.onResume();
        super.onResume();
    }

    @Override
    protected void onDestroy() {
        mWebHolder.onDestroy(true);
        super.onDestroy();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (mWebHolder.handleKeyEvent(keyCode, event)) {
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private boolean isCollect() {
        CollectArticleEntity entity = findCollected();
        if (entity == null) return false;
        return entity.isCollect();
    }

    private boolean isReadLater() {
        ReadLaterModel entity = findReadLater();
        return entity != null;
    }

    private CollectArticleEntity findCollected() {
        String url = mWebHolder.getUrl();
        return presenter.findCollected(url);
    }

    private ReadLaterModel findReadLater() {
        String url = mWebHolder.getUrl();
        return presenter.findReadLater(url);
    }

    private CollectArticleEntity newCollectArticleEntity() {
        CollectArticleEntity entity = new CollectArticleEntity();
        entity.setCollect(false);
        String url = mWebHolder.getUrl();
        entity.setUrl(url);
        if (TextUtils.equals(url, mUrl)) {
            entity.setCollectId(mCollectId);
            if (mArticleId > 0) {
                entity.setArticleId(mArticleId);
            } else {
                entity.setAuthor(mAuthor);
                entity.setTitle(TextUtils.isEmpty(mTitle) ? mWebHolder.getTitle() : mTitle);
            }
        } else {
            entity.setTitle(mWebHolder.getTitle());
        }
        return entity;
    }

    private void toggleCollect() {
        if (isCollect()) {
            uncollect();
        } else {
            collect();
        }
    }

    private void collect() {
        CollectArticleEntity entity = findCollected();
        if (entity != null) {
            if (entity.isCollect()) {
                resetCollect();
                return;
            }
        }
        if (entity == null) {
            entity = newCollectArticleEntity();
        }
        presenter.collect(entity);
    }

    private void uncollect() {
        CollectArticleEntity entity = findCollected();
        if (entity == null) {
            resetCollect();
            return;
        }
        if (!entity.isCollect()) {
            resetCollect();
            return;
        }
        presenter.uncollect(entity);
    }

    private void startListen() {
        mWebHolder.getHtml(new WebHolder.OnHtmlCallback() {
            @Override
            public void onHtml(@NonNull String url, @NonNull String html) {
                if (!TextUtils.equals(mWebHolder.getUrl(), url)) {
                    return;
                }
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                mWebHolder.getShareInfo(new WebHolder.OnShareInfoCallback() {
                    @Override
                    public void onShareInfo(@NonNull String url, @NonNull List<String> covers, @NonNull String title, @NonNull String desc) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        String cover = null;
                        for (int i = 0; i < covers.size(); i++) {
                            if (!TextUtils.isEmpty(covers.get(i))) {
                                cover = covers.get(i);
                                break;
                            }
                        }
                        final TtsSource source = new TtsSource(url, cover, title, html);
                        final TtsManager ttsm = TtsManager.getInstance(WebActivity.this);
                        if (!ttsm.isSpeaking()) {
                            ttsm.playSource(source);
                        } else {
                            ttsm.addSource(source);
                        }
                    }
                });
            }
        });
    }

    @Override
    public void collectSuccess(CollectArticleEntity entity) {
        resetCollect();
    }

    @Override
    public void collectFailed(String msg) {
        ToastMaker.showShort(msg);
        resetCollect();
    }

    @Override
    public void uncollectSuccess(CollectArticleEntity entity) {
        resetCollect();
    }

    @Override
    public void uncollectFailed(String msg) {
        ToastMaker.showShort(msg);
        resetCollect();
    }

    @Override
    public void isAddedReadLaterSuccess(ReadLaterModel data) {
        if (TextUtils.equals(data.getLink(), mWebHolder.getUrl())) {
        }
    }
}
