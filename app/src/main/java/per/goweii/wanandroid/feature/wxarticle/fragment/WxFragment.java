package per.goweii.wanandroid.feature.wxarticle.fragment;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.viewpager.widget.ViewPager;

import net.lucode.hackware.magicindicator.buildins.commonnavigator.CommonNavigator;

import java.util.List;

import per.goweii.actionbarex.ActionBarEx;
import per.goweii.core.adapter.MultiFragmentPagerAdapter;
import per.goweii.core.base.BaseFragment;
import per.goweii.core.ui.toast.ToastMaker;
import per.goweii.core.util.listener.SimpleCallback;
import per.goweii.wanandroid.R;
import per.goweii.wanandroid.common.Config;
import per.goweii.wanandroid.databinding.FragmentWxBinding;
import per.goweii.wanandroid.event.ScrollTopEvent;
import per.goweii.wanandroid.feature.main.model.ChapterBean;
import per.goweii.wanandroid.feature.wxarticle.presenter.WxPresenter;
import per.goweii.wanandroid.feature.wxarticle.view.WxView;
import per.goweii.wanandroid.utils.MagicIndicatorUtils;
import per.goweii.wanandroid.utils.RvScrollTopUtils;

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
public class WxFragment extends BaseFragment<WxPresenter, FragmentWxBinding> implements RvScrollTopUtils.ScrollTop, WxView {

    private MultiFragmentPagerAdapter<ChapterBean, WxArticleFragment> mAdapter;
    private CommonNavigator mCommonNavigator;
    private long lastClickTime = 0L;
    private int lastClickPos = 0;

    public static WxFragment create() {
        return new WxFragment();
    }

    @Nullable
    @Override
    protected FragmentWxBinding initViewBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentWxBinding.inflate(inflater, container, false);
    }

    @Nullable
    @Override
    protected WxPresenter initPresenter() {
        return new WxPresenter();
    }

    @Override
    protected void initView() {
        mAdapter = new MultiFragmentPagerAdapter<>(
                getChildFragmentManager(),
                new MultiFragmentPagerAdapter.FragmentCreator<ChapterBean, WxArticleFragment>() {
                    @Override
                    public WxArticleFragment create(ChapterBean data, int pos) {
                        return WxArticleFragment.create(data, pos);
                    }

                    @Override
                    public String getTitle(ChapterBean data) {
                        return data.getName();
                    }
                });
        binding.vp.setAdapter(mAdapter);
        mCommonNavigator = MagicIndicatorUtils.commonNavigator(binding.ab.getView(R.id.mi), binding.vp, mAdapter, new SimpleCallback<Integer>() {
            @Override
            public void onResult(Integer data) {
                notifyScrollTop(data);
            }
        });
    }

    @Override
    protected void loadData() {
        presenter.getWxArticleChapters();
    }

    @Override
    public void onVisible(boolean isFirstVisible) {
        super.onVisible(isFirstVisible);
    }

    @Override
    public void scrollTop() {
        if (isAdded() && !isDetached()) {
            new ScrollTopEvent(WxArticleFragment.class, binding.vp.getCurrentItem()).post();
        }
    }

    private void notifyScrollTop(int pos) {
        long currClickTime = System.currentTimeMillis();
        if (lastClickPos == pos && currClickTime - lastClickTime <= Config.SCROLL_TOP_DOUBLE_CLICK_DELAY) {
            new ScrollTopEvent(WxArticleFragment.class, binding.vp.getCurrentItem()).post();
        }
        lastClickPos = pos;
        lastClickTime = currClickTime;
    }

    @Override
    public void getWxArticleChaptersSuccess(int code, List<ChapterBean> data) {
        mAdapter.setDataList(data);
        mCommonNavigator.notifyDataSetChanged();
    }

    @Override
    public void getWxArticleChaptersFailed(int code, String msg) {
        ToastMaker.showShort(msg);
    }
}
