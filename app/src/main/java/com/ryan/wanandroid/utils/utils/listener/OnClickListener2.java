package com.ryan.wanandroid.utils.utils.listener;

import android.view.View;

import com.ryan.wanandroid.utils.utils.ClickHelper;


/**
 * @author Cuizhen
 * @date 2018/5/7-下午4:40
 */
public abstract class OnClickListener2 implements View.OnClickListener {

    @Override
    public final void onClick(final View v) {
        ClickHelper.onlyFirstSameView(v, this::onClick2);
    }

    public abstract void onClick2(View v);
}
