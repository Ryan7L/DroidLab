package per.goweii.wanandroid.feature.mine.fragment;

import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager.widget.ViewPager;

import com.chad.library.adapter.base.BaseQuickAdapter;
import com.kennyc.view.MultiStateView;
import com.scwang.smart.refresh.layout.SmartRefreshLayout;

import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import per.goweii.core.base.BaseFragment;
import per.goweii.core.utils.SmartRefreshUtils;
import per.goweii.core.ui.toast.ToastMaker;
import per.goweii.core.util.CopyUtils;
import per.goweii.core.util.IntentUtils;
import per.goweii.core.util.listener.SimpleCallback;
import per.goweii.core.util.listener.SimpleListener;
import per.goweii.wanandroid.R;
import per.goweii.wanandroid.databinding.FragmentCollectionLinkBinding;
import per.goweii.wanandroid.event.CollectionEvent;
import per.goweii.wanandroid.feature.main.model.CollectionLinkBean;
import per.goweii.wanandroid.feature.mine.adapter.CollectionLinkAdapter;
import per.goweii.wanandroid.feature.mine.dialog.EditCollectLinkDialog;
import per.goweii.wanandroid.feature.mine.presenter.CollectionLinkPresenter;
import per.goweii.wanandroid.feature.mine.view.CollectionLinkView;
import per.goweii.wanandroid.utils.MultiStateUtils;
import per.goweii.wanandroid.utils.RvConfigUtils;
import per.goweii.wanandroid.utils.RvScrollTopUtils;
import per.goweii.wanandroid.utils.UrlOpenUtils;

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
public class CollectionLinkFragment extends BaseFragment<CollectionLinkPresenter, FragmentCollectionLinkBinding> implements RvScrollTopUtils.ScrollTop, CollectionLinkView {

    private SmartRefreshUtils mSmartRefreshUtils;
    private CollectionLinkAdapter mAdapter;

    public static CollectionLinkFragment create() {
        return new CollectionLinkFragment();
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onCollectionEvent(CollectionEvent event) {
        if (isDetached()) {
            return;
        }
        if (event.isCollect()) {
            presenter.getCollectLinkList(true);
        } else {
            presenter.updateCollectLinkList();
            if (event.getCollectId() != -1) {
                List<CollectionLinkBean> list = mAdapter.getData();
                for (int i = 0; i < list.size(); i++) {
                    CollectionLinkBean item = list.get(i);
                    if (item.getId() == event.getCollectId()) {
                        mAdapter.remove(i);
                        break;
                    }
                }
            }
        }
    }

    @Override
    protected boolean isRegisterEventBus() {
        return true;
    }

    @Nullable
    @Override
    protected FragmentCollectionLinkBinding initViewBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentCollectionLinkBinding.inflate(inflater, container, false);
    }

    @Nullable
    @Override
    protected CollectionLinkPresenter initPresenter() {
        return new CollectionLinkPresenter();
    }

    @Override
    protected void initView() {
        mSmartRefreshUtils = SmartRefreshUtils.with(binding.srl);
        mSmartRefreshUtils.pureScrollMode();
        mSmartRefreshUtils.setRefreshListener(new SmartRefreshUtils.RefreshListener() {
            @Override
            public void onRefresh() {
                presenter.getCollectLinkList(true);
            }
        });
        binding.rv.setLayoutManager(new LinearLayoutManager(getContext()));
        mAdapter = new CollectionLinkAdapter();
        RvConfigUtils.init(mAdapter);
        mAdapter.setOnItemChildClickListener(new BaseQuickAdapter.OnItemChildClickListener() {
            @Override
            public void onItemChildClick(BaseQuickAdapter adapter, View view, int position) {
                mAdapter.closeAll(null);
                CollectionLinkBean item = mAdapter.getItem(position);
                if (item == null) {
                    return;
                }
                int id = view.getId();
                if (id == R.id.rl_top) {
                        UrlOpenUtils.Companion
                                .with(item.getLink())
                                .collectId(item.getId())
                                .title(item.getName())
                                .collected(true)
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
                } else if (id == R.id.tv_edit) {
                        EditCollectLinkDialog.show(getContext(), item, new SimpleCallback<CollectionLinkBean>() {
                            @Override
                            public void onResult(CollectionLinkBean data) {
                                presenter.updateCollectLink(data);
                            }
                        });
                } else if (id == R.id.tv_delete) {
                        presenter.uncollectLink(item);
                }
            }
        });
        binding.rv.setAdapter(mAdapter);
        MultiStateUtils.setEmptyAndErrorClick(binding.msv, new SimpleListener() {
            @Override
            public void onResult() {
                MultiStateUtils.toLoading(binding.msv);
                presenter.getCollectLinkList(true);
            }
        });
        if (getRootView() != null) {
            ViewParent parent = getRootView().getParent();
            if (parent instanceof ViewPager) {
                ViewPager viewPager = (ViewPager) parent;
                viewPager.addOnPageChangeListener(new ViewPager.OnPageChangeListener() {
                    @Override
                    public void onPageScrolled(int i, float v, int i1) {
                    }

                    @Override
                    public void onPageSelected(int i) {
                    }

                    @Override
                    public void onPageScrollStateChanged(int i) {
                        if (i != ViewPager.SCROLL_STATE_IDLE) {
                            if (mAdapter != null) {
                                mAdapter.closeAll(null);
                            }
                        }
                    }
                });
            }
        }
    }

    @Override
    protected void loadData() {
        MultiStateUtils.toLoading(binding.msv);
        presenter.getCollectLinkListCache();
    }

    @Override
    public void onVisible(boolean isFirstVisible) {
        super.onVisible(isFirstVisible);
        if (isFirstVisible) {
            presenter.getCollectLinkList(true);
        }
    }

    @Override
    public void getCollectLinkListSuccess(int code, List<CollectionLinkBean> data) {
        List<CollectionLinkBean> copyList;
        if (data != null) {
            copyList = new ArrayList<>(data);
        } else {
            copyList = new ArrayList<>(0);
        }
        Collections.reverse(copyList);
        mAdapter.setNewData(copyList);
        mSmartRefreshUtils.success();
        if (copyList.isEmpty()) {
            MultiStateUtils.toEmpty(binding.msv);
        } else {
            MultiStateUtils.toContent(binding.msv);
        }
    }

    @Override
    public void getCollectLinkListFailed(int code, String msg) {
        ToastMaker.showShort(msg);
        mSmartRefreshUtils.fail();
        MultiStateUtils.toError(binding.msv);
    }

    @Override
    public void updateCollectLinkSuccess(int code, CollectionLinkBean data) {
        List<CollectionLinkBean> list = mAdapter.getData();
        for (int i = 0; i < list.size(); i++) {
            CollectionLinkBean bean = list.get(i);
            if (bean.getId() == data.getId()) {
                bean.setName(data.getName());
                bean.setLink(data.getLink());
                mAdapter.notifyItemChanged(i);
                break;
            }
        }
    }

    @Override
    public void scrollTop() {
        if (isAdded() && !isDetached()) {
            RvScrollTopUtils.smoothScrollTop(binding.rv);
        }
    }
}
