package per.goweii.wanandroid.feature.main.fragment;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.viewpager.widget.ViewPager;

import per.goweii.actionbarex.ActionBarEx;
import per.goweii.core.adapter.FixedFragmentPagerAdapter;
import per.goweii.core.base.BaseFragment;
import per.goweii.core.base.BasePresenter;
import per.goweii.core.mvp.MvpPresenter;
import per.goweii.core.util.listener.SimpleCallback;
import per.goweii.wanandroid.R;
import per.goweii.wanandroid.common.Config;
import per.goweii.wanandroid.databinding.FragmentKnowledgeNavigationBinding;
import per.goweii.wanandroid.feature.knowledge.fragment.KnowledgeFragment;
import per.goweii.wanandroid.feature.navigation.fragment.NaviFragment;
import per.goweii.wanandroid.utils.MagicIndicatorUtils;
import per.goweii.wanandroid.utils.RvScrollTopUtils;

/**
 * @author CuiZhen
 * @date 2019/5/19
 * GitHub: https://github.com/goweii
 */
public class KnowledgeNavigationFragment extends BaseFragment<BasePresenter, FragmentKnowledgeNavigationBinding> implements RvScrollTopUtils.ScrollTop {

    private FixedFragmentPagerAdapter mAdapter;
    private long lastClickTime = 0L;
    private int lastClickPos = 0;

    public static KnowledgeNavigationFragment create() {
        return new KnowledgeNavigationFragment();
    }

    @Nullable
    @Override
    protected FragmentKnowledgeNavigationBinding initViewBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentKnowledgeNavigationBinding.inflate(inflater, container, false);
    }

    @Nullable
    @Override
    protected BasePresenter initPresenter() {
        return null;
    }

    @Override
    protected void initView() {
        mAdapter = new FixedFragmentPagerAdapter(getChildFragmentManager());
        mAdapter.setTitles(getString(R.string.navigation), getString(R.string.architecture));
        mAdapter.setFragmentList(NaviFragment.create(), KnowledgeFragment.create());
        binding.vp.setAdapter(mAdapter);
        MagicIndicatorUtils.commonNavigator(binding.ab.getView(R.id.mi), binding.vp, mAdapter, new SimpleCallback<Integer>() {
            @Override
            public void onResult(Integer data) {
                notifyScrollTop(data);
            }
        });
    }

    @Override
    protected void loadData() {
    }

    @Override
    public void onVisible(boolean isFirstVisible) {
        super.onVisible(isFirstVisible);
    }

    @Override
    public void scrollTop() {
        if (isAdded() && !isDetached()) {
            Fragment fragment = mAdapter.getItem(binding.vp.getCurrentItem());
            if (fragment instanceof RvScrollTopUtils.ScrollTop) {
                RvScrollTopUtils.ScrollTop scrollTop = (RvScrollTopUtils.ScrollTop) fragment;
                scrollTop.scrollTop();
            }
        }
    }

    private void notifyScrollTop(int pos) {
        long currClickTime = System.currentTimeMillis();
        if (lastClickPos == pos && currClickTime - lastClickTime <= Config.SCROLL_TOP_DOUBLE_CLICK_DELAY) {
            Fragment fragment = mAdapter.getItem(binding.vp.getCurrentItem());
            if (fragment instanceof RvScrollTopUtils.ScrollTop) {
                RvScrollTopUtils.ScrollTop scrollTop = (RvScrollTopUtils.ScrollTop) fragment;
                scrollTop.scrollTop();
            }
        }
        lastClickPos = pos;
        lastClickTime = currClickTime;
    }
}
