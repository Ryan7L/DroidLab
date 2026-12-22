package per.goweii.wanandroid.feature.mine.presenter;

import java.util.List;

import per.goweii.wanandroid.core.base.BasePresenter;
import per.goweii.wanandroid.core.util.listener.SimpleCallback;
import per.goweii.wanandroid.core.util.listener.SimpleListener;
import per.goweii.wanandroid.data.local.executor.ReadRecordExecutor;
import per.goweii.wanandroid.data.local.model.ReadRecordModel;
import per.goweii.wanandroid.feature.mine.view.ReadRecordView;

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
public class ReadRecordPresenter extends BasePresenter<ReadRecordView> {

    private ReadRecordExecutor mReadRecordExecutor = null;

    @Override
    public void attach(ReadRecordView baseView) {
        super.attach(baseView);
        mReadRecordExecutor = new ReadRecordExecutor();
    }

    @Override
    public void detach() {
        if (mReadRecordExecutor != null) mReadRecordExecutor.destroy();
        super.detach();
    }

    public void getList(int offset, int perPageCount) {
        if (mReadRecordExecutor == null) return;
        mReadRecordExecutor.getList(offset, perPageCount, new SimpleCallback<List<ReadRecordModel>>() {
            @Override
            public void onResult(List<ReadRecordModel> data) {
                if (isAttach()) {
                    getBaseView().getReadRecordListSuccess(data);
                }
            }
        }, new SimpleListener() {
            @Override
            public void onResult() {
                if (isAttach()) {
                    getBaseView().getReadRecordListFailed();
                }
            }
        });
    }

    public void remove(String link) {
        if (mReadRecordExecutor == null) return;
        mReadRecordExecutor.remove(link, new SimpleListener() {
            @Override
            public void onResult() {
                if (isAttach()) {
                    getBaseView().removeReadRecordSuccess(link);
                }
            }
        }, new SimpleListener() {
            @Override
            public void onResult() {
                if (isAttach()) {
                    getBaseView().removeReadRecordFailed();
                }
            }
        });
    }

    public void removeAll() {
        if (mReadRecordExecutor == null) return;
        mReadRecordExecutor.removeAll(new SimpleListener() {
            @Override
            public void onResult() {
                if (isAttach()) {
                    getBaseView().removeAllReadRecordSuccess();
                }
            }
        }, new SimpleListener() {
            @Override
            public void onResult() {
                if (isAttach()) {
                    getBaseView().removeAllReadRecordFailed();
                }
            }
        });
    }
}
