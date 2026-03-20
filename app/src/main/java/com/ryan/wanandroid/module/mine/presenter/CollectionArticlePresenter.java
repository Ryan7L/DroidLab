package com.ryan.wanandroid.module.mine.presenter;

import com.ryan.droidlab.core.base.BasePresenter;
import com.ryan.wanandroid.event.CollectionEvent;
import com.ryan.wanandroid.http.RequestListener;
import com.ryan.wanandroid.module.main.model.ArticleBean;
import com.ryan.wanandroid.module.main.model.ArticleListBean;
import com.ryan.wanandroid.module.main.model.MainRequest;
import com.ryan.wanandroid.module.mine.model.MineRequest;
import com.ryan.wanandroid.module.mine.view.CollectionArticleView;
import com.ryan.wanandroid.widget.CollectView;

import per.goweii.rxhttp.request.base.BaseBean;
import per.goweii.rxhttp.request.exception.ExceptionHandle;

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
public class CollectionArticlePresenter extends BasePresenter<CollectionArticleView> {

    public void getCollectArticleListCache(int page) {
        MineRequest.getCollectArticleListCache(page, new RequestListener<ArticleListBean>() {
            @Override
            public void onStart() {
            }

            @Override
            public void onSuccess(int code, ArticleListBean data) {
                if (isAttach()) {
                    getBaseView().getCollectArticleListSuccess(code, data);
                }
            }

            @Override
            public void onFailed(int code, String msg) {
            }

            @Override
            public void onError(ExceptionHandle handle) {
            }

            @Override
            public void onFinish() {
            }
        });
    }

    public void getCollectArticleList(int page, boolean refresh) {
        MineRequest.getCollectArticleList(getRxLife(), refresh, page, new RequestListener<ArticleListBean>() {
            @Override
            public void onStart() {
            }

            @Override
            public void onSuccess(int code, ArticleListBean data) {
                if (isAttach()) {
                    getBaseView().getCollectArticleListSuccess(code, data);
                }
            }

            @Override
            public void onFailed(int code, String msg) {
                if (isAttach()) {
                    getBaseView().getCollectArticleListFailed(code, msg);
                }
            }

            @Override
            public void onError(ExceptionHandle handle) {
            }

            @Override
            public void onFinish() {
            }
        });
    }

    public void updateCollectArticleList(int page) {
        MineRequest.updateCollectArticleList(getRxLife(), page);
    }

    public void uncollectArticle(ArticleBean item, final CollectView v) {
        addToRxLife(MainRequest.uncollectArticle(item.getId(), item.getOriginId(), new RequestListener<BaseBean>() {
            @Override
            public void onStart() {
            }

            @Override
            public void onSuccess(int code, BaseBean data) {
                if (v.isChecked()) {
                    v.toggle();
                }
                CollectionEvent.postUncollect(item.getOriginId(), item.getId());
            }

            @Override
            public void onFailed(int code, String msg) {
                if (!v.isChecked()) {
                    v.toggle();
                }
            }

            @Override
            public void onError(ExceptionHandle handle) {
            }

            @Override
            public void onFinish() {
            }
        }));
    }

}
