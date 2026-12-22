package per.goweii.wanandroid.feature.navigation.fragment;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.kennyc.view.MultiStateView;

import java.util.List;

import per.goweii.core.base.BaseFragment;
import per.goweii.core.ui.toast.ToastMaker;
import per.goweii.core.util.listener.SimpleListener;
import per.goweii.wanandroid.R;
import per.goweii.wanandroid.databinding.FragmentKnowledgeNavigationChildBinding;
import per.goweii.wanandroid.feature.main.model.ArticleBean;
import per.goweii.wanandroid.feature.navigation.adapter.NaviAdapter;
import per.goweii.wanandroid.feature.navigation.model.NaviBean;
import per.goweii.wanandroid.feature.navigation.presenter.NaviPresenter;
import per.goweii.wanandroid.feature.navigation.view.NaviView;
import per.goweii.wanandroid.utils.MultiStateUtils;
import per.goweii.wanandroid.utils.RvScrollTopUtils;
import per.goweii.wanandroid.utils.UrlOpenUtils;

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
public class NaviFragment extends BaseFragment<NaviPresenter, FragmentKnowledgeNavigationChildBinding> implements RvScrollTopUtils.ScrollTop, NaviView {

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
        binding.rv.setLayoutManager(new LinearLayoutManager(getContext()));
        mAdapter = new NaviAdapter();
        mAdapter.setEnableLoadMore(false);
        mAdapter.setOnItemClickListener(new NaviAdapter.OnItemClickListener() {
            @Override
            public void onClick(ArticleBean bean, int pos) {
                UrlOpenUtils.Companion.with(bean).open(getContext());
            }
        });
        binding.rv.setAdapter(mAdapter);
        MultiStateUtils.setEmptyAndErrorClick(binding.msv, new SimpleListener() {
            @Override
            public void onResult() {
                MultiStateUtils.toLoading(binding.msv);
                presenter.getKnowledgeList();
            }
        });
    }

    @Override
    protected void loadData() {
        MultiStateUtils.toLoading(binding.msv);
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
            RvScrollTopUtils.smoothScrollTop(binding.rv);
        }
    }

    @Override
    public void getNaviListSuccess(int code, List<NaviBean> data) {
        mAdapter.setNewData(data);
        if (data == null || data.isEmpty()) {
            MultiStateUtils.toEmpty(binding.msv);
        } else {
            MultiStateUtils.toContent(binding.msv);
        }
    }

    @Override
    public void getNaviListFail(int code, String msg) {
        ToastMaker.showShort(msg);
        MultiStateUtils.toError(binding.msv);
    }
}
