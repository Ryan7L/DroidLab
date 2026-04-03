//package com.ryan.wanandroid.utils;
//
//import com.ryan.droidlab.utils.listener.SimpleCallback;
//import com.ryan.droidlab.utils.listener.SimpleListener;
//import com.ryan.wanandroid.db.executor.ReadLaterExecutor;
//import com.ryan.wanandroid.db.model.ReadLaterModel;
//import com.ryan.wanandroid.event.CollectionEvent;
//import com.ryan.wanandroid.http.RequestListener;
//import com.ryan.wanandroid.module.main.model.ArticleBean;
//import com.ryan.wanandroid.module.main.model.MainRequest;
//import com.ryan.wanandroid.widget.CollectView;
//
//import per.goweii.rxhttp.core.RxLife;
//import per.goweii.rxhttp.request.base.BaseBean;
//import per.goweii.rxhttp.request.exception.ExceptionHandle;
//
///**
// * @author CuiZhen
// * @date 2019/8/31
// * GitHub: https://github.com/goweii
// */
//public class WebDialogPresenter  {
//
//    private ReadLaterExecutor mReadLaterExecutor = null;
//
//    private  boolean isAttach = false;
//
//    private RxLife rxLife = null;
//    public void attach() {
//        mReadLaterExecutor = new ReadLaterExecutor();
//        rxLife = RxLife.create();
//        isAttach = true;
//    }
//
//    public void collect(ArticleBean item, final CollectView v) {
//        rxLife.add(MainRequest.collectArticle(item.getId(), new RequestListener<BaseBean>() {
//            @Override
//            public void onStart() {
//            }
//
//            @Override
//            public void onSuccess(int code, BaseBean data) {
//                CollectionEvent.postCollectWithArticleId(item.getId());
//                item.setCollect(true);
//                if (!v.isChecked()) {
//                    v.toggle();
//                }
//            }
//
//            @Override
//            public void onFailed(int code, String msg) {
//                if (v.isChecked()) {
//                    v.toggle();
//                }
//            }
//
//            @Override
//            public void onError(ExceptionHandle handle) {
//            }
//
//            @Override
//            public void onFinish() {
//            }
//        }));
//    }
//
//    public void uncollect(ArticleBean item, final CollectView v) {
//        rxLife.add(MainRequest.uncollectArticle(item.getId(), new RequestListener<BaseBean>() {
//            @Override
//            public void onStart() {
//            }
//
//            @Override
//            public void onSuccess(int code, BaseBean data) {
//                CollectionEvent.postUnCollectWithArticleId(item.getId());
//                item.setCollect(false);
//                if (v.isChecked()) {
//                    v.toggle();
//                }
//            }
//
//            @Override
//            public void onFailed(int code, String msg) {
//                if (!v.isChecked()) {
//                    v.toggle();
//                }
//            }
//
//            @Override
//            public void onError(ExceptionHandle handle) {
//            }
//
//            @Override
//            public void onFinish() {
//            }
//        }));
//    }
//
//    public void addReadLater(String articleUrl, String articleTitle, SimpleCallback<Boolean> callback) {
//        mReadLaterExecutor.add(articleUrl, articleTitle, new SimpleCallback<ReadLaterModel>() {
//            @Override
//            public void onResult(ReadLaterModel data) {
//                if (isAttach) {
//                    callback.onResult(true);
//                }
//            }
//        }, new SimpleListener() {
//            @Override
//            public void onResult() {
//                if (isAttach) {
//                    callback.onResult(false);
//                }
//            }
//        });
//    }
//
//    public void removeReadLater(String articleUrl, SimpleCallback<Boolean> callback) {
//        mReadLaterExecutor.remove(articleUrl, new SimpleListener() {
//            @Override
//            public void onResult() {
//                if (isAttach) {
//                    callback.onResult(true);
//                }
//            }
//        }, new SimpleListener() {
//            @Override
//            public void onResult() {
//                if (isAttach) {
//                    callback.onResult(false);
//                }
//            }
//        });
//    }
//
//    public void isReadLater(String articleUrl, SimpleCallback<Boolean> callback) {
//        mReadLaterExecutor.findByLink(articleUrl, data -> {
//            if (isAttach) {
//                callback.onResult(data != null && !data.isEmpty());
//            }
//        }, () -> {
//            if (isAttach) {
//                callback.onResult(false);
//            }
//        });
//    }
//    public void detach(){
//        mReadLaterExecutor.destroy();
//        mReadLaterExecutor = null;
//        rxLife.destroy();
//        rxLife = null;
//    }
//}
