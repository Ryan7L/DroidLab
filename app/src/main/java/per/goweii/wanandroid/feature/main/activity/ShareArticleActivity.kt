package per.goweii.wanandroid.feature.main.activity;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.text.Editable;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import per.goweii.wanandroid.core.base.BaseActivity;
import per.goweii.wanandroid.core.ui.toast.ToastMaker;
import per.goweii.wanandroid.core.util.InputMethodUtils;
import per.goweii.wanandroid.core.util.LogUtils;
import per.goweii.wanandroid.core.util.listener.OnClickListener2;
import per.goweii.wanandroid.core.util.listener.SimpleTextWatcher;
import per.goweii.rxhttp.request.base.BaseBean;
import per.goweii.wanandroid.R;
import per.goweii.wanandroid.core.web.WebHolder;
import per.goweii.wanandroid.databinding.ActivityShareArticleBinding;
import per.goweii.wanandroid.feature.main.presenter.ShareArticlePresenter;
import per.goweii.wanandroid.feature.main.view.ShareArticleView;
import per.goweii.wanandroid.utils.UrlOpenUtils;
import per.goweii.wanandroid.utils.UserUtils;

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
public class ShareArticleActivity extends BaseActivity<ShareArticlePresenter, ActivityShareArticleBinding> implements ShareArticleView {

    private static final String TAG = ShareArticleActivity.class.getSimpleName();

    private WebHolder mWebHolder;

    public static void start(Context context) {
        start(context, "");
    }

    public static void start(Context context, String link) {
        start(context, "", link);
    }

    public static void start(Context context, String title, String link) {
        if (!UserUtils.getInstance().doIfLogin(context)) {
            return;
        }
        Intent intent = new Intent(context, ShareArticleActivity.class);
        intent.putExtra("title", title);
        intent.putExtra("link", link);
        context.startActivity(intent);
    }

    @Nullable
    @Override
    protected ActivityShareArticleBinding initViewBinding(@NonNull LayoutInflater inflater) {
        return ActivityShareArticleBinding.inflate(inflater);
    }

    @Nullable
    @Override
    protected ShareArticlePresenter initPresenter() {
        return new ShareArticlePresenter();
    }

    @Override
    protected void initView() {
        binding.tvOpen.setOnClickListener(this);
        binding.tvRefresh.setOnClickListener(this);
        binding.tvShare.setOnClickListener(new OnClickListener2() {
            @Override
            public void onClick2(View v) {
                String title = binding.etTitle.getText().toString();
                if (TextUtils.isEmpty(title)) {
                    binding.etTitle.requestFocus();
                    return;
                }
                String link = binding.etLink.getText().toString();
                if (TextUtils.isEmpty(link)) {
                    binding.etLink.requestFocus();
                    return;
                }
                InputMethodUtils.hide(binding.etLink);
                presenter.shareArticle(title, link);
            }
        });
        String link = getIntent().getStringExtra("link");
        if (!TextUtils.isEmpty(link)) {
            binding.etLink.setText(link);
        }
        String title = getIntent().getStringExtra("title");
        if (TextUtils.isEmpty(title)) {
            refreshTitle(link);
        } else {
            resetTitle(title);
        }
        binding.etLink.addTextChangedListener(new SimpleTextWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
                refreshTitle(s.toString());
            }
        });
    }

    @Override
    protected void loadData() {
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mWebHolder != null) {
            mWebHolder.onResume();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (mWebHolder != null) {
            mWebHolder.onPause();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (mWebHolder != null) {
            mWebHolder.onDestroy(true);
        }
    }

    private boolean isCorrectUrl(String url) {
        if (TextUtils.isEmpty(url)) return false;
        Uri uri = Uri.parse(url);
        if (uri == null) return false;
        String scheme = uri.getScheme();
        if (!TextUtils.equals(scheme, "https") && !TextUtils.equals(scheme, "http")) return false;
        return !TextUtils.isEmpty(uri.getHost());
    }

    private void refreshTitle(String url) {
        LogUtils.i(TAG, "refreshTitle=" + url);
        if (mWebHolder != null) {
            mWebHolder.stopLoading();
        }
        if (!isCorrectUrl(url)) {
            resetTitle("");
            return;
        }
        if (mWebHolder == null) {
            mWebHolder = WebHolder.with(this, binding.wc)
                    .setOnPageTitleCallback(new WebHolder.OnPageTitleCallback() {
                        @Override
                        public void onReceivedTitle(@NonNull String title) {
                            resetTitle(title);
                        }
                    })
                    .loadUrl(url);
        } else {
            mWebHolder.loadUrl(url);
        }
    }

    private void resetTitle(String title) {
        if (binding.etTitle == null) {
            return;
        }
        if (TextUtils.equals(binding.etTitle.getText().toString(), title)) {
            return;
        }
        binding.etTitle.setText(title);
        binding.etTitle.setSelection(title.length());
    }

    @Override
    protected void onClick2(View v) {
        int id = v.getId();
        if (id == R.id.tv_refresh) {
                refreshTitle(binding.etLink.getText().toString());
        } else if (id == R.id.tv_open) {
                UrlOpenUtils.Companion
                        .with(binding.etLink.getText().toString())
                        .title(binding.etTitle.getText().toString())
                        .open(getContext());
        }
    }

    @Override
    public void shareArticleSuccess(int code, BaseBean data) {
        finish();
    }

    @Override
    public void shareArticleFailed(int code, String msg) {
        ToastMaker.showShort(msg);
    }
}
