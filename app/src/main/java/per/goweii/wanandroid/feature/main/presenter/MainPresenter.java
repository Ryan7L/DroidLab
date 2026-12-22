package per.goweii.wanandroid.feature.main.presenter;

import java.util.List;

import per.goweii.wanandroid.core.base.BasePresenter;
import per.goweii.wanandroid.core.util.listener.SimpleCallback;
import per.goweii.wanandroid.core.util.listener.SimpleListener;
import per.goweii.rxhttp.request.exception.ExceptionHandle;
import per.goweii.wanandroid.data.local.executor.ReadLaterExecutor;
import per.goweii.wanandroid.data.local.model.ReadLaterModel;
import per.goweii.wanandroid.data.remote.RequestCallback;
import per.goweii.wanandroid.data.remote.RequestListener;
import per.goweii.wanandroid.feature.main.model.AdvertBean;
import per.goweii.wanandroid.feature.main.model.ConfigBean;
import per.goweii.wanandroid.feature.main.model.MainRequest;
import per.goweii.wanandroid.feature.main.model.UpdateBean;
import per.goweii.wanandroid.feature.main.view.MainView;
import per.goweii.wanandroid.core.theme.Skin;
import per.goweii.wanandroid.core.theme.SkinManager;
import per.goweii.wanandroid.utils.ConfigUtils;

/**
 * @author CuiZhen
 * @date 2019/5/19
 * GitHub: https://github.com/goweii
 */
public class MainPresenter extends BasePresenter<MainView> {

    private ReadLaterExecutor mReadLaterExecutor = null;

    @Override
    public void attach(MainView baseView) {
        super.attach(baseView);
        mReadLaterExecutor = new ReadLaterExecutor();
    }

    @Override
    public void detach() {
        if (mReadLaterExecutor != null) mReadLaterExecutor.destroy();
        super.detach();
    }

    public void update() {
        MainRequest.update(getRxLife(), new RequestCallback<UpdateBean>() {
            @Override
            public void onSuccess(int code, UpdateBean data) {
                if (isAttach()) {
                    getBaseView().updateSuccess(code, data);
                }
            }

            @Override
            public void onFailed(int code, String msg) {
                if (isAttach()) {
                    getBaseView().updateFailed(code, msg);
                }
            }
        });
    }

    public void betaUpdate() {
        MainRequest.betaUpdate(getRxLife(), new RequestCallback<UpdateBean>() {
            @Override
            public void onSuccess(int code, UpdateBean data) {
                if (isAttach()) {
                    getBaseView().betaUpdateSuccess(code, data);
                }
            }

            @Override
            public void onFailed(int code, String msg) {
                if (isAttach()) {
                    getBaseView().betaUpdateFailed(code, msg);
                }
            }
        });
    }

    public void getConfig() {
        MainRequest.getConfig(getRxLife(), new RequestListener<ConfigBean>() {
            @Override
            public void onStart() {
            }

            @Override
            public void onSuccess(int code, ConfigBean data) {
                if (isAttach()) {
                    getBaseView().getConfigSuccess(data);
                }
                Skin oldSkin = SkinManager.current();
                ConfigUtils.getInstance().setConfig(data);
                Skin newSkin = SkinManager.current();
                if (oldSkin != newSkin) {
                    if (isAttach()) {
                        getBaseView().onSkinChanged();
                    }
                }
            }

            @Override
            public void onFailed(int code, String msg) {
                if (isAttach()) {
                    getBaseView().getConfigFailed(code, msg);
                }
            }

            @Override
            public void onError(ExceptionHandle handle) {
            }

            @Override
            public void onFinish() {
            }
        });
    }

    public void getAdvert() {
        MainRequest.getAdvert(getRxLife(), new RequestCallback<AdvertBean>() {
            @Override
            public void onSuccess(int code, AdvertBean data) {
                if (isAttach()) {
                    getBaseView().getAdvertSuccess(code, data);
                }
            }

            @Override
            public void onFailed(int code, String msg) {
                if (isAttach()) {
                    getBaseView().getAdvertFailed(code, msg);
                }
            }
        });
    }

    public void getReadLaterArticle() {
        mReadLaterExecutor.findLately(1, new SimpleCallback<List<ReadLaterModel>>() {
            @Override
            public void onResult(List<ReadLaterModel> data) {
                if (!data.isEmpty()) {
                    if (isAttach()) {
                        getBaseView().getReadLaterArticleSuccess(data.get(0));
                    }
                } else {
                    if (isAttach()) {
                        getBaseView().getReadLaterArticleFailed();
                    }
                }
            }
        }, new SimpleListener() {
            @Override
            public void onResult() {
                if (isAttach()) {
                    getBaseView().getReadLaterArticleFailed();
                }
            }
        });
    }

}
