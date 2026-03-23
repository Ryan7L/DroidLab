package com.ryan.wanandroid.module.main.view;

import com.ryan.droidlab.core.base.BaseView;
import com.ryan.wanandroid.module.main.model.ArticleListBean;

/**
 * @author CuiZhen
 * @date 2019/10/3
 * GitHub: https://github.com/goweii
 */
public interface UserArticleView extends BaseView {
    void getUserArticleListSuccess(int code, ArticleListBean data);

    void getUserArticleListFailed(int code, String msg);
}
