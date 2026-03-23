package com.ryan.wanandroid.module.mine.view;

import com.ryan.droidlab.core.base.BaseView;
import com.ryan.wanandroid.module.main.model.ArticleListBean;

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
public interface CollectionArticleView extends BaseView {
    void getCollectArticleListSuccess(int code, ArticleListBean data);

    void getCollectArticleListFailed(int code, String msg);
}
