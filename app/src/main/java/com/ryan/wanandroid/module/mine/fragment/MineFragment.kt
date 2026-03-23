package com.ryan.wanandroid.module.mine.fragment;

import android.annotation.SuppressLint;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.widget.NestedScrollView;

import com.ryan.droidlab.core.base.BaseFragment;
import com.ryan.droidlab.core.utils.SmartRefreshUtils;
import com.ryan.wanandroid.R;
import com.ryan.wanandroid.common.Config;
import com.ryan.wanandroid.databinding.FragmentMineBinding;
import com.ryan.wanandroid.event.LoginEvent;
import com.ryan.wanandroid.event.MessageCountEvent;
import com.ryan.wanandroid.event.MessageUpdateEvent;
import com.ryan.wanandroid.event.UserInfoUpdateEvent;
import com.ryan.wanandroid.module.login.model.UserEntity;
import com.ryan.wanandroid.module.mine.activity.AboutMeActivity;
import com.ryan.wanandroid.module.mine.activity.CoinActivity;
import com.ryan.wanandroid.module.mine.activity.CollectionActivity;
import com.ryan.wanandroid.module.mine.activity.MessageActivity;
import com.ryan.wanandroid.module.mine.activity.MineShareActivity;
import com.ryan.wanandroid.module.mine.activity.OpenActivity;
import com.ryan.wanandroid.module.mine.activity.ReadLaterActivity;
import com.ryan.wanandroid.module.mine.activity.ReadRecordActivity;
import com.ryan.wanandroid.module.mine.activity.SettingActivity;
import com.ryan.wanandroid.module.mine.activity.UserInfoActivity;
import com.ryan.wanandroid.module.mine.model.UserInfoBean;
import com.ryan.wanandroid.module.mine.presenter.MinePresenter;
import com.ryan.wanandroid.module.mine.view.MineView;
import com.ryan.wanandroid.utils.ImageLoader;
import com.ryan.wanandroid.utils.UserUtils;
import com.scwang.smart.refresh.layout.api.RefreshFooter;
import com.scwang.smart.refresh.layout.api.RefreshHeader;
import com.scwang.smart.refresh.layout.simple.SimpleMultiListener;

import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
public class MineFragment extends BaseFragment<MinePresenter, FragmentMineBinding> implements MineView {

    ImageView aiv_notification;
    TextView tv_notification;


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
        aiv_notification = binding.ab.getView(R.id.aiv_notification);
        tv_notification = binding.ab.getView(R.id.tv_notification);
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
        aiv_notification.setOnClickListener(new View.OnClickListener() {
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
                setIvBlurHeight(binding.rlUserInfo.getMeasuredHeight() - scrollY);
            }
        });
        binding.srl.setOnMultiListener(new SimpleMultiListener() {
            @Override
            public void onHeaderMoving(RefreshHeader header, boolean isDragging, float percent, int offset, int headerHeight, int maxDragHeight) {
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
    public void onClick(View v) {
        super.onClick(v);
    }

    @Override
    protected void onClick2(View v) {
        switch (v.getId()) {
            default:
                break;
            case R.id.ll_coin:
                if (UserUtils.getInstance().doIfLogin(requireContext())) {
                    CoinActivity.start(requireContext());
                }
                break;
            case R.id.civ_user_icon:
            case R.id.tv_user_name:
                if (UserUtils.getInstance().doIfLogin(requireContext())) {
                    UserInfoActivity.start(requireContext());
                }
                break;
            case R.id.ll_share:
                if (UserUtils.getInstance().doIfLogin(requireContext())) {
                    MineShareActivity.start(requireContext());
                }
                break;
            case R.id.ll_collect:
                if (UserUtils.getInstance().doIfLogin(requireContext())) {
                    CollectionActivity.start(requireContext());
                }
                break;
            case R.id.ll_read_later:
                ReadLaterActivity.start(getContext());
                break;
            case R.id.ll_read_record:
                ReadRecordActivity.start(getContext());
                break;
            case R.id.ll_about_me:
                AboutMeActivity.start(getContext());
                break;
            case R.id.ll_open:
                OpenActivity.start(getContext());
                break;
            case R.id.ll_setting:
                SettingActivity.start(getContext());
                break;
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
        if (count > 0) {
            tv_notification.setVisibility(View.VISIBLE);
            if (count > Config.NOTIFICATION_MAX_SHOW_COUNT) {
                tv_notification.setText(Config.NOTIFICATION_MAX_SHOW_COUNT + "+");
            } else {
                tv_notification.setText(count + "");
            }
        } else {
            tv_notification.setVisibility(View.GONE);
        }
    }

}
