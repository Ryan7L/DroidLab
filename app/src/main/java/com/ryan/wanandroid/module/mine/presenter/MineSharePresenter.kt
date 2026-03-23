package com.ryan.wanandroid.module.mine.presenter;

import com.ryan.droidlab.core.base.BasePresenter;
import com.ryan.droidlab.ui.toast.ToastMaker;
import com.ryan.wanandroid.event.ArticleDeleteEvent;
import com.ryan.wanandroid.event.CollectionEvent;
import com.ryan.wanandroid.http.RequestListener;
import com.ryan.wanandroid.module.main.model.ArticleBean;
import com.ryan.wanandroid.module.main.model.MainRequest;
import com.ryan.wanandroid.module.main.model.UserPageBean;
import com.ryan.wanandroid.module.mine.model.MineRequest;
import com.ryan.wanandroid.module.mine.view.MineShareView;
import com.ryan.wanandroid.widget.CollectView;

import per.goweii.rxhttp.request.base.BaseBean;
import per.goweii.rxhttp.request.exception.ExceptionHandle;

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
public class MineSharePresenter extends BasePresenter<MineShareView> {

    public void getMineShareArticleList(int page, boolean refresh) {
        MineRequest.getMineShareArticleList(getRxLife(), refresh, page, new RequestListener<UserPageBean>() {
            @Override
            public void onStart() {
            }

            @Override
            public void onSuccess(int code, UserPageBean data) {
                if (isAttach()) {
                    getBaseView().getMineShareArticleListSuccess(code, data.getShareArticles());
                }
            }

            @Override
            public void onFailed(int code, String msg) {
                if (isAttach()) {
                    getBaseView().getMineShareArticleListFailed(code, msg);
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

    public void deleteMineShareArticle(ArticleBean item) {
        addToRxLife(MineRequest.deleteMineShareArticle(item.getId(), new RequestListener<BaseBean>() {
            @Override
            public void onStart() {
            }

            @Override
            public void onSuccess(int code, BaseBean data) {
                ArticleDeleteEvent.postWithArticleId(item.getId());
            }

            @Override
            public void onFailed(int code, String msg) {
                ToastMaker.showShort(msg);
            }

            @Override
            public void onError(ExceptionHandle handle) {
            }

            @Override
            public void onFinish() {
            }
        }));
    }

    public void collect(ArticleBean item, final CollectView v) {
        addToRxLife(MainRequest.collectArticle(item.getId(), new RequestListener<BaseBean>() {
            @Override
            public void onStart() {
            }

            @Override
            public void onSuccess(int code, BaseBean data) {
                item.setCollect(true);
                if (!v.isChecked()) {
                    v.toggle();
                }
                CollectionEvent.postCollectWithArticleId(item.getId());
            }

            @Override
            public void onFailed(int code, String msg) {
                if (v.isChecked()) {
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

    public void uncollect(ArticleBean item, final CollectView v) {
        addToRxLife(MainRequest.uncollectArticle(item.getId(), new RequestListener<BaseBean>() {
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
