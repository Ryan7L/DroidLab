package per.goweii.wanandroid.ui.widget;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.View;
import android.widget.ImageView;

import androidx.core.widget.ImageViewCompat;

import per.goweii.heartview.HeartView;
import per.goweii.reveallayout.RevealLayout;
import per.goweii.wanandroid.R;
import per.goweii.wanandroid.core.auth.LoginGate;

/**
 * @author CuiZhen
 * @date 2019/5/15
 * GitHub: https://github.com/goweii
 */
public class CollectView extends RevealLayout {

    private OnClickListener mOnClickListener = null;
    private int mUncheckedColor;

    public CollectView(Context context) {
        this(context, null);
    }

    public CollectView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public CollectView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    @Override
    protected void initAttr(AttributeSet attrs) {
        super.initAttr(attrs);
        TypedArray typedArray = getContext().obtainStyledAttributes(attrs, R.styleable.CollectView);
        mUncheckedColor = typedArray.getColor(R.styleable.CollectView_cv_uncheckedColor, 0);
        typedArray.recycle();
        setCheckWithExpand(true);
        setUncheckWithExpand(false);
        setAnimDuration(getResources().getInteger(R.integer.motion_duration_medium));
        setAllowRevert(true);
    }

    @Override
    protected int getCheckedLayoutId() {
        int id = super.getCheckedLayoutId();
        return id != 0 ? id : R.layout.layout_collect_view_checked;
    }

    @Override
    protected int getUncheckedLayoutId() {
        int id = super.getUncheckedLayoutId();
        return id != 0 ? id : R.layout.layout_collect_view_unchecked;
    }

    @Override
    protected View createUncheckedView() {
        View view = super.createUncheckedView();
        if (mUncheckedColor != 0) {
            if (view instanceof HeartView) {
                HeartView heartView = (HeartView) view;
                heartView.setColor(mUncheckedColor);
                heartView.setEdgeColor(mUncheckedColor);
            } else if (view instanceof ImageView) {
                ImageViewCompat.setImageTintList((ImageView) view, ColorStateList.valueOf(mUncheckedColor));
            }
        }
        return view;
    }

    public void setOnClickListener(OnClickListener onClickListener) {
        mOnClickListener = onClickListener;
        setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (LoginGate.requireLogin(v.getContext())) {
                    if (mOnClickListener != null) {
                        mOnClickListener.onClick(CollectView.this);
                    }
                } else {
                    setChecked(false);
                }
            }
        });
    }

    public interface OnClickListener {
        void onClick(CollectView v);
    }
}