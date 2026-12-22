package per.goweii.wanandroid.feature.mine.activity;

import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.chad.library.adapter.base.BaseQuickAdapter;
import com.kennyc.view.MultiStateView;

import per.goweii.actionbarex.common.ActionBarSuper;
import per.goweii.core.base.BaseActivity;
import per.goweii.core.ui.toast.ToastMaker;
import per.goweii.core.util.AnimatorUtils;
import per.goweii.core.util.listener.OnClickListener2;
import per.goweii.core.util.listener.SimpleListener;
import per.goweii.wanandroid.R;
import per.goweii.wanandroid.databinding.ActivityCoinBinding;
import per.goweii.wanandroid.feature.main.dialog.WebDialog;
import per.goweii.wanandroid.feature.mine.adapter.CoinRecordAdapter;
import per.goweii.wanandroid.feature.mine.model.CoinRecordBean;
import per.goweii.wanandroid.feature.mine.presenter.CoinPresenter;
import per.goweii.wanandroid.feature.mine.view.CoinView;
import per.goweii.wanandroid.utils.MultiStateUtils;
import per.goweii.wanandroid.utils.RvConfigUtils;

/**
 * @author CuiZhen
 * @date 2019/8/31
 * GitHub: https://github.com/goweii
 */
public class CoinActivity extends BaseActivity<CoinPresenter, ActivityCoinBinding> implements CoinView {

    private static final int PAGE_START = 1;

    private int currPage = PAGE_START;
    private CoinRecordAdapter mCoinRecordAdapter = null;

    public static void start(Context context) {
        Intent intent = new Intent(context, CoinActivity.class);
        context.startActivity(intent);
    }

    @Nullable
    @Override
    protected ActivityCoinBinding initViewBinding(@NonNull LayoutInflater inflater) {
        return ActivityCoinBinding.inflate(inflater);
    }

    @Nullable
    @Override
    protected CoinPresenter initPresenter() {
        return new CoinPresenter();
    }

    @Override
    protected void initView() {
        binding.abc.getRightActionView(0).setOnClickListener(new OnClickListener2() {
            @Override
            public void onClick2(View v) {
                WebDialog.create(getContext(), "https://wanandroid.com/blog/show/2653").show();
            }
        });
        binding.abc.getRightActionView(1).setOnClickListener(new OnClickListener2() {
            @Override
            public void onClick2(View v) {
                CoinRankActivity.start(getContext());
            }
        });
        binding.tvCoin.setText("0");
        binding.rv.setLayoutManager(new LinearLayoutManager(getContext()));
        mCoinRecordAdapter = new CoinRecordAdapter();
        RvConfigUtils.init(mCoinRecordAdapter);
        mCoinRecordAdapter.setEnableLoadMore(false);
        mCoinRecordAdapter.setOnLoadMoreListener(new BaseQuickAdapter.RequestLoadMoreListener() {
            @Override
            public void onLoadMoreRequested() {
                presenter.getCoinRecordList(currPage);
            }
        }, binding.rv);
        binding.rv.setAdapter(mCoinRecordAdapter);
        MultiStateUtils.setEmptyAndErrorClick(binding.msv, new SimpleListener() {
            @Override
            public void onResult() {
                MultiStateUtils.toLoading(binding.msv);
                currPage = PAGE_START;
                presenter.getCoinRecordList(currPage);
            }
        });
    }

    @Override
    protected void loadData() {
        presenter.getCoin();
        MultiStateUtils.toLoading(binding.msv);
        currPage = PAGE_START;
        presenter.getCoinRecordList(currPage);
    }

    @Override
    public void getCoinSuccess(int code, int coin) {
        AnimatorUtils.doIntAnim(binding.tvCoin, coin, 1000);
    }

    @Override
    public void getCoinFail(int code, String msg) {
        ToastMaker.showShort(msg);
    }

    @Override
    public void getCoinRecordListSuccess(int code, CoinRecordBean data) {
        currPage = data.getCurPage() + PAGE_START;
        if (data.getCurPage() == 1) {
            mCoinRecordAdapter.setNewData(data.getDatas());
            mCoinRecordAdapter.setEnableLoadMore(true);
            if (data.getDatas() == null || data.getDatas().isEmpty()) {
                MultiStateUtils.toEmpty(binding.msv);
            } else {
                MultiStateUtils.toContent(binding.msv);
            }
        } else {
            mCoinRecordAdapter.addData(data.getDatas());
            mCoinRecordAdapter.loadMoreComplete();
        }
        if (data.isOver()) {
            mCoinRecordAdapter.loadMoreEnd();
        }
    }

    @Override
    public void getCoinRecordListFail(int code, String msg) {
        mCoinRecordAdapter.loadMoreFail();
        if (currPage == PAGE_START) {
            MultiStateUtils.toError(binding.msv);
        }
    }
}
