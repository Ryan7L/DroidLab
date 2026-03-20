package com.ryan.wanandroid.module.main.presenter;

import com.ryan.droidlab.core.base.BasePresenter;
import com.ryan.wanandroid.event.ArticleShareEvent;
import com.ryan.wanandroid.http.RequestListener;
import com.ryan.wanandroid.module.main.model.MainRequest;
import com.ryan.wanandroid.module.main.view.ShareArticleView;

import per.goweii.rxhttp.request.base.BaseBean;
import per.goweii.rxhttp.request.exception.ExceptionHandle;

/**
 * @author CuiZhen
 * @date 2019/10/12
 * GitHub: https://github.com/goweii
 */
public class ShareArticlePresenter extends BasePresenter<ShareArticleView> {

    public void shareArticle(String title, String link) {
        addToRxLife(MainRequest.shareArticle(title, link, new RequestListener<BaseBean>() {
            @Override
            public void onStart() {
                showLoadingDialog();
            }

            @Override
            public void onSuccess(int code, BaseBean data) {
                new ArticleShareEvent().post();
                if (isAttach()) {
                    getBaseView().shareArticleSuccess(code, data);
                }
            }

            @Override
            public void onFailed(int code, String msg) {
                if (isAttach()) {
                    getBaseView().shareArticleFailed(code, msg);
                }
            }

            @Override
            public void onError(ExceptionHandle handle) {
            }

            @Override
            public void onFinish() {
                dismissLoadingDialog();
            }
        }));
    }
}
