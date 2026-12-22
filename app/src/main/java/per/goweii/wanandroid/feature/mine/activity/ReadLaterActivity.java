package per.goweii.wanandroid.feature.mine.activity;

import android.content.Context;
import android.content.Intent;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.chad.library.adapter.base.BaseQuickAdapter;
import com.kennyc.view.MultiStateView;
import com.scwang.smart.refresh.layout.SmartRefreshLayout;

import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;

import java.util.List;

import per.goweii.actionbarex.common.ActionBarCommon;
import per.goweii.actionbarex.common.OnActionBarChildClickListener;
import per.goweii.core.base.BaseActivity;
import per.goweii.core.utils.SmartRefreshUtils;
import per.goweii.core.ui.dialog.TipDialog;
import per.goweii.core.ui.toast.ToastMaker;
import per.goweii.core.util.CopyUtils;
import per.goweii.core.util.IntentUtils;
import per.goweii.core.util.listener.SimpleCallback;
import per.goweii.core.util.listener.SimpleListener;
import per.goweii.wanandroid.R;
import per.goweii.wanandroid.databinding.ActivityReadLaterBinding;
import per.goweii.wanandroid.data.local.model.ReadLaterModel;
import per.goweii.wanandroid.event.ReadLaterEvent;
import per.goweii.wanandroid.feature.mine.adapter.ReadLaterAdapter;
import per.goweii.wanandroid.feature.mine.presenter.ReadLaterPresenter;
import per.goweii.wanandroid.feature.mine.view.ReadLaterView;
import per.goweii.wanandroid.utils.MultiStateUtils;
import per.goweii.wanandroid.utils.RvConfigUtils;
import per.goweii.wanandroid.utils.UrlOpenUtils;

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
public class ReadLaterActivity extends BaseActivity<ReadLaterPresenter, ActivityReadLaterBinding> implements ReadLaterView {

    private SmartRefreshUtils mSmartRefreshUtils;
    private ReadLaterAdapter mAdapter;

    private int offset = 0;
    private int perPageCount = 20;

    public static void start(Context context) {
        Intent intent = new Intent(context, ReadLaterActivity.class);
        context.startActivity(intent);
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onReadLaterEvent(ReadLaterEvent event) {
        if (isDestroyed()) {
            return;
        }
        offset = 0;
        presenter.getList(0, perPageCount);
    }

    @Override
    protected boolean isRegisterEventBus() {
        return true;
    }

    @Nullable
    @Override
    protected ActivityReadLaterBinding initViewBinding(@NonNull LayoutInflater inflater) {
        return ActivityReadLaterBinding.inflate(inflater);
    }

    @Nullable
    @Override
    protected ReadLaterPresenter initPresenter() {
        return new ReadLaterPresenter();
    }

    @Override
    protected void initView() {
        binding.abc.setOnRightTextClickListener(new OnActionBarChildClickListener() {
            @Override
            public void onClick(View v) {
                TipDialog.with(getContext())
                        .message(R.string.are_you_sure_you_want_to_delete_them_all)
                        .onYes(new SimpleCallback<Void>() {
                            @Override
                            public void onResult(Void data) {
                                presenter.removeAll();
                            }
                        })
                        .show();
            }
        });
        mSmartRefreshUtils = SmartRefreshUtils.with(binding.srl);
        mSmartRefreshUtils.pureScrollMode();
        mSmartRefreshUtils.setRefreshListener(new SmartRefreshUtils.RefreshListener() {
            @Override
            public void onRefresh() {
                offset = 0;
                getPageList();
            }
        });
        binding.rv.setLayoutManager(new LinearLayoutManager(getContext()));
        mAdapter = new ReadLaterAdapter();
        RvConfigUtils.init(mAdapter);
        mAdapter.setEnableLoadMore(false);
        mAdapter.setOnLoadMoreListener(new BaseQuickAdapter.RequestLoadMoreListener() {
            @Override
            public void onLoadMoreRequested() {
                getPageList();
            }
        }, binding.rv);
        mAdapter.setOnItemChildClickListener(new BaseQuickAdapter.OnItemChildClickListener() {
            @Override
            public void onItemChildClick(BaseQuickAdapter adapter, View view, int position) {
                mAdapter.closeAll(null);
                ReadLaterModel item = mAdapter.getItem(position);
                if (item == null) {
                    return;
                }
                int id = view.getId();
                if (id == R.id.rl_top) {
                        UrlOpenUtils.Companion
                                .with(item.getLink())
                                .title(item.getTitle())
                                .open(getContext());
                } else if (id == R.id.tv_copy) {
                        CopyUtils.copyText(item.getLink());
                        ToastMaker.showShort(getString(R.string.copied));
                } else if (id == R.id.tv_open) {
                        if (TextUtils.isEmpty(item.getLink())) {
                            ToastMaker.showShort(getString(R.string.the_link_is_empty));
                            return;
                        }
                        if (getContext() != null) {
                            IntentUtils.openBrowser(getContext(), item.getLink());
                        }
                } else if (id == R.id.tv_delete) {
                        ReadLaterModel model = mAdapter.getItem(position);
                        if (model != null) {
                            presenter.remove(model.getLink());
                        }
                }
            }
        });
        binding.rv.setAdapter(mAdapter);
        MultiStateUtils.setEmptyAndErrorClick(binding.msv, new SimpleListener() {
            @Override
            public void onResult() {
                MultiStateUtils.toLoading(binding.msv);
                offset = 0;
                getPageList();
            }
        });
    }

    @Override
    protected void loadData() {
        MultiStateUtils.toLoading(binding.msv);
        offset = 0;
        getPageList();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
    }

    public void getPageList() {
        presenter.getList(offset, perPageCount);
    }

    @Override
    public void getReadLaterListSuccess(List<ReadLaterModel> list) {
        mSmartRefreshUtils.success();
        if (offset == 0) {
            mAdapter.setNewData(list);
            if (list.isEmpty()) {
                MultiStateUtils.toEmpty(binding.msv, true);
            } else {
                MultiStateUtils.toContent(binding.msv);
            }
        } else {
            mAdapter.addData(list);
            mAdapter.loadMoreComplete();
        }
        offset = mAdapter.getData().size();
        if (list.size() < perPageCount) {
            mAdapter.loadMoreEnd();
        }
    }

    @Override
    public void getReadLaterListFailed() {
        mSmartRefreshUtils.fail();
        if (offset == 0) {
            MultiStateUtils.toError(binding.msv);
        } else {
            mAdapter.loadMoreFail();
        }
    }

    @Override
    public void removeReadLaterSuccess(String link) {
        List<ReadLaterModel> list = mAdapter.getData();
        for (int i = 0; i < list.size(); i++) {
            ReadLaterModel model = list.get(i);
            if (TextUtils.equals(model.getLink(), link)) {
                mAdapter.remove(i);
                break;
            }
        }
        offset = mAdapter.getData().size();
        if (mAdapter.getData().isEmpty()) {
            MultiStateUtils.toEmpty(binding.msv, true);
        }
    }

    @Override
    public void removeReadLaterFailed() {
        ToastMaker.showShort(getString(R.string.deletion_failed));
    }

    @Override
    public void removeAllReadLaterSuccess() {
        mAdapter.setNewData(null);
        offset = mAdapter.getData().size();
        MultiStateUtils.toEmpty(binding.msv, true);
    }

    @Override
    public void removeAllReadLaterFailed() {
        ToastMaker.showShort(getString(R.string.deletion_failed));
    }
}
