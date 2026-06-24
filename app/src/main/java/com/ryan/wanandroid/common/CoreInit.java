package com.ryan.wanandroid.common;

import android.app.Activity;
import android.content.Context;

import com.ryan.wanandroid.utils.utils.listener.SimpleCallback;


/**
 * 描述：
 *
 * @author Cuizhen
 * @date 2019/4/27
 */
public class CoreInit {

    private SimpleCallback<Activity> mOnGoLoginCallback = null;

    private Context context = null;

    private static class Holder {
        private static final CoreInit INSTANCE = new CoreInit();
    }

    public void setContext(Context context){
        this.context = context;
    }
    public Context getContext(){
        return  context;
    }
    private CoreInit() {
    }

    public static CoreInit getInstance() {
        return Holder.INSTANCE;
    }

    public void setOnGoLoginCallback(SimpleCallback<Activity> callback) {
        mOnGoLoginCallback = callback;
    }

    public SimpleCallback<Activity> getOnGoLoginCallback() {
        return mOnGoLoginCallback;
    }
}
