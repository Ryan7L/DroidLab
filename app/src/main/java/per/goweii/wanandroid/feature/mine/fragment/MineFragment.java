package per.goweii.wanandroid.feature.mine.fragment;

import android.annotation.SuppressLint;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.widget.NestedScrollView;

import com.scwang.smart.refresh.layout.SmartRefreshLayout;
import com.scwang.smart.refresh.layout.api.RefreshFooter;
import com.scwang.smart.refresh.layout.api.RefreshHeader;
import com.scwang.smart.refresh.layout.simple.SimpleMultiListener;

import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;

import per.goweii.core.base.BaseFragment;
import per.goweii.core.utils.SmartRefreshUtils;
import per.goweii.wanandroid.R;
import per.goweii.wanandroid.common.Config;
import per.goweii.wanandroid.databinding.FragmentMineBinding;
import per.goweii.wanandroid.event.LoginEvent;
import per.goweii.wanandroid.event.MessageCountEvent;
import per.goweii.wanandroid.event.MessageUpdateEvent;
import per.goweii.wanandroid.event.UserInfoUpdateEvent;
import per.goweii.wanandroid.feature.login.model.UserEntity;
import per.goweii.wanandroid.feature.mine.activity.AboutMeActivity;
import per.goweii.wanandroid.feature.mine.activity.CoinActivity;
import per.goweii.wanandroid.feature.mine.activity.CollectionActivity;
import per.goweii.wanandroid.feature.mine.activity.MessageActivity;
import per.goweii.wanandroid.feature.mine.activity.MineShareActivity;
import per.goweii.wanandroid.feature.mine.activity.OpenActivity;
import per.goweii.wanandroid.feature.mine.activity.ReadLaterActivity;
import per.goweii.wanandroid.feature.mine.activity.ReadRecordActivity;
import per.goweii.wanandroid.feature.mine.activity.SettingActivity;
import per.goweii.wanandroid.feature.mine.activity.UserInfoActivity;
import per.goweii.wanandroid.feature.mine.model.UserInfoBean;
import per.goweii.wanandroid.feature.mine.presenter.MinePresenter;
import per.goweii.wanandroid.feature.mine.view.MineView;
import per.goweii.wanandroid.utils.ImageLoader;
import per.goweii.wanandroid.utils.UserUtils;

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
public class MineFragment extends BaseFragment<MinePresenter, FragmentMineBinding> implements MineView {

    private SmartRefreshUtils mSmartRefreshUtils;

    public static MineFragment create() {
        return new MineFragment();
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onLoginEvent(LoginEvent event) {
        if (isDetached()) {
            return;
        }
        setRefresh();
        refreshUserInfo();
        loadUserInfo();
        loadNotificationCount();
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onUserInfoUpdateEvent(UserInfoUpdateEvent event) {
        if (isDetached()) {
            return;
        }
        refreshUserInfo();
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onMessageUpdateEvent(MessageUpdateEvent event) {
        if (isDetached()) {
            return;
        }
        presenter.getMessageUnreadCount();
    }

    @Override
    protected boolean isRegisterEventBus() {
        return true;
    }

    @Nullable
    @Override
    protected FragmentMineBinding initViewBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentMineBinding.inflate(inflater, container, false);
    }

    @Nullable
    @Override
    protected MinePresenter initPresenter() {
        return new MinePresenter();
    }

    @Override
    protected void initView() {
        binding.civUserIcon.setOnClickListener(this);
        binding.tvUserName.setOnClickListener(this);
        binding.llCollect.setOnClickListener(this);
        binding.llReadLater.setOnClickListener(this);
        binding.llReadRecord.setOnClickListener(this);
        binding.llAboutMe.setOnClickListener(this);
        binding.llOpen.setOnClickListener(this);
        binding.llSetting.setOnClickListener(this);
        binding.llCoin.setOnClickListener(this);
        binding.llShare.setOnClickListener(this);
        binding.getRoot().findViewById(R.id.aiv_notification).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (UserUtils.getInstance().doIfLogin(getContext())) {
                    MessageActivity.start(requireContext());
                    loadNotificationCount();
                }
            }
        });
        binding.nsv.setOnScrollChangeListener(new NestedScrollView.OnScrollChangeListener() {
            @Override
            public void onScrollChange(NestedScrollView nestedScrollView, int scrollX, int scrollY, int oldScrollX, int oldScrollY) {
                if (binding.nsv == null || binding.rlUserInfo == null) return;
                setIvBlurHeight(binding.rlUserInfo.getMeasuredHeight() - scrollY);
            }
        });
        binding.srl.setOnMultiListener(new SimpleMultiListener() {
            @Override
            public void onHeaderMoving(RefreshHeader header, boolean isDragging, float percent, int offset, int headerHeight, int maxDragHeight) {
                if (binding.nsv == null || binding.rlUserInfo == null) return;
                setIvBlurHeight(binding.rlUserInfo.getMeasuredHeight() - binding.nsv.getScrollY() + offset);
            }

            @Override
            public void onFooterMoving(RefreshFooter footer, boolean isDragging, float percent, int offset, int footerHeight, int maxDragHeight) {
                setIvBlurHeight(binding.rlUserInfo.getMeasuredHeight() - binding.nsv.getScrollY() - offset);
            }
        });
        mSmartRefreshUtils = SmartRefreshUtils.with(binding.srl);
        mSmartRefreshUtils.pureScrollMode();
        setRefresh();
    }

    private void setIvBlurHeight(int h) {
        if (binding.ivBlur == null) return;
        if (h >= 0) {
            binding.ivBlur.getLayoutParams().height = h;
        } else {
            binding.ivBlur.getLayoutParams().height = 0;
        }
        binding.ivBlur.requestLayout();
    }

    private void setRefresh() {
        if (UserUtils.getInstance().isLogin()) {
            mSmartRefreshUtils.setRefreshListener(new SmartRefreshUtils.RefreshListener() {
                @Override
                public void onRefresh() {
                    loadUserInfo();
                    loadNotificationCount();
                }
            });
        } else {
            mSmartRefreshUtils.setRefreshListener(null);
        }
    }

    @Override
    protected void loadData() {
        refreshUserInfo();
        loadNotificationCount();
    }

    private void loadUserInfo() {
        if (UserUtils.getInstance().isLogin()) {
            presenter.getUserInfo();
        }
    }

    private void loadNotificationCount() {
        presenter.getMessageUnreadCount();
    }

    @Override
    public void onVisible(boolean isFirstVisible) {
        super.onVisible(isFirstVisible);
        if (isFirstVisible) {
            loadUserInfo();
        }
    }

    @SuppressLint("SetTextI18n")
    private void refreshUserInfo() {
        if (UserUtils.getInstance().isLogin()) {
            UserEntity bean = UserUtils.getInstance().getLoginUser();
            ImageLoader.userIcon(binding.civUserIcon, bean.getAvatar());
            ImageLoader.userBlur(binding.ivBlur, bean.getCover());
            binding.tvUserName.setText(bean.getUsername());
            binding.llUserLevelRanking.setVisibility(View.VISIBLE);
            if (presenter.mUserInfoBean != null) {
                binding.tvCoin.setText(presenter.mUserInfoBean.getCoinCount() + "");
                binding.tvUserLevel.setText(presenter.mUserInfoBean.getLevel() + "");
                binding.tvUserRanking.setText(presenter.mUserInfoBean.getRank() + "");
            } else {
                binding.tvUserLevel.setText("--");
                binding.tvUserRanking.setText("--");
                binding.tvCoin.setText("");
            }
        } else {
            binding.civUserIcon.setImageDrawable(new ColorDrawable(Color.TRANSPARENT));
            binding.ivBlur.setImageDrawable(new ColorDrawable(Color.TRANSPARENT));
            binding.tvUserName.setText(getString(R.string.go_to_sign_in));
            binding.llUserLevelRanking.setVisibility(View.INVISIBLE);
            binding.tvUserLevel.setText("--");
            binding.tvUserRanking.setText("--");
            binding.tvCoin.setText("");
        }
    }

    @Override
    protected void onClick2(View v) {
        int id = v.getId();
        if (id == R.id.ll_coin) {
                if (UserUtils.getInstance().doIfLogin(requireContext())) {
                    CoinActivity.start(requireContext());
                }
        } else if (id == R.id.civ_user_icon || id == R.id.tv_user_name) {
                if (UserUtils.getInstance().doIfLogin(requireContext())) {
                    UserInfoActivity.start(requireContext());
                }
        } else if (id == R.id.ll_share) {
                if (UserUtils.getInstance().doIfLogin(requireContext())) {
                    MineShareActivity.start(requireContext());
                }
        } else if (id == R.id.ll_collect) {
                if (UserUtils.getInstance().doIfLogin(requireContext())) {
                    CollectionActivity.start(requireContext());
                }
        } else if (id == R.id.ll_read_later) {
                ReadLaterActivity.start(getContext());
        } else if (id == R.id.ll_read_record) {
                ReadRecordActivity.start(getContext());
        } else if (id == R.id.ll_about_me) {
                AboutMeActivity.start(getContext());
        } else if (id == R.id.ll_open) {
                OpenActivity.start(getContext());
        } else if (id == R.id.ll_setting) {
                SettingActivity.start(getContext());
        }
    }

    @Override
    public void getUserInfoSuccess(int code, UserInfoBean data) {
        mSmartRefreshUtils.success();
        binding.tvCoin.setText(data.getCoinCount() + "");
        binding.llUserLevelRanking.setVisibility(View.VISIBLE);
        binding.tvUserLevel.setText(data.getLevel() + "");
        binding.tvUserRanking.setText(data.getRank() + "");
    }

    @Override
    public void getUserInfoFail(int code, String msg) {
        mSmartRefreshUtils.fail();
        binding.tvCoin.setText("");
        binding.tvUserLevel.setText("--");
        binding.tvUserRanking.setText("--");
    }

    @Override
    public void getMessageUnreadCountSuccess(int count) {
        MessageCountEvent.post(count);
        android.widget.TextView tvNotification = binding.getRoot().findViewById(R.id.tv_notification);
        if (count > 0) {
            tvNotification.setVisibility(View.VISIBLE);
            if (count > Config.NOTIFICATION_MAX_SHOW_COUNT) {
                tvNotification.setText(Config.NOTIFICATION_MAX_SHOW_COUNT + "+");
            } else {
                tvNotification.setText(count + "");
            }
        } else {
            tvNotification.setVisibility(View.GONE);
        }
    }

}
