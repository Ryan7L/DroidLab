package com.ryan.wanandroid.module.home.fragment;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.chad.library.adapter.base.BaseQuickAdapter;
import com.chad.library.adapter.base.BaseViewHolder;
import com.kennyc.view.MultiStateView;
import com.scwang.smart.refresh.layout.SmartRefreshLayout;

import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;

import butterknife.BindView;
import com.ryan.droidlab.core.base.BaseFragment;
import com.ryan.droidlab.core.utils.SmartRefreshUtils;
import com.ryan.droidlab.ui.toast.ToastMaker;
import com.ryan.droidlab.utils.listener.SimpleListener;
import com.ryan.wanandroid.R;
import com.ryan.wanandroid.databinding.FragmentSearchResultBinding;
import com.ryan.wanandroid.event.CollectionEvent;
import com.ryan.wanandroid.module.home.presenter.SearchResultPresenter;
import com.ryan.wanandroid.module.home.view.SearchResultView;
import com.ryan.wanandroid.module.main.adapter.ArticleAdapter;
import com.ryan.wanandroid.module.main.model.ArticleBean;
import com.ryan.wanandroid.module.main.model.ArticleListBean;
import com.ryan.wanandroid.utils.MultiStateUtils;
import com.ryan.wanandroid.utils.UrlOpenUtils;
import com.ryan.wanandroid.widget.CollectView;

/**
 * @author CuiZhen
 * @date 2019/5/11
 * GitHub: https://github.com/goweii
 */
public class SearchResultFragment extends BaseFragment<SearchResultPresenter, FragmentSearchResultBinding> implements SearchResultView {

    private static final int PAGE_START = 0;

//    @BindView(R.id.msv)
//    MultiStateView msv;
//    @BindView(R.id.srl)
//    SmartRefreshLayout srl;
//    @BindView(R.id.rv)
//    RecyclerView rv;

    private int currPage = PAGE_START;
    private SmartRefreshUtils mSmartRefreshUtils;
    private ArticleAdapter mAdapter;

    private String mKey;

    public static SearchResultFragment create() {
        return new SearchResultFragment();
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onCollectionEvent(CollectionEvent event) {
        if (isDetached()) {
            return;
        }
        if (event.getArticleId() == -1) {
            return;
        }
        mAdapter.notifyCollectionEvent(event);
    }

    @Override
    protected boolean isRegisterEventBus() {
        return true;
    }

    @Nullable
    @Override
    protected FragmentSearchResultBinding initViewBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentSearchResultBinding.inflate(inflater, container, false);
    }

    @Nullable
    @Override
    protected SearchResultPresenter initPresenter() {
        return new SearchResultPresenter();
    }

    @Override
    protected void initView() {
        mSmartRefreshUtils = SmartRefreshUtils.with(binding.srl);
        mSmartRefreshUtils.pureScrollMode();
        mSmartRefreshUtils.setRefreshListener(new SmartRefreshUtils.RefreshListener() {
            @Override
            public void onRefresh() {
                currPage = PAGE_START;
                presenter.search(currPage, mKey);
            }
        });
        binding.rv.setLayoutManager(new LinearLayoutManager(getContext()));
        mAdapter = new ArticleAdapter();
        mAdapter.setEnableLoadMore(false);
        mAdapter.setOnLoadMoreListener(new BaseQuickAdapter.RequestLoadMoreListener() {
            @Override
            public void onLoadMoreRequested() {
                presenter.search(currPage, mKey);
            }
        }, binding.rv);
        mAdapter.setOnItemClickListener(new BaseQuickAdapter.OnItemClickListener() {
            @Override
            public void onItemClick(BaseQuickAdapter adapter, View view, int position) {
                ArticleBean item = mAdapter.getArticleItem(position);
                if (item != null) {
                    UrlOpenUtils.Companion.with(item).open(getContext());
                }
            }
        });
        mAdapter.setOnItemChildViewClickListener(new ArticleAdapter.OnItemChildViewClickListener() {
            @Override
            public void onCollectClick(BaseViewHolder helper, CollectView v, int position) {
                ArticleBean item = mAdapter.getArticleItem(position);
                if (item != null) {
                    if (v.isChecked()) {
                        presenter.collect(item, v);
                    } else {
                        presenter.uncollect(item, v);
                    }
                }
            }
        });
        binding. rv.setAdapter(mAdapter);
        MultiStateUtils.setEmptyAndErrorClick(binding.msv, new SimpleListener() {
            @Override
            public void onResult() {
                search(mKey);
            }
        });
    }

    @Override
    protected void loadData() {
        MultiStateUtils.toLoading(binding.msv);
    }

    public void clear() {
        if (!isAdded()) return;
        mKey = null;
        currPage = PAGE_START;
        MultiStateUtils.toLoading(binding.msv);
        if (mAdapter != null) {
            mAdapter.setNewData(null, false);
        }
    }

    public void search(String key) {
        if (!isAdded()) return;
        mKey = key;
        currPage = PAGE_START;
        if (!MultiStateUtils.isContent(binding.msv)) {
            MultiStateUtils.toLoading(binding.msv);
        }
        presenter.search(currPage, key);
    }

    @Override
    public void searchSuccess(int code, ArticleListBean data) {
        currPage = data.getCurPage() + PAGE_START;
        if (data.getCurPage() == 1) {
            mAdapter.setArticleData(data.getDatas());
            mAdapter.setEnableLoadMore(true);
            if (data.getDatas() == null || data.getDatas().isEmpty()) {
                MultiStateUtils.toEmpty(binding.msv, true);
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
        mSmartRefreshUtils.success();
    }

    @Override
    public void searchFailed(int code, String msg) {
        ToastMaker.showShort(msg);
        mSmartRefreshUtils.fail();
        mAdapter.loadMoreFail();
        if (currPage == PAGE_START) {
            MultiStateUtils.toError(binding.msv);
        }
    }
}
