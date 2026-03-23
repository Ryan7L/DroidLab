package com.ryan.wanandroid.module.mine.activity;

import android.Manifest;
import android.animation.Animator;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.daimajia.swipe.SwipeLayout;
import com.ryan.droidlab.core.base.BaseActivity;
import com.ryan.droidlab.core.glide.GlideHelper;
import com.ryan.droidlab.core.permission.PermissionUtils;
import com.ryan.droidlab.ui.toast.ToastMaker;
import com.ryan.droidlab.utils.CopyUtils;
import com.ryan.droidlab.utils.LogUtils;
import com.ryan.droidlab.utils.RandomUtils;
import com.ryan.droidlab.utils.listener.SimpleCallback;
import com.ryan.wanandroid.BuildConfig;
import com.ryan.wanandroid.R;
import com.ryan.wanandroid.databinding.ActivityAboutMeBinding;
import com.ryan.wanandroid.module.mine.model.AboutMeBean;
import com.ryan.wanandroid.module.mine.presenter.AboutMePresenter;
import com.ryan.wanandroid.module.mine.view.AboutMeView;
import com.ryan.wanandroid.utils.ImageLoader;
import com.ryan.wanandroid.utils.UrlOpenUtils;
import com.ryan.wanandroid.utils.router.Router;

import java.util.ArrayList;
import java.util.List;

import per.goweii.actionbarex.common.ActionBarCommon;
import per.goweii.actionbarex.common.OnActionBarChildClickListener;
import per.goweii.anypermission.RequestListener;
import per.goweii.anypermission.RuntimeRequester;
import per.goweii.percentimageview.percentimageview.PercentImageView;

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
public class AboutMeActivity extends BaseActivity<AboutMePresenter, ActivityAboutMeBinding> implements AboutMeView {

    private static final int REQUEST_CODE_PERMISSION = 1;

    ActionBarCommon abc;
    SwipeLayout sl;
    ImageView iv_blur;
    ImageView civ_icon;
    TextView tv_name;
    TextView tv_sign;
    LinearLayout ll_github;
    LinearLayout ll_jianshu;
    LinearLayout ll_qq;
    LinearLayout ll_qq_group;
    TextView tv_github;
    TextView tv_jianshu;
    TextView tv_qq;
    TextView tv_qq_group;
    RelativeLayout rl_info;
    RelativeLayout rl_reward;
    PercentImageView piv_zfb_qrcode;
    PercentImageView piv_wx_qrcode;

    @Override
    protected void initView() {
        abc = binding.abc;
        sl = binding.sl;
        iv_blur = binding.ivBlur;
        civ_icon = binding.developerInfo.civIcon;
        tv_name = binding.developerInfo.tvName;
        tv_sign = binding.developerInfo.tvSign;
        tv_github = binding.developerInfo.tvGithub;
        tv_jianshu = binding.developerInfo.tvJianshu;
        ll_github = binding.developerInfo.llGithub;
        ll_jianshu = binding.developerInfo.llJianshu;
        ll_qq = binding.developerInfo.llQq;
        ll_qq_group = binding.developerInfo.llQqGroup;
        tv_qq = binding.developerInfo.tvQq;
        tv_qq_group = binding.developerInfo.tvQqGroup;
        rl_info = binding.developerInfo.rlInfo;
        rl_reward = binding.sponsor.rlReward;
        piv_zfb_qrcode = binding.sponsor.pivZfbQrcode;
        piv_wx_qrcode = binding.sponsor.pivWxQrcode;

        ll_github.setOnClickListener(this);
        ll_jianshu.setOnClickListener(this);
        ll_qq.setOnClickListener(this);
        ll_qq_group.setOnClickListener(this);
        piv_zfb_qrcode.setOnClickListener(this);
        piv_wx_qrcode.setOnClickListener(this);


        abc.setOnRightTextClickListener(new OnActionBarChildClickListener() {
            @Override
            public void onClick(View v) {
                StringBuilder s = new StringBuilder();
                String content = getString(R.string.your_friend_orders_you_a_coffee_for_two);
                String key = String.format(BuildConfig.WANPWD_FORMAT, BuildConfig.WANPWD_TYPE_ABOUTME, RandomUtils.randomLetter(10));
                s.append(String.format(content, key));
                LogUtils.d("UserPageActivity", s);
                CopyUtils.copyText(s.toString());
                ToastMaker.showShort(getString(R.string.copied));
            }
        });
        changeVisible(View.INVISIBLE, civ_icon, tv_name, tv_sign);
        changeVisible(View.GONE, ll_github, ll_jianshu, ll_qq, ll_qq_group);
    }
    private RuntimeRequester mRuntimeRequester;

    public static void start(Context context) {
        Intent intent = new Intent(context, AboutMeActivity.class);
        context.startActivity(intent);
    }

    @Nullable
    @Override
    protected ActivityAboutMeBinding initViewBinding(@NonNull LayoutInflater inflater) {
        return ActivityAboutMeBinding.inflate(inflater);
    }

    @Nullable
    @Override
    protected AboutMePresenter initPresenter() {
        return new AboutMePresenter();
    }



    @Override
    protected void loadData() {
        presenter.getAboutMe();

        Uri uri = Router.getUriFrom(getIntent());
        if (uri != null) {
            boolean secondFloor = uri.getBooleanQueryParameter("second_floor", false);
            if (secondFloor) {
                sl.post(new Runnable() {
                    @Override
                    public void run() {
                        sl.open(true, true, SwipeLayout.DragEdge.Bottom);
                    }
                });
            }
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
            case R.id.ll_github:
                UrlOpenUtils.Companion
                        .with(tv_github.getText().toString())
                        .title(tv_name.getText().toString())
                        .open(getContext());
                break;
            case R.id.ll_jianshu:
                UrlOpenUtils.Companion
                        .with(tv_jianshu.getText().toString())
                        .title(tv_name.getText().toString())
                        .open(getContext());
                break;
            case R.id.ll_qq:
                presenter.openQQChat();
                break;
            case R.id.ll_qq_group:
                presenter.openQQGroup();
                break;
            case R.id.piv_zfb_qrcode:
                mRuntimeRequester = PermissionUtils.request(new RequestListener() {
                    @Override
                    public void onSuccess() {
                        presenter.saveZFBQrcode();
                    }

                    @Override
                    public void onFailed() {
                    }
                }, getContext(), REQUEST_CODE_PERMISSION, Manifest.permission.WRITE_EXTERNAL_STORAGE, Manifest.permission.READ_EXTERNAL_STORAGE);
                break;
            case R.id.piv_wx_qrcode:
                mRuntimeRequester = PermissionUtils.request(new RequestListener() {
                    @Override
                    public void onSuccess() {
                        presenter.saveWXQrcode();
                    }

                    @Override
                    public void onFailed() {
                    }
                }, getContext(), REQUEST_CODE_PERMISSION, Manifest.permission.WRITE_EXTERNAL_STORAGE, Manifest.permission.READ_EXTERNAL_STORAGE);
                break;
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (mRuntimeRequester != null) {
            mRuntimeRequester.onActivityResult(requestCode);
        }
    }

    private void changeVisible(int visible, View... views) {
        for (View view : views) {
            view.setVisibility(visible);
        }
    }

    private void changeViewSize(final View target, float from, float to, long dur) {
        final ValueAnimator animator = ValueAnimator.ofFloat(from, to);
        animator.setDuration(dur);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animator) {
                if (target == null) {
                    animator.cancel();
                    return;
                }
                float f = (float) animator.getAnimatedValue();
                target.setScaleX(f);
                target.setScaleY(f);
            }
        });
        animator.start();
    }

    private void changeViewAlpha(final View target, float from, float to, long dur) {
        ObjectAnimator animator = ObjectAnimator.ofFloat(target, "alpha", from, to);
        animator.setDuration(dur);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.start();
    }

    private void doDelayShowAnim(long dur, long delay, View... targets) {
        for (int i = 0; i < targets.length; i++) {
            final View target = targets[i];
            target.setAlpha(0);
            ObjectAnimator animatorY = ObjectAnimator.ofFloat(target, "translationY", 100, 0);
            ObjectAnimator animatorA = ObjectAnimator.ofFloat(target, "alpha", 0, 1);
            animatorY.setDuration(dur);
            animatorA.setDuration((long) (dur * 0.618F));
            AnimatorSet animator = new AnimatorSet();
            animator.playTogether(animatorA, animatorY);
            animator.setInterpolator(new DecelerateInterpolator());
            animator.setStartDelay(delay * i);
            animator.addListener(new Animator.AnimatorListener() {
                @Override
                public void onAnimationStart(Animator animation) {
                    changeVisible(View.VISIBLE, target);
                }

                @Override
                public void onAnimationEnd(Animator animation) {
                }

                @Override
                public void onAnimationCancel(Animator animation) {
                }

                @Override
                public void onAnimationRepeat(Animator animation) {
                }
            });
            animator.start();
        }
    }

    @Override
    public void getAboutMeSuccess(int code, AboutMeBean data) {
        ImageLoader.image(piv_zfb_qrcode, data.getZfb_qrcode());
        ImageLoader.image(piv_wx_qrcode, data.getWx_qrcode());
        GlideHelper.with(getContext())
                .asBitmap()
                .load(data.getIcon())
                .getBitmap(new SimpleCallback<Bitmap>() {
                    @Override
                    public void onResult(Bitmap bitmap) {
                        ImageLoader.userIcon(civ_icon, data.getIcon());
                        ImageLoader.userBlur(iv_blur, data.getIcon());
                        iv_blur.setAlpha(0F);
                        iv_blur.post(new Runnable() {
                            @Override
                            public void run() {
                                changeViewAlpha(iv_blur, 0, 1, 600);
                                changeViewSize(iv_blur, 2, 1, 1000);
                            }
                        });
                    }
                });

        List<View> targets = new ArrayList<>();
        targets.add(civ_icon);
        if (!TextUtils.isEmpty(data.getName())) {
            tv_name.setText(data.getName());
            targets.add(tv_name);
        }
        if (!TextUtils.isEmpty(data.getDesc())) {
            tv_sign.setText(data.getDesc());
            targets.add(tv_sign);
        }
        if (!TextUtils.isEmpty(data.getGithub())) {
            tv_github.setText(data.getGithub());
            targets.add(ll_github);
        }
        if (!TextUtils.isEmpty(data.getJianshu())) {
            tv_jianshu.setText(data.getJianshu());
            targets.add(ll_jianshu);
        }
        if (!TextUtils.isEmpty(data.getQq())) {
            tv_qq.setText(data.getQq());
            targets.add(ll_qq);
        }
        if (!TextUtils.isEmpty(data.getQq_group())) {
            tv_qq_group.setText(data.getQq_group());
            targets.add(ll_qq_group);
        }
        civ_icon.post(new Runnable() {
            @Override
            public void run() {
                changeViewSize(civ_icon, 0, 1, 300);
                doDelayShowAnim(800, 60, targets.toArray(new View[0]));
            }
        });
    }

    @Override
    public void getAboutMeFailed(int code, String msg) {
        ToastMaker.showShort(msg);
    }
}
