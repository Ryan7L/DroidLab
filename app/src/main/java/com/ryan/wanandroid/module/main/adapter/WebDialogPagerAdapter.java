package com.ryan.wanandroid.module.main.adapter;

import android.app.Activity;
import android.util.SparseArray;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.viewpager.widget.PagerAdapter;

import com.ryan.wanandroid.common.core.web.core.WebViewCallbackManager;
import com.ryan.wanandroid.common.core.web.core.WebViewPool;
import com.ryan.wanandroid.common.core.web.core.view.WebContainer;
import com.ryan.wanandroid.common.core.web.wan.WebViewWrapper;
import com.ryan.wanandroid.R;
import com.ryan.wanandroid.model.ArticleBean;

import java.util.List;

/**
 * @author CuiZhen
 * @date 2019/8/31
 * GitHub: https://github.com/goweii
 */
public class WebDialogPagerAdapter extends PagerAdapter {

    private final Activity mActivity;
    private final List<ArticleBean> mTopUrls;
    private final List<ArticleBean> mUrls;
    private final SparseArray<WebViewWrapper> mWebs = new SparseArray<>();

    private OnDoubleClickListener mOnDoubleClickListener = null;

    public WebDialogPagerAdapter(Activity activity, List<ArticleBean> topUrls, List<ArticleBean> urls) {
        mTopUrls = topUrls;
        mUrls = urls;
        mActivity = activity;
    }

    public void setOnDoubleClickListener(OnDoubleClickListener onDoubleClickListener) {
        mOnDoubleClickListener = onDoubleClickListener;
    }

    public WebViewWrapper getWeb(int pos) {
        return mWebs.get(pos);
    }

    public void resumeAndPauseOthersAgentWeb(int pos) {
        for (int i = 0; i < mWebs.size(); i++) {
            int index = mWebs.keyAt(i);
            WebViewWrapper web = mWebs.valueAt(i);
            if (web == null) {
                continue;
            }
            if (index == pos) {
                web.onResume();
            } else {
                web.onPause();
            }
        }
    }

    public void pauseAllWeb() {
        for (int i = 0; i < mWebs.size(); i++) {
            WebViewWrapper web = mWebs.valueAt(i);
            if (web == null) {
                continue;
            }
            web.onPause();
        }
    }

    public void destroyAllWeb() {
        for (int i = 0; i < mWebs.size(); i++) {
            WebViewWrapper web = mWebs.valueAt(i);
            if (web != null) {
                WebViewPool.getInstance().releaseHolder(web,true);
            }
        }
    }

    public ArticleBean getArticleBean(int pos) {
        int topUrlCount = mTopUrls == null ? 0 : mTopUrls.size();
        if (pos < topUrlCount) {
            return mTopUrls.get(pos);
        }
        return mUrls.get(pos - topUrlCount);
    }

    @Override
    public int getCount() {
        int count = 0;
        if (mTopUrls != null) {
            count += mTopUrls.size();
        }
        if (mUrls != null) {
            count += mUrls.size();
        }
        return count;
    }

    @NonNull
    @Override
    public Object instantiateItem(@NonNull ViewGroup container, int position) {
        final ArticleBean bean = getArticleBean(position);
        View rootView = LayoutInflater.from(container.getContext()).inflate(R.layout.dialog_web_vp_item, container, false);
        WebContainer wc = rootView.findViewById(R.id.dialog_web_wc);
        wc.setOnDoubleClickListener(new WebContainer.OnDoubleClickListener() {
            @Override
            public void onDoubleClick(float x, float y) {
                if (bean != null && mOnDoubleClickListener != null) {
                    mOnDoubleClickListener.onDoubleClick(bean);
                }
            }
        });
        WebViewWrapper web = WebViewPool.getInstance().obtainHolder(mActivity,wc,null,false)
                .setAllowOpenOtherApp(false)
                .setAllowOpenDownload(false)
                .setAllowRedirect(false)
                .setOverrideUrlInterceptor(new WebViewCallbackManager.OverrideUrlInterceptor() {
                    @Override
                    public boolean onOverrideUrl(String url) {
                        return true;
                    }
                })
                .loadUrl(bean != null ? bean.getLink() : "");
        mWebs.put(position, web);
        container.addView(rootView);
        return rootView;
    }

    @Override
    public void destroyItem(@NonNull ViewGroup container, int position, @NonNull Object object) {
        WebViewWrapper web = mWebs.get(position);
        WebViewPool.getInstance().releaseHolder(web,false);
        mWebs.remove(position);
    }

    @Override
    public boolean isViewFromObject(@NonNull View view, @NonNull Object o) {
        return view == o;
    }

    public interface OnDoubleClickListener {
        void onDoubleClick(ArticleBean data);
    }
}
