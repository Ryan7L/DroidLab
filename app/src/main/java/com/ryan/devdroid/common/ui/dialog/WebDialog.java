package com.ryan.devdroid.common.ui.dialog;

import android.animation.Animator;
import android.animation.AnimatorSet;
import android.animation.ValueAnimator;
import android.content.Context;
import android.view.View;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.NonNull;
import androidx.viewpager.widget.ViewPager;

import com.ryan.wanandroid.R;
import com.ryan.wanandroid.ui.adapter.WebDialogPagerAdapter;
import com.ryan.wanandroid.utils.utils.display.DisplayInfoUtils;

import java.util.ArrayList;
import java.util.List;

import per.goweii.anylayer.dialog.DialogLayer;
import per.goweii.anylayer.utils.AnimatorHelper;

/**
 * @author CuiZhen
 * @date 2019/8/31
 * GitHub: https://github.com/goweii
 */
public class WebDialog extends DialogLayer {


    private final int currPos;

    private WebDialogPagerAdapter mAdapter;

    public static WebDialog create(Context context, String url) {
        List<String> urls = new ArrayList<>(1);
        urls.add(url);
        return new WebDialog(context, urls, 0);
    }

    private WebDialog(final Context context, final List<String> urls, final int currPos) {
        super(context);
        this.currPos = currPos;
        setContentView(R.layout.dialog_web);
        setBackgroundDimDefault();
        setCancelableOnTouchOutside(true);
        setCancelableOnClickKeyBack(true);
        addOnClickToDismissListener(R.id.dialog_web_iv_close);
        setContentAnimator(new AnimatorCreator() {
            @Override
            public Animator createInAnimator(@NonNull View target) {
                final ViewPager vp = requireView(R.id.dialog_web_vp);
                View bar = target.findViewById(R.id.dialog_web_rl_bottom_bar);
                bar.setTranslationY(1000);
                vp.setPageMargin((int) DisplayInfoUtils.getInstance().dp2px(12));
                ValueAnimator vpMargin = ValueAnimator.ofInt(vp.getPageMargin(), 0);
                vpMargin.setInterpolator(new DecelerateInterpolator());
                vpMargin.addUpdateListener(animation -> {
                    int value = (int) animation.getAnimatedValue();
                    vp.setPageMargin(value);
                });
                vpMargin.setStartDelay(150);
                vpMargin.setDuration(300);
                Animator barAnim = AnimatorHelper.createBottomInAnim(bar);
                barAnim.setDuration(300);
                barAnim.setStartDelay(150);
                Animator vpAlpha = AnimatorHelper.createBottomInAnim(vp);
                vpAlpha.setStartDelay(0);
                vpAlpha.setDuration(300);
                AnimatorSet set = new AnimatorSet();
                set.playTogether(vpMargin, vpAlpha, barAnim);
                return set;
            }

            @Override
            public Animator createOutAnimator(@NonNull View target) {
                final ViewPager vp = requireView(R.id.dialog_web_vp);
                View bar = target.findViewById(R.id.dialog_web_rl_bottom_bar);
                ValueAnimator vpMargin = ValueAnimator.ofInt(vp.getPageMargin(), vp.getPageMargin());
                vpMargin.setInterpolator(new AccelerateInterpolator());
                vpMargin.addUpdateListener(animation -> {
                    int value = (int) animation.getAnimatedValue();
                    vp.setPageMargin(value);
                });
                vpMargin.setStartDelay(0);
                vpMargin.setDuration(300);
                Animator barAnim = AnimatorHelper.createBottomOutAnim(bar);
                barAnim.setDuration(300);
                barAnim.setStartDelay(0);
                Animator vpAlpha = AnimatorHelper.createBottomOutAnim(vp);
                vpAlpha.setStartDelay(150);
                vpAlpha.setDuration(300);
                AnimatorSet set = new AnimatorSet();
                set.playTogether(vpMargin, vpAlpha, barAnim);
                return set;
            }
        });
        mAdapter = new WebDialogPagerAdapter(getActivity(), urls);
    }


    @Override
    public void onAttach() {
        super.onAttach();
        final ViewPager vp = requireView(R.id.dialog_web_vp);
        vp.setAdapter(mAdapter);
        vp.setCurrentItem(currPos);

    }

    @Override
    protected void onPreDismiss() {
        super.onPreDismiss();
        if (mAdapter != null) {
            mAdapter.pauseAllWeb();
        }
    }

    @Override
    public void onDetach() {
        if (mAdapter != null) {
            mAdapter.destroyAllWeb();
        }
        super.onDetach();
    }


}
