package per.goweii.wanandroid.feature.project.presenter;

import java.util.List;

import per.goweii.wanandroid.core.base.BasePresenter;
import per.goweii.rxhttp.request.exception.ExceptionHandle;
import per.goweii.wanandroid.data.remote.RequestListener;
import per.goweii.wanandroid.feature.main.model.ChapterBean;
import per.goweii.wanandroid.feature.project.model.ProjectRequest;
import per.goweii.wanandroid.feature.project.view.ProjectView;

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
