package per.goweii.wanandroid.feature.project.view;

import java.util.List;

import per.goweii.wanandroid.core.base.BaseView;
import per.goweii.wanandroid.feature.main.model.ChapterBean;

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
public interface ProjectView extends BaseView {
    void getProjectChaptersSuccess(int code, List<ChapterBean> data);

    void getProjectChaptersFailed(int code, String msg);
}
