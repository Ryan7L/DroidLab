package com.ryan.wanandroid.module.knowledge.presenter;

import com.ryan.droidlab.core.base.BasePresenter;
import com.ryan.wanandroid.event.CollectionEvent;
import com.ryan.wanandroid.http.RequestCallback;
import com.ryan.wanandroid.http.RequestListener;
import com.ryan.wanandroid.module.knowledge.model.KnowledgeRequest;
import com.ryan.wanandroid.module.knowledge.view.KnowledgeArticleView;
import com.ryan.wanandroid.module.main.model.ArticleBean;
import com.ryan.wanandroid.module.main.model.ArticleListBean;
import com.ryan.wanandroid.module.main.model.MainRequest;
import com.ryan.wanandroid.widget.CollectView;

import per.goweii.rxhttp.request.base.BaseBean;
import per.goweii.rxhttp.request.exception.ExceptionHandle;

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
public class KnowledgeArticlePresenter extends BasePresenter<KnowledgeArticleView> {

    public void getKnowledgeArticleListCache(int id, int page) {
        KnowledgeRequest.getKnowledgeArticleListCache(id, page, new RequestCallback<ArticleListBean>() {
            @Override
            public void onSuccess(int code, ArticleListBean data) {
                if (isAttach()) {
                    getBaseView().getKnowledgeArticleListSuccess(code, data);
                }
            }

            @Override
            public void onFailed(int code, String msg) {
            }
        });
    }

    public void getKnowledgeArticleList(int id, int page, boolean refresh) {
        KnowledgeRequest.getKnowledgeArticleList(getRxLife(), refresh, id, page, new RequestCallback<ArticleListBean>() {
            @Override
            public void onSuccess(int code, ArticleListBean data) {
                if (isAttach()) {
                    getBaseView().getKnowledgeArticleListSuccess(code, data);
                }
            }

            @Override
            public void onFailed(int code, String msg) {
                if (isAttach()) {
                    getBaseView().getKnowledgeArticleListFail(code, msg);
                }
            }
        });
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
                item.setCollect(false);
                if (v.isChecked()) {
                    v.toggle();
                }
                CollectionEvent.postUnCollectWithArticleId(item.getId());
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
