package com.ryan.wanandroid.feature.main.dialog;

import android.animation.Animator;
import android.animation.AnimatorSet;
import android.animation.ValueAnimator;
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

import com.ryan.dev.common.ext.dimension.DimenExtKt;
import com.ryan.dev.domain.model.AdvertModel;
import com.ryan.wanandroid.R;
import com.ryan.wanandroid.common.layout.ParallaxStackLayout;
import com.ryan.wanandroid.common.utils.ImageLoader;
import com.ryan.wanandroid.core.router.Router;

import me.zhanghai.android.materialprogressbar.MaterialProgressBar;
import per.goweii.anylayer.Layer;
import per.goweii.anylayer.dialog.DialogLayer;
import per.goweii.anylayer.utils.AnimatorHelper;

public class AdvertDialog extends DialogLayer implements Layer.AnimatorCreator {
    private AdvertModel advertModel;
    private ValueAnimator closeAnimator = null;

    private Integer mActivityRequestedOrientation = null;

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

    public AdvertDialog setAdvertModel(AdvertModel advertModel) {
        this.advertModel = advertModel;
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
        if (advertModel.getDuration() > 0) {
            pb_close.setVisibility(View.VISIBLE);
            pb_close.setMax((int) advertModel.getDuration());
            pb_close.setProgress((int) advertModel.getDuration());
        } else {
            pb_close.setVisibility(View.INVISIBLE);
        }
        ParallaxStackLayout psl = requireView(R.id.dialog_advert_psl);
        psl.removeAllViews();
        fillBySingleImage(psl, advertModel.getImageUrl());
    }

    @Override
    protected void onPostShow() {
        super.onPostShow();
        if (advertModel.getDuration() > 0) {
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
        if (TextUtils.isEmpty(advertModel.getRoute())) {
            return;
        }
        Router.INSTANCE.routeTo(advertModel.getRoute());
        dismiss();
    }

    private void fillBySingleImage(ParallaxStackLayout psl, String url) {
        RelativeLayout.LayoutParams layoutParams = (RelativeLayout.LayoutParams) psl.getLayoutParams();
        layoutParams.addRule(RelativeLayout.ABOVE, R.id.dialog_advert_rl_close);
        ImageView imageView = new ImageView(getActivity());
        imageView.setAdjustViewBounds(true);
        imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int p32 = DimenExtKt.getDpToPxInt(32f);
        int p16 = DimenExtKt.getDpToPxInt(16f);
        imageView.setPadding(p32, p32, p32, p16);
        ImageLoader.roundImage(imageView, url, DimenExtKt.getDpToPxInt(12f));
        psl.addView(imageView, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        imageView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                handleRouteTo();
            }
        });
    }


    private void startCloseAnimator() {
        closeAnimator = ValueAnimator.ofInt((int) advertModel.getDuration(), 0);
        closeAnimator.setInterpolator(new LinearInterpolator());
        closeAnimator.setDuration(advertModel.getDuration());
        closeAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                MaterialProgressBar pb_close = requireView(R.id.dialog_advert_pb_close);
                pb_close.setMax((int) advertModel.getDuration());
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
