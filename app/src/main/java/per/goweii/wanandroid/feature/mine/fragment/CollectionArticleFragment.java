package per.goweii.wanandroid.feature.mine.fragment;

import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.chad.library.adapter.base.BaseQuickAdapter;
import com.chad.library.adapter.base.BaseViewHolder;
import com.kennyc.view.MultiStateView;
import com.scwang.smart.refresh.layout.SmartRefreshLayout;

import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;

import per.goweii.core.base.BaseFragment;
import per.goweii.core.utils.SmartRefreshUtils;
import per.goweii.core.ui.toast.ToastMaker;
import per.goweii.core.util.listener.SimpleListener;
import per.goweii.wanandroid.R;
import per.goweii.wanandroid.databinding.FragmentCollectionArticleBinding;
import per.goweii.wanandroid.event.CollectionEvent;
import per.goweii.wanandroid.feature.main.adapter.ArticleAdapter;
import per.goweii.wanandroid.feature.main.model.ArticleBean;
import per.goweii.wanandroid.feature.main.model.ArticleListBean;
import per.goweii.wanandroid.feature.mine.presenter.CollectionArticlePresenter;
import per.goweii.wanandroid.feature.mine.view.CollectionArticleView;
import per.goweii.wanandroid.utils.MultiStateUtils;
import per.goweii.wanandroid.utils.RvScrollTopUtils;
import per.goweii.wanandroid.utils.UrlOpenUtils;
import per.goweii.wanandroid.widget.CollectView;

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
public class CollectionArticleFragment extends BaseFragment<CollectionArticlePresenter, FragmentCollectionArticleBinding> implements RvScrollTopUtils.ScrollTop, CollectionArticleView {

    public static final int PAGE_START = 0;

    private SmartRefreshUtils mSmartRefreshUtils;
    private ArticleAdapter mAdapter;

    private int currPage = PAGE_START;

    public static CollectionArticleFragment create() {
        return new CollectionArticleFragment();
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onCollectionEvent(CollectionEvent event) {
        if (isDetached()) {
            return;
        }
        if (event.isCollect()) {
            currPage = PAGE_START;
            presenter.getCollectArticleList(currPage, true);
        } else {
            presenter.updateCollectArticleList(PAGE_START);
            if (event.getArticleId() != -1 || event.getCollectId() != -1) {
                mAdapter.forEach(new ArticleAdapter.ArticleForEach() {
                    @Override
                    public boolean forEach(int dataPos, int adapterPos, ArticleBean bean) {
                        if (event.getArticleId() != -1) {
                            if (bean.getOriginId() == event.getArticleId()) {
                                mAdapter.remove(adapterPos);
                                return true;
                            }
                        } else if (event.getCollectId() != -1) {
                            if (bean.getId() == event.getCollectId()) {
                                mAdapter.remove(adapterPos);
                                return true;
                            }
                        }
                        return false;
                    }
                });
            }
        }
    }

    @Override
    protected boolean isRegisterEventBus() {
        return true;
    }

    @Nullable
    @Override
    protected FragmentCollectionArticleBinding initViewBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentCollectionArticleBinding.inflate(inflater, container, false);
    }

    @Nullable
    @Override
    protected CollectionArticlePresenter initPresenter() {
        return new CollectionArticlePresenter();
    }

    @Override
    protected void initView() {
        mSmartRefreshUtils = SmartRefreshUtils.with(binding.srl);
        mSmartRefreshUtils.pureScrollMode();
        mSmartRefreshUtils.setRefreshListener(new SmartRefreshUtils.RefreshListener() {
            @Override
            public void onRefresh() {
                currPage = PAGE_START;
                presenter.getCollectArticleList(currPage, true);
            }
        });
        binding.rv.setLayoutManager(new LinearLayoutManager(getContext()));
        mAdapter = new ArticleAdapter();
        mAdapter.setEnableLoadMore(false);
        mAdapter.setOnLoadMoreListener(new BaseQuickAdapter.RequestLoadMoreListener() {
            @Override
            public void onLoadMoreRequested() {
                presenter.getCollectArticleList(currPage, true);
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
                    presenter.uncollectArticle(item, v);
                }
            }
        });
        binding.rv.setAdapter(mAdapter);
        MultiStateUtils.setEmptyAndErrorClick(binding.msv, new SimpleListener() {
            @Override
            public void onResult() {
                MultiStateUtils.toLoading(binding.msv);
                currPage = PAGE_START;
                presenter.getCollectArticleList(currPage, true);
            }
        });
    }

    @Override
    protected void loadData() {
        MultiStateUtils.toLoading(binding.msv);
        presenter.getCollectArticleListCache(currPage);
    }

    @Override
    public void onVisible(boolean isFirstVisible) {
        super.onVisible(isFirstVisible);
        if (isFirstVisible) {
            currPage = PAGE_START;
            presenter.getCollectArticleList(currPage, true);
        }
    }

    @Override
    public void getCollectArticleListSuccess(int code, ArticleListBean data) {
        if (data.getDatas() != null) {
            for (ArticleBean articleBean : data.getDatas()) {
                articleBean.setCollect(true);
            }
        }
        currPage = data.getCurPage() + PAGE_START;
        if (data.getCurPage() == 1) {
            mAdapter.setArticleData(data.getDatas());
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
        mSmartRefreshUtils.success();
    }

    @Override
    public void getCollectArticleListFailed(int code, String msg) {
        ToastMaker.showShort(msg);
        mSmartRefreshUtils.fail();
        mAdapter.loadMoreFail();
        if (currPage == PAGE_START) {
            MultiStateUtils.toError(binding.msv);
        }
    }

    @Override
    public void scrollTop() {
        if (isAdded() && !isDetached()) {
            RvScrollTopUtils.smoothScrollTop(binding.rv);
        }
    }
}
