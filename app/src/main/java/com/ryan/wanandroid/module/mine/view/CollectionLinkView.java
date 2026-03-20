package com.ryan.wanandroid.module.mine.view;

import com.ryan.droidlab.core.base.BaseView;
import com.ryan.wanandroid.module.main.model.CollectionLinkBean;

import java.util.List;

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
public interface CollectionLinkView extends BaseView {
    void getCollectLinkListSuccess(int code, List<CollectionLinkBean> data);

    void getCollectLinkListFailed(int code, String msg);

    void updateCollectLinkSuccess(int code, CollectionLinkBean data);
}
