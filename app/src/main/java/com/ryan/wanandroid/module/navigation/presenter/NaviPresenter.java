package com.ryan.wanandroid.module.navigation.presenter;

import java.util.List;

import com.ryan.droidlab.core.base.BasePresenter;
import per.goweii.rxhttp.request.exception.ExceptionHandle;
import com.ryan.wanandroid.http.RequestListener;
import com.ryan.wanandroid.module.navigation.model.NaviBean;
import com.ryan.wanandroid.module.navigation.model.NaviRequest;
import com.ryan.wanandroid.module.navigation.view.NaviView;

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
public class NaviPresenter extends BasePresenter<NaviView> {

    public void getKnowledgeListCache() {
        NaviRequest.getNaviListCache(new RequestListener<List<NaviBean>>() {
            @Override
            public void onStart() {
            }

            @Override
            public void onSuccess(int code, List<NaviBean> data) {
                if (isAttach()) {
                    getBaseView().getNaviListSuccess(code, data);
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

    public void getKnowledgeList() {
        NaviRequest.getNaviList(getRxLife(), new RequestListener<List<NaviBean>>() {
            @Override
            public void onStart() {
            }

            @Override
            public void onSuccess(int code, List<NaviBean> data) {
                if (isAttach()) {
                    getBaseView().getNaviListSuccess(code, data);
                }
            }

            @Override
            public void onFailed(int code, String msg) {
                if (isAttach()) {
                    getBaseView().getNaviListFail(code, msg);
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
}
