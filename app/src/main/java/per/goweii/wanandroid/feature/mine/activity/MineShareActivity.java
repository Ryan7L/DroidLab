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
import com.scwang.smart.refresh.layout.SmartRefreshLayout;

import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;

import per.goweii.actionbarex.common.ActionBarCommon;
import per.goweii.actionbarex.common.OnActionBarChildClickListener;
import per.goweii.core.base.BaseActivity;
import per.goweii.core.utils.SmartRefreshUtils;
import per.goweii.core.ui.toast.ToastMaker;
import per.goweii.core.util.listener.SimpleListener;
import per.goweii.wanandroid.R;
import per.goweii.wanandroid.common.Config;
import per.goweii.wanandroid.databinding.ActivityMineShareBinding;
import per.goweii.wanandroid.event.ArticleDeleteEvent;
import per.goweii.wanandroid.event.ArticleShareEvent;
import per.goweii.wanandroid.event.CollectionEvent;
import per.goweii.wanandroid.feature.main.activity.ShareArticleActivity;
import per.goweii.wanandroid.feature.main.adapter.ArticleAdapter;
import per.goweii.wanandroid.feature.main.model.ArticleBean;
import per.goweii.wanandroid.feature.main.model.ArticleListBean;
import per.goweii.wanandroid.feature.mine.adapter.MineShareArticleAdapter;
import per.goweii.wanandroid.feature.mine.presenter.MineSharePresenter;
import per.goweii.wanandroid.feature.mine.view.MineShareView;
import per.goweii.wanandroid.utils.MultiStateUtils;
import per.goweii.wanandroid.utils.RvScrollTopUtils;
import per.goweii.wanandroid.widget.CollectView;

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
public class MineShareActivity extends BaseActivity<MineSharePresenter, ActivityMineShareBinding> implements MineShareView {

    public static final int PAGE_START = 1;

    private SmartRefreshUtils mSmartRefreshUtils;
    private MineShareArticleAdapter mAdapter;

    private int currPage = PAGE_START;

    private long lastClickTime = 0L;

    public static void start(Context context) {
        Intent intent = new Intent(context, MineShareActivity.class);
        context.startActivity(intent);
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onCollectionEvent(CollectionEvent event) {
        if (isDestroyed()) {
            return;
        }
        mAdapter.notifyCollectionEvent(event);
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onArticleShareEvent(ArticleShareEvent event) {
        currPage = PAGE_START;
        presenter.getMineShareArticleList(currPage, true);
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onArticleDeleteEvent(ArticleDeleteEvent event) {
        if (event.getArticleId() <= 0) {
            currPage = PAGE_START;
            presenter.getMineShareArticleList(currPage, true);
        } else {
            mAdapter.forEach(new ArticleAdapter.ArticleForEach() {
                @Override
                public boolean forEach(int dataPos, int adapterPos, ArticleBean bean) {
                    if (event.getArticleId() == bean.getId()) {
                        mAdapter.remove(adapterPos);
                        return true;
                    }
                    return false;
                }
            });
        }
    }

    @Override
    protected boolean isRegisterEventBus() {
        return true;
    }

    @Nullable
    @Override
    protected ActivityMineShareBinding initViewBinding(@NonNull LayoutInflater inflater) {
        return ActivityMineShareBinding.inflate(inflater);
    }

    @Nullable
    @Override
    protected MineSharePresenter initPresenter() {
        return new MineSharePresenter();
    }

    @Override
    protected void initView() {
        binding.abc.setOnRightIconClickListener(new OnActionBarChildClickListener() {
            @Override
            public void onClick(View v) {
                ShareArticleActivity.start(getContext());
            }
        });
        binding.abc.getTitleTextView().setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                long currClickTime = System.currentTimeMillis();
                if (currClickTime - lastClickTime <= Config.SCROLL_TOP_DOUBLE_CLICK_DELAY) {
                    RvScrollTopUtils.smoothScrollTop(binding.rv);
                }
                lastClickTime = currClickTime;
            }
        });
        mSmartRefreshUtils = SmartRefreshUtils.with(binding.srl);
        mSmartRefreshUtils.pureScrollMode();
        mSmartRefreshUtils.setRefreshListener(new SmartRefreshUtils.RefreshListener() {
            @Override
            public void onRefresh() {
                currPage = PAGE_START;
                presenter.getMineShareArticleList(currPage, true);
            }
        });
        binding.rv.setLayoutManager(new LinearLayoutManager(getContext()));
        mAdapter = new MineShareArticleAdapter();
        mAdapter.setEnableLoadMore(false);
        mAdapter.setOnLoadMoreListener(new BaseQuickAdapter.RequestLoadMoreListener() {
            @Override
            public void onLoadMoreRequested() {
                presenter.getMineShareArticleList(currPage, true);
            }
        }, binding.rv);
        mAdapter.setOnCollectListener(new ArticleAdapter.OnCollectListener() {
            @Override
            public void collect(ArticleBean item, CollectView v) {
                presenter.collect(item, v);
            }

            @Override
            public void uncollect(ArticleBean item, CollectView v) {
                presenter.uncollect(item, v);
            }
        });
        mAdapter.setOnItemChildClickListener(new BaseQuickAdapter.OnItemChildClickListener() {
            @Override
            public void onItemChildClick(BaseQuickAdapter adapter, View view, int position) {
                mAdapter.closeAll(null);
                ArticleBean item = mAdapter.getArticleItem(position);
                if (item == null) {
                    return;
                }
                int id = view.getId();
                if (id == R.id.tv_delete) {
                        presenter.deleteMineShareArticle(item);
                }
            }
        });
        binding.rv.setAdapter(mAdapter);
        MultiStateUtils.setEmptyAndErrorClick(binding.msv, new SimpleListener() {
            @Override
            public void onResult() {
                MultiStateUtils.toLoading(binding.msv);
                currPage = PAGE_START;
                presenter.getMineShareArticleList(currPage, true);
            }
        });
    }

    @Override
    protected void loadData() {
        MultiStateUtils.toLoading(binding.msv);
        currPage = PAGE_START;
        presenter.getMineShareArticleList(currPage, false);
    }

    @Override
    public void getMineShareArticleListSuccess(int code, ArticleListBean data) {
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
    public void getMineShareArticleListFailed(int code, String msg) {
        ToastMaker.showShort(msg);
        mSmartRefreshUtils.fail();
        mAdapter.loadMoreFail();
        if (currPage == PAGE_START) {
            MultiStateUtils.toError(binding.msv);
        }
    }
}
