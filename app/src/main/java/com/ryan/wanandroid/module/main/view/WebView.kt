package com.ryan.wanandroid.module.main.view;

import com.ryan.droidlab.core.base.BaseView;
import com.ryan.wanandroid.db.model.ReadLaterModel;
import com.ryan.wanandroid.module.main.model.CollectArticleEntity;

/**
 * @author CuiZhen
 * @date 2019/5/20
 * GitHub: https://github.com/goweii
 */
public interface WebView extends BaseView {
    void collectSuccess(CollectArticleEntity entity);

    void collectFailed(String msg);

    void uncollectSuccess(CollectArticleEntity entity);

    void uncollectFailed(String msg);

    void isAddedReadLaterSuccess(ReadLaterModel data);
}
