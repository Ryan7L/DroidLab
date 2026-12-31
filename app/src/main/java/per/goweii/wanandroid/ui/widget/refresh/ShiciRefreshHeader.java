package per.goweii.wanandroid.ui.widget.refresh;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.content.res.AppCompatResources;

import com.scwang.smart.refresh.layout.api.RefreshHeader;
import com.scwang.smart.refresh.layout.api.RefreshLayout;
import com.scwang.smart.refresh.layout.constant.RefreshState;
import com.scwang.smart.refresh.layout.simple.SimpleComponent;

import java.util.Objects;

import per.goweii.wanandroid.R;
import per.goweii.wanandroid.core.theme.ThemeResources;

public class ShiciRefreshHeader extends SimpleComponent implements RefreshHeader {
    private final ImageView imageView;
    private final TextView textView;
    private int color;
    private final Drawable arrowDrawable;
    private final ShiciProgressDrawable progressDrawable;
    private final Drawable successDrawable;
    private final Drawable failureDrawable;

    private RefreshState mCurState = RefreshState.None;

    static {
        ShiciRefreshHolder.instance().refresh();
    }

    private String textPulling() {
        String shici = ShiciRefreshHolder.instance().get();
        if (!TextUtils.isEmpty(shici)) return shici;
        return textView.getContext().getString(R.string.pull_down_to_refresh);
    }

    private String textRefreshing() {
        String shici = ShiciRefreshHolder.instance().get();
        if (!TextUtils.isEmpty(shici)) return shici;
        return textView.getContext().getString(R.string.refreshing);
    }

    private String textRelease() {
        String shici = ShiciRefreshHolder.instance().get();
        if (!TextUtils.isEmpty(shici)) return shici;
        return textView.getContext().getString(R.string.release_to_refresh);
    }

    private String textFinish() {
        String shici = ShiciRefreshHolder.instance().get();
        if (!TextUtils.isEmpty(shici)) return shici;
        return textView.getContext().getString(R.string.refresh_completed);
    }

    private String textFailed() {
        String shici = ShiciRefreshHolder.instance().get();
        if (!TextUtils.isEmpty(shici)) return shici;
        return textView.getContext().getString(R.string.refresh_failed);
    }

    public ShiciRefreshHeader(Context context) {
        this(context, null);
    }

    public ShiciRefreshHeader(Context context, AttributeSet attrs) {
        super(context, attrs, 0);
        int padding = (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 18f, context.getResources().getDisplayMetrics());
        setPadding(0, padding, 0, padding);
        View.inflate(context, R.layout.layout_shici_refresh_header, this);
        color = ThemeResources.themeColor(context, com.google.android.material.R.attr.colorOnSurfaceVariant);
        imageView = findViewById(R.id.iv_shici_refresh_header_state);
        textView = findViewById(R.id.tv_shici_refresh_header_content);
        imageView.animate().setInterpolator(null);
        textView.setTextColor(color);
        arrowDrawable = Objects.requireNonNull(AppCompatResources.getDrawable(context, R.drawable.ic_shici_arrow)).mutate();
        progressDrawable = new ShiciProgressDrawable();
        successDrawable = Objects.requireNonNull(AppCompatResources.getDrawable(context, R.drawable.ic_success)).mutate();
        successDrawable.setTint(color);
        failureDrawable = Objects.requireNonNull(AppCompatResources.getDrawable(context, R.drawable.ic_failure)).mutate();
        failureDrawable.setTint(color);
        setColor(color);
        setAlpha(0.75F);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        imageView.animate().cancel();
        progressDrawable.stop();
    }

    public void setColor(@ColorInt int color) {
        this.color = color;
        textView.setTextColor(color);
        imageView.setColorFilter(color);
        arrowDrawable.setTint(color);
        progressDrawable.setColor(color);
        successDrawable.setTint(color);
        failureDrawable.setTint(color);
    }

    public void setTextAndHideIcon(@Nullable String text) {
        progressDrawable.stop();
        imageView.setImageResource(android.R.color.transparent);
        textView.setText(text);
    }

    public void restoreToCurrState() {
        updateByState(mCurState);
    }

    @Override
    public int onFinish(@NonNull RefreshLayout layout, boolean success) {
        if (success) {
            imageView.setImageDrawable(successDrawable);
            textView.setText(textFinish());
        } else {
            imageView.setImageDrawable(failureDrawable);
            textView.setText(textFailed());
        }
        ShiciRefreshHolder.instance().refresh();
        return 500;
    }

    @Override
    public void onStateChanged(@NonNull RefreshLayout refreshLayout, @NonNull RefreshState oldState, @NonNull RefreshState newState) {
        mCurState = newState;
        super.onStateChanged(refreshLayout, oldState, newState);
        updateByState(newState);
    }

    private void updateByState(@NonNull RefreshState newState) {
        switch (newState) {
            case None:
                imageView.animate().cancel();
                imageView.setRotation(0F);
                progressDrawable.stop();
                imageView.setImageResource(android.R.color.transparent);
                textView.setText("");
                break;
            case PullDownToRefresh:
                textView.setText(textPulling());
                imageView.animate().rotation(0);
                imageView.setImageDrawable(arrowDrawable);
                break;
            case ReleaseToRefresh:
                textView.setText(textRelease());
                imageView.animate().rotation(180);
                imageView.setImageDrawable(arrowDrawable);
                break;
            case RefreshReleased:
            case Refreshing:
                textView.setText(textRefreshing());
                imageView.animate().cancel();
                imageView.setRotation(0F);
                if (imageView.getDrawable() != progressDrawable) {
                    imageView.setImageDrawable(progressDrawable);
                }
                progressDrawable.start();
                break;
            case RefreshFinish:
                imageView.animate().cancel();
                imageView.setRotation(0F);
                progressDrawable.stop();
                break;
        }
    }

}
