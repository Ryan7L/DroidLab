package per.goweii.wanandroid.feature.mine.activity;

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

import java.util.ArrayList;
import java.util.List;

import per.goweii.actionbarex.common.ActionBarCommon;
import per.goweii.actionbarex.common.OnActionBarChildClickListener;
import per.goweii.anypermission.RequestListener;
import per.goweii.anypermission.RuntimeRequester;
import per.goweii.core.base.BaseActivity;
import per.goweii.core.glide.GlideHelper;
import per.goweii.core.permission.PermissionUtils;
import per.goweii.core.ui.toast.ToastMaker;
import per.goweii.core.util.CopyUtils;
import per.goweii.core.util.LogUtils;
import per.goweii.core.util.RandomUtils;
import per.goweii.core.util.listener.SimpleCallback;
import per.goweii.percentimageview.percentimageview.PercentImageView;
import per.goweii.wanandroid.BuildConfig;
import per.goweii.wanandroid.R;
import per.goweii.wanandroid.databinding.ActivityAboutMeBinding;
import per.goweii.wanandroid.feature.mine.model.AboutMeBean;
import per.goweii.wanandroid.feature.mine.presenter.AboutMePresenter;
import per.goweii.wanandroid.feature.mine.view.AboutMeView;
import per.goweii.wanandroid.utils.ImageLoader;
import per.goweii.wanandroid.utils.UrlOpenUtils;
import per.goweii.wanandroid.core.router.Router;

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
public class AboutMeActivity extends BaseActivity<AboutMePresenter, ActivityAboutMeBinding> implements AboutMeView {

    private static final int REQUEST_CODE_PERMISSION = 1;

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
    protected void initView() {
        binding.info.llGithub.setOnClickListener(this);
        binding.info.llJianshu.setOnClickListener(this);
        binding.info.llQq.setOnClickListener(this);
        binding.info.llQqGroup.setOnClickListener(this);
        binding.sponsor.pivZfbQrcode.setOnClickListener(this);
        binding.sponsor.pivWxQrcode.setOnClickListener(this);
        binding.abc.setOnRightTextClickListener(new OnActionBarChildClickListener() {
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
        changeVisible(View.INVISIBLE, binding.info.civIcon, binding.info.tvName, binding.info.tvSign);
        changeVisible(View.GONE, binding.info.llGithub, binding.info.llJianshu, binding.info.llQq, binding.info.llQqGroup);
    }

    @Override
    protected void loadData() {
        presenter.getAboutMe();

        Uri uri = Router.getUriFrom(getIntent());
        if (uri != null) {
            boolean secondFloor = uri.getBooleanQueryParameter("second_floor", false);
            if (secondFloor) {
                binding.sl.post(new Runnable() {
                    @Override
                    public void run() {
                        binding.sl.open(true, true, SwipeLayout.DragEdge.Bottom);
                    }
                });
            }
        }
    }

    @Override
    protected void onClick2(View v) {
        int id = v.getId();
        if (id == R.id.ll_github) {
                UrlOpenUtils.Companion
                        .with(binding.info.tvGithub.getText().toString())
                        .title(binding.info.tvName.getText().toString())
                        .open(getContext());
        } else if (id == R.id.ll_jianshu) {
                UrlOpenUtils.Companion
                        .with(binding.info.tvJianshu.getText().toString())
                        .title(binding.info.tvName.getText().toString())
                        .open(getContext());
        } else if (id == R.id.ll_qq) {
                presenter.openQQChat();
        } else if (id == R.id.ll_qq_group) {
                presenter.openQQGroup();
        } else if (id == R.id.piv_zfb_qrcode) {
                mRuntimeRequester = PermissionUtils.request(new RequestListener() {
                    @Override
                    public void onSuccess() {
                        presenter.saveZFBQrcode();
                    }

                    @Override
                    public void onFailed() {
                    }
                }, getContext(), REQUEST_CODE_PERMISSION, Manifest.permission.WRITE_EXTERNAL_STORAGE, Manifest.permission.READ_EXTERNAL_STORAGE);
        } else if (id == R.id.piv_wx_qrcode) {
                mRuntimeRequester = PermissionUtils.request(new RequestListener() {
                    @Override
                    public void onSuccess() {
                        presenter.saveWXQrcode();
                    }

                    @Override
                    public void onFailed() {
                    }
                }, getContext(), REQUEST_CODE_PERMISSION, Manifest.permission.WRITE_EXTERNAL_STORAGE, Manifest.permission.READ_EXTERNAL_STORAGE);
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
        ImageLoader.image(binding.sponsor.pivZfbQrcode, data.getZfb_qrcode());
        ImageLoader.image(binding.sponsor.pivWxQrcode, data.getWx_qrcode());
        GlideHelper.with(getContext())
                .asBitmap()
                .load(data.getIcon())
                .getBitmap(new SimpleCallback<Bitmap>() {
                    @Override
                    public void onResult(Bitmap bitmap) {
                        ImageLoader.userIcon(binding.info.civIcon, data.getIcon());
                        ImageLoader.userBlur(binding.ivBlur, data.getIcon());
                        binding.ivBlur.setAlpha(0F);
                        binding.ivBlur.post(new Runnable() {
                            @Override
                            public void run() {
                                changeViewAlpha(binding.ivBlur, 0, 1, 600);
                                changeViewSize(binding.ivBlur, 2, 1, 1000);
                            }
                        });
                    }
                });

        List<View> targets = new ArrayList<>();
        targets.add(binding.info.civIcon);
        if (!TextUtils.isEmpty(data.getName())) {
            binding.info.tvName.setText(data.getName());
            targets.add(binding.info.tvName);
        }
        if (!TextUtils.isEmpty(data.getDesc())) {
            binding.info.tvSign.setText(data.getDesc());
            targets.add(binding.info.tvSign);
        }
        if (!TextUtils.isEmpty(data.getGithub())) {
            binding.info.tvGithub.setText(data.getGithub());
            targets.add(binding.info.llGithub);
        }
        if (!TextUtils.isEmpty(data.getJianshu())) {
            binding.info.tvJianshu.setText(data.getJianshu());
            targets.add(binding.info.llJianshu);
        }
        if (!TextUtils.isEmpty(data.getQq())) {
            binding.info.tvQq.setText(data.getQq());
            targets.add(binding.info.llQq);
        }
        if (!TextUtils.isEmpty(data.getQq_group())) {
            binding.info.tvQqGroup.setText(data.getQq_group());
            targets.add(binding.info.llQqGroup);
        }
        binding.info.civIcon.post(new Runnable() {
            @Override
            public void run() {
                changeViewSize(binding.info.civIcon, 0, 1, 300);
                doDelayShowAnim(800, 60, targets.toArray(new View[0]));
            }
        });
    }

    @Override
    public void getAboutMeFailed(int code, String msg) {
        ToastMaker.showShort(msg);
    }
}
