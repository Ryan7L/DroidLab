package com.ryan.wanandroid.module.navigation.fragment;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.kennyc.view.MultiStateView;

import java.util.List;

import butterknife.BindView;
import com.ryan.droidlab.core.base.BaseFragment;
import com.ryan.droidlab.ui.toast.ToastMaker;
import com.ryan.droidlab.utils.listener.SimpleListener;
import com.ryan.wanandroid.R;
import com.ryan.wanandroid.databinding.FragmentKnowledgeNavigationChildBinding;
import com.ryan.wanandroid.module.main.model.ArticleBean;
import com.ryan.wanandroid.module.navigation.adapter.NaviAdapter;
import com.ryan.wanandroid.module.navigation.model.NaviBean;
import com.ryan.wanandroid.module.navigation.presenter.NaviPresenter;
import com.ryan.wanandroid.module.navigation.view.NaviView;
import com.ryan.wanandroid.utils.MultiStateUtils;
import com.ryan.wanandroid.utils.RvScrollTopUtils;
import com.ryan.wanandroid.utils.UrlOpenUtils;

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
public class NaviFragment extends BaseFragment<NaviPresenter, FragmentKnowledgeNavigationChildBinding> implements RvScrollTopUtils.ScrollTop, NaviView {

    @BindView(R.id.msv)
    MultiStateView msv;
    @BindView(R.id.rv)
    RecyclerView rv;

    private NaviAdapter mAdapter;

    public static NaviFragment create() {
        return new NaviFragment();
    }

    @Nullable
    @Override
    protected FragmentKnowledgeNavigationChildBinding initViewBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentKnowledgeNavigationChildBinding.inflate(inflater, container, false);
    }

    @Nullable
    @Override
    protected NaviPresenter initPresenter() {
        return new NaviPresenter();
    }

    @Override
    protected void initView() {
        rv.setLayoutManager(new LinearLayoutManager(getContext()));
        mAdapter = new NaviAdapter();
        mAdapter.setEnableLoadMore(false);
        mAdapter.setOnItemClickListener(new NaviAdapter.OnItemClickListener() {
            @Override
            public void onClick(ArticleBean bean, int pos) {
                UrlOpenUtils.Companion.with(bean).open(getContext());
            }
        });
        rv.setAdapter(mAdapter);
        MultiStateUtils.setEmptyAndErrorClick(msv, new SimpleListener() {
            @Override
            public void onResult() {
                MultiStateUtils.toLoading(msv);
                presenter.getKnowledgeList();
            }
        });
    }

    @Override
    protected void loadData() {
        MultiStateUtils.toLoading(msv);
        presenter.getKnowledgeListCache();
    }

    @Override
    public void onVisible(boolean isFirstVisible) {
        super.onVisible(isFirstVisible);
        if (isFirstVisible) {
            presenter.getKnowledgeList();
        }
    }

    @Override
    public void scrollTop() {
        if (isAdded() && !isDetached()) {
            RvScrollTopUtils.smoothScrollTop(rv);
        }
    }

    @Override
    public void getNaviListSuccess(int code, List<NaviBean> data) {
        mAdapter.setNewData(data);
        if (data == null || data.isEmpty()) {
            MultiStateUtils.toEmpty(msv);
        } else {
            MultiStateUtils.toContent(msv);
        }
    }

    @Override
    public void getNaviListFail(int code, String msg) {
        ToastMaker.showShort(msg);
        MultiStateUtils.toError(msv);
    }
}
