package per.goweii.wanandroid.feature.mine.activity;

import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.chad.library.adapter.base.BaseQuickAdapter;
import com.kennyc.view.MultiStateView;

import per.goweii.actionbarex.common.ActionBarCommon;
import per.goweii.actionbarex.common.OnActionBarChildClickListener;
import per.goweii.core.base.BaseActivity;
import per.goweii.core.util.listener.SimpleListener;
import per.goweii.wanandroid.R;
import per.goweii.wanandroid.databinding.ActivityCoinRankBinding;
import per.goweii.wanandroid.feature.home.activity.UserPageActivity;
import per.goweii.wanandroid.feature.main.model.CoinInfoBean;
import per.goweii.wanandroid.feature.mine.adapter.CoinRankAdapter;
import per.goweii.wanandroid.feature.mine.model.CoinRankBean;
import per.goweii.wanandroid.feature.mine.presenter.CoinRankPresenter;
import per.goweii.wanandroid.feature.mine.view.CoinRankView;
import per.goweii.wanandroid.utils.MultiStateUtils;
import per.goweii.wanandroid.utils.RvConfigUtils;

/**
 * @author CuiZhen
 * @date 2019/8/31
 * GitHub: https://github.com/goweii
 */
public class CoinRankActivity extends BaseActivity<CoinRankPresenter, ActivityCoinRankBinding> implements CoinRankView {

    private static final int PAGE_START = 1;

    private int currPage = PAGE_START;
    private CoinRankAdapter mAdapter = null;

    public static void start(Context context) {
        Intent intent = new Intent(context, CoinRankActivity.class);
        context.startActivity(intent);
    }

    @Nullable
    @Override
    protected ActivityCoinRankBinding initViewBinding(@NonNull LayoutInflater inflater) {
        return ActivityCoinRankBinding.inflate(inflater);
    }

    @Nullable
    @Override
    protected CoinRankPresenter initPresenter() {
        return new CoinRankPresenter();
    }

    @Override
    protected void initView() {
        binding.abc.setOnRightIconClickListener(new OnActionBarChildClickListener() {
            @Override
            public void onClick(View v) {

            }
        });
        binding.rv.setLayoutManager(new LinearLayoutManager(getContext()));
        mAdapter = new CoinRankAdapter();
        RvConfigUtils.init(mAdapter);
        mAdapter.setEnableLoadMore(false);
        mAdapter.setOnLoadMoreListener(new BaseQuickAdapter.RequestLoadMoreListener() {
            @Override
            public void onLoadMoreRequested() {
                presenter.getCoinRankList(currPage);
            }
        }, binding.rv);
        mAdapter.setOnItemClickListener(new BaseQuickAdapter.OnItemClickListener() {
            @Override
            public void onItemClick(BaseQuickAdapter adapter, View view, int position) {
                CoinInfoBean item = mAdapter.getItem(position);
                if (item != null) {
                    UserPageActivity.start(getContext(), item.getUserId());
                }
            }
        });
        binding.rv.setAdapter(mAdapter);
        MultiStateUtils.setEmptyAndErrorClick(binding.msv, new SimpleListener() {
            @Override
            public void onResult() {
                MultiStateUtils.toLoading(binding.msv);
                currPage = PAGE_START;
                presenter.getCoinRankList(currPage);
            }
        });
    }

    @Override
    protected void loadData() {
        MultiStateUtils.toLoading(binding.msv);
        currPage = PAGE_START;
        presenter.getCoinRankList(currPage);
    }

    @Override
    public void getCoinRankListSuccess(int code, CoinRankBean data) {
        currPage = data.getCurPage() + PAGE_START;
        if (data.getCurPage() == 1) {
            mAdapter.setNewData(data.getDatas());
            mAdapter.setEnableLoadMore(true);
            if (data.getDatas() == null || data.getDatas().isEmpty()) {
                MultiStateUtils.toEmpty(binding.msv);
            } else {
                MultiStateUtils.toContent(binding.msv);
            }
        } else {
            mAdapter.addData(data.getDatas());
            mAdapter.loadMoreComplete();
        }
        if (data.isOver()) {
            mAdapter.loadMoreEnd();
        }
    }

    @Override
    public void getCoinRankListFail(int code, String msg) {
        mAdapter.loadMoreFail();
        if (currPage == PAGE_START) {
            MultiStateUtils.toError(binding.msv);
        }
    }
}
