package com.ryan.wanandroid.module.mine.presenter;

import com.ryan.droidlab.core.base.BasePresenter;
import com.ryan.droidlab.ui.toast.ToastMaker;
import com.ryan.wanandroid.event.CollectionEvent;
import com.ryan.wanandroid.http.RequestListener;
import com.ryan.wanandroid.module.main.model.CollectionLinkBean;
import com.ryan.wanandroid.module.main.model.MainRequest;
import com.ryan.wanandroid.module.mine.model.MineRequest;
import com.ryan.wanandroid.module.mine.view.CollectionLinkView;

import java.util.List;

import per.goweii.rxhttp.request.base.BaseBean;
import per.goweii.rxhttp.request.exception.ExceptionHandle;

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
public class CollectionLinkPresenter extends BasePresenter<CollectionLinkView> {

    public void getCollectLinkListCache() {
        MineRequest.getCollectLinkListCache(new RequestListener<List<CollectionLinkBean>>() {
            @Override
            public void onStart() {
            }

            @Override
            public void onSuccess(int code, List<CollectionLinkBean> data) {
                if (isAttach()) {
                    getBaseView().getCollectLinkListSuccess(code, data);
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

    public void getCollectLinkList(boolean refresh) {
        MineRequest.getCollectLinkList(getRxLife(), refresh, new RequestListener<List<CollectionLinkBean>>() {
            @Override
            public void onStart() {
            }

            @Override
            public void onSuccess(int code, List<CollectionLinkBean> data) {
                if (isAttach()) {
                    getBaseView().getCollectLinkListSuccess(code, data);
                }
            }

            @Override
            public void onFailed(int code, String msg) {
                if (isAttach()) {
                    getBaseView().getCollectLinkListFailed(code, msg);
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

    public void updateCollectLinkList() {
        MineRequest.updateCollectLinkList(getRxLife());
    }

    public void uncollectLink(CollectionLinkBean item) {
        addToRxLife(MainRequest.uncollectLink(item.getId(), new RequestListener<BaseBean>() {
            @Override
            public void onStart() {
            }

            @Override
            public void onSuccess(int code, BaseBean data) {
                CollectionEvent.postUncollectWithCollectId(item.getId());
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

    public void updateCollectLink(CollectionLinkBean item) {
        addToRxLife(MineRequest.updateCollectLink(item.getId(), item.getName(), item.getLink(), new RequestListener<CollectionLinkBean>() {
            @Override
            public void onStart() {
            }

            @Override
            public void onSuccess(int code, CollectionLinkBean data) {
                if (isAttach()) {
                    getBaseView().updateCollectLinkSuccess(code, data);
                }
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

}
