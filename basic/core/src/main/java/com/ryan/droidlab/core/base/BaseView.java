package com.ryan.droidlab.core.base;

import android.content.Context;

/**
 * 描述：
 *
 * @author Cuizhen
 * @date 2019/3/29
 */
public interface BaseView  {
    Context getContext();

    void showLoadingDialog();

    void dismissLoadingDialog();

    void showLoadingBar();

    void dismissLoadingBar();

    void clearLoading();
}
