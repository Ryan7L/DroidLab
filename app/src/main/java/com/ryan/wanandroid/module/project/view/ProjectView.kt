package com.ryan.wanandroid.module.project.view;

import java.util.List;

import com.ryan.droidlab.core.base.BaseView;
import com.ryan.wanandroid.module.main.model.ChapterBean;

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
public interface ProjectView extends BaseView {
    void getProjectChaptersSuccess(int code, List<ChapterBean> data);

    void getProjectChaptersFailed(int code, String msg);
}
