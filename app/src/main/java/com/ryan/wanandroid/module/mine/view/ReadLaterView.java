package com.ryan.wanandroid.module.mine.view;

import com.ryan.droidlab.core.base.BaseView;
import com.ryan.wanandroid.db.model.ReadLaterModel;

import java.util.List;

/**
 * @author CuiZhen
 * @date 2019/5/23
 * GitHub: https://github.com/goweii
 */
public interface ReadLaterView extends BaseView {
    void getReadLaterListSuccess(List<ReadLaterModel> list);

    void getReadLaterListFailed();

    void removeReadLaterSuccess(String link);

    void removeReadLaterFailed();

    void removeAllReadLaterSuccess();

    void removeAllReadLaterFailed();
}
