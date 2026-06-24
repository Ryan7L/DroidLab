package com.ryan.devdroid.common.ui.dialog;

import android.animation.Animator;
import android.animation.AnimatorSet;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.ActivityInfo;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.widget.ImageView;
import android.widget.RelativeLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.ryan.devdroid.common.utils.ResUtils;
import com.ryan.wanandroid.R;
import com.ryan.wanandroid.model.model.SplashAdModel;
import com.ryan.wanandroid.utils.ImageLoader;
import com.ryan.devdroid.core.router.Router;
import com.ryan.devdroid.common.ui.widget.ParallaxStackLayout;

import me.zhanghai.android.materialprogressbar.MaterialProgressBar;
import per.goweii.anylayer.Layer;
import per.goweii.anylayer.dialog.DialogLayer;
import per.goweii.anylayer.utils.AnimatorHelper;

public class AdvertDialog extends DialogLayer implements Layer.AnimatorCreator {
    private SplashAdModel splashAdModel;
    private ValueAnimator closeAnimator = null;

    private Integer mActivityRequestedOrientation = null;

    @SuppressLint("SourceLockedOrientationActivity")
    public AdvertDialog(@NonNull Context context) {
        super(context);
        setBackgroundDimDefault();
        setCancelableOnClickKeyBack(false);
        setCancelableOnTouchOutside(false);
        setContentView(R.layout.dialog_advert);
        setContentAnimator(this);
        addOnClickToDismissListener(R.id.dialog_advert_iv_close);
        mActivityRequestedOrientation = getActivity().getRequestedOrientation();
        getActivity().setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
    }

    public AdvertDialog setAdModel(SplashAdModel splashAdModel) {
        this.splashAdModel = splashAdModel;
        return this;
    }

    @Nullable
    @Override
    public Animator createInAnimator(@NonNull View target) {
        View psl = requireView(R.id.dialog_advert_psl);
        View rl_close = requireView(R.id.dialog_advert_rl_close);
        AnimatorSet animatorSet = new AnimatorSet();
        animatorSet.playTogether(AnimatorHelper.createAlphaInAnim(psl), AnimatorHelper.createZoomAlphaInAnim(rl_close));
        return animatorSet;
    }

    @Nullable
    @Override
    public Animator createOutAnimator(@NonNull View target) {
        View psl = requireView(R.id.dialog_advert_psl);
        View rl_close = requireView(R.id.dialog_advert_rl_close);
        AnimatorSet animatorSet = new AnimatorSet();
        animatorSet.playTogether(AnimatorHelper.createAlphaOutAnim(psl), AnimatorHelper.createZoomAlphaOutAnim(rl_close));
        return animatorSet;
    }

    @Override
    public void onAttach() {
        super.onAttach();
        MaterialProgressBar pb_close = requireView(R.id.dialog_advert_pb_close);
        if (splashAdModel.getDuration() > 0) {
            pb_close.setVisibility(View.VISIBLE);
            pb_close.setMax((int) splashAdModel.getDuration());
            pb_close.setProgress((int) splashAdModel.getDuration());
        } else {
            pb_close.setVisibility(View.INVISIBLE);
        }
        ParallaxStackLayout psl = requireView(R.id.dialog_advert_psl);
        psl.removeAllViews();
        fillBySingleImage(psl, splashAdModel.getImg());
    }

    @Override
    protected void onPostShow() {
        super.onPostShow();
        if (splashAdModel.getDuration() > 0) {
            startCloseAnimator();
        }
    }

    @Override
    protected void onPreDismiss() {
        super.onPreDismiss();
        if (closeAnimator != null) {
            closeAnimator.cancel();
        }
    }

    @Override
    public void onDetach() {
        super.onDetach();
        if (mActivityRequestedOrientation != null) {
            getActivity().setRequestedOrientation(mActivityRequestedOrientation);
        }
    }

    private void handleRouteTo() {
        if (TextUtils.isEmpty(splashAdModel.getRoute())) {
            return;
        }
        Router.routeTo(splashAdModel.getRoute());
        dismiss();
    }

    private void fillBySingleImage(ParallaxStackLayout psl, String url) {
        RelativeLayout.LayoutParams layoutParams = (RelativeLayout.LayoutParams) psl.getLayoutParams();
        layoutParams.addRule(RelativeLayout.ABOVE, R.id.dialog_advert_rl_close);
        ImageView imageView = new ImageView(getActivity());
        imageView.setAdjustViewBounds(true);
        imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int p32 = (int) ResUtils.INSTANCE.getDimen(R.dimen.margin_middle);
        int p16 = (int) ResUtils.INSTANCE.getDimen(R.dimen.margin_def);
        imageView.setPadding(p32, p32, p32, p16);
        ImageLoader.roundImage(imageView, url, (int) ResUtils.INSTANCE.getDimen(R.dimen.round_radius));
        psl.addView(imageView, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        imageView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                handleRouteTo();
            }
        });
    }


    private void startCloseAnimator() {
        closeAnimator = ValueAnimator.ofInt((int) splashAdModel.getDuration(), 0);
        closeAnimator.setInterpolator(new LinearInterpolator());
        closeAnimator.setDuration(splashAdModel.getDuration());
        closeAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                MaterialProgressBar pb_close = requireView(R.id.dialog_advert_pb_close);
                pb_close.setMax((int) splashAdModel.getDuration());
                pb_close.setProgress((int) animation.getAnimatedValue());
            }
        });
        closeAnimator.addListener(new Animator.AnimatorListener() {
            @Override
            public void onAnimationStart(Animator animation) {
            }

            @Override
            public void onAnimationEnd(Animator animation) {
                dismiss();
            }

            @Override
            public void onAnimationCancel(Animator animation) {
            }

            @Override
            public void onAnimationRepeat(Animator animation) {
            }
        });
        closeAnimator.start();
    }
}
