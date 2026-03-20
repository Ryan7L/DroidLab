package com.ryan.wanandroid.module.project.presenter;

import java.util.List;

import com.ryan.droidlab.core.base.BasePresenter;
import per.goweii.rxhttp.request.exception.ExceptionHandle;
import com.ryan.wanandroid.http.RequestListener;
import com.ryan.wanandroid.module.main.model.ChapterBean;
import com.ryan.wanandroid.module.project.model.ProjectRequest;
import com.ryan.wanandroid.module.project.view.ProjectView;

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
public class ProjectPresenter extends BasePresenter<ProjectView> {

    public void getProjectChapters() {
        ProjectRequest.getProjectChapters(getRxLife(), new RequestListener<List<ChapterBean>>() {
            @Override
            public void onStart() {
            }

            @Override
            public void onSuccess(int code, List<ChapterBean> data) {
                if (isAttach()) {
                    getBaseView().getProjectChaptersSuccess(code, data);
                }
            }

            @Override
            public void onFailed(int code, String msg) {
                if (isAttach()) {
                    getBaseView().getProjectChaptersFailed(code, msg);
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
