package per.goweii.wanandroid.ui.widget;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.TimeInterpolator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.drawable.Drawable;
import androidx.annotation.FloatRange;
import androidx.annotation.IntDef;
import androidx.annotation.IntRange;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatImageView;
import android.util.AttributeSet;
import per.goweii.wanandroid.R;
import per.goweii.wanandroid.ui.motion.UiMotion;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.util.Random;

/**
 * 可自由指定自适应裁剪的对齐点
 *
 * @author Cuizhen
 * @date 2018/8/13-上午11:07
 */
public class CropImageView extends AppCompatImageView {

    private static final int AUTO_MOVE_ANIM_DURATION_DEFAULT = 10000;

    protected final Context context;
    private final UiMotion motion;
    private int mCropType;
    private float mPercentX;
    private float mPercentY;
    private boolean mAutoMove;
    private ValueAnimator mAutoMoveAnim = null;
    private float mCropScale;
    private int mAutoMoveDuration;
    private ValueAnimator mSmoothMoveAnim = null;
    private long mSmoothMoveAnimDuration = 200;
    private TimeInterpolator mSmoothMoveAnimInterpolator = null;

    public CropImageView(Context context) {
        this(context, null);
    }

    public CropImageView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        this.context = context;
        motion = new UiMotion(context);
        initAttrs(attrs);
    }

    public void setSmoothMoveAnimDuration(@IntRange(from = 0) long smoothMoveAnimDuration) {
        mSmoothMoveAnimDuration = smoothMoveAnimDuration;
    }

    public long getSmoothMoveAnimDuration() {
        return mSmoothMoveAnimDuration;
    }

    public void setSmoothMoveAnimInterpolator(TimeInterpolator smoothMoveAnimInterpolator) {
        mSmoothMoveAnimInterpolator = smoothMoveAnimInterpolator;
    }

    public TimeInterpolator getSmoothMoveAnimInterpolator() {
        return mSmoothMoveAnimInterpolator;
    }

    public void setCropType(@Type int cropType) {
        this.mCropType = cropType;
        float[] percent = getPercentFromCropType();
        setCropPercent(percent[0], percent[1]);
    }

    public int getCropType() {
        return mCropType;
    }

    public void setCropPercent(@FloatRange(from = 0, to = 1) final float percentX,
                               @FloatRange(from = 0, to = 1) final float percentY) {
        cancelMoveAnimations();
        if (mSmoothMoveAnimDuration <= 0 || !isAttachedToWindow() || !motion.getEnabled()) {
            mPercentX = percentX;
            mPercentY = percentY;
            invalidate();
            return;
        }

        mSmoothMoveAnim = createMoveAnimator(percentX, percentY);
        mSmoothMoveAnim.setDuration(mSmoothMoveAnimDuration);
        mSmoothMoveAnim.setInterpolator(mSmoothMoveAnimInterpolator != null
                ? mSmoothMoveAnimInterpolator : new DecelerateInterpolator());
        mSmoothMoveAnim.start();
    }

    private ValueAnimator createMoveAnimator(float targetX, float targetY) {
        final float startX = mPercentX;
        final float startY = mPercentY;
        ValueAnimator animator = ValueAnimator.ofFloat(0, 1);
        animator.addUpdateListener(animation -> {
            float f = (float) animation.getAnimatedValue();
            mPercentX = startX + (targetX - startX) * f;
            mPercentY = startY + (targetY - startY) * f;
            invalidate();
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                // 最后一帧触发的重绘会按需启动下一段，取消和同步结束均不重启动画。
                if (animation == mAutoMoveAnim) mAutoMoveAnim = null;
                if (animation == mSmoothMoveAnim) mSmoothMoveAnim = null;
            }
        });
        return animator;
    }

    private void cancelMoveAnimations() {
        if (mAutoMoveAnim != null) mAutoMoveAnim.cancel();
        if (mSmoothMoveAnim != null) mSmoothMoveAnim.cancel();
    }

    @Override
    protected void onDetachedFromWindow() {
        cancelMoveAnimations();
        super.onDetachedFromWindow();
    }

    public float[] getCropPercent() {
        return new float[]{mPercentX, mPercentY};
    }

    public void clearCropPercent() {
        this.mPercentX = -1;
        this.mPercentY = -1;
        invalidate();
    }

    public void setAutoMove(boolean autoMove) {
        mAutoMove = autoMove;
        if (!autoMove && mAutoMoveAnim != null) {
            mAutoMoveAnim.cancel();
        }
        invalidate();
    }

    public boolean isAutoMove() {
        return mAutoMove;
    }

    public void setAutoMoveDuration(int autoMoveDuration) {
        mAutoMoveDuration = autoMoveDuration;
        if (autoMoveDuration <= 0 && mAutoMoveAnim != null) mAutoMoveAnim.cancel();
        invalidate();
    }

    public int getAutoMoveDuration() {
        return mAutoMoveDuration;
    }

    public void setCropScale(@FloatRange(from = 1) float cropScale) {
        mCropScale = cropScale;
        invalidate();
    }

    public float getCropScale() {
        return mCropScale;
    }

    protected void initAttrs(AttributeSet attrs) {
        TypedArray typedArray = context.obtainStyledAttributes(attrs, R.styleable.CropImageView);
        mCropType = typedArray.getInt(R.styleable.CropImageView_crop_type, CropType.CENTER);
        mPercentX = typedArray.getFloat(R.styleable.CropImageView_crop_percent_x, -1);
        mPercentY = typedArray.getFloat(R.styleable.CropImageView_crop_percent_y, -1);
        mAutoMove = typedArray.getBoolean(R.styleable.CropImageView_crop_auto_move, false);
        mAutoMoveDuration = typedArray.getInteger(R.styleable.CropImageView_crop_auto_move_duration, AUTO_MOVE_ANIM_DURATION_DEFAULT);
        mCropScale = typedArray.getFloat(R.styleable.CropImageView_crop_scale, 1);
        typedArray.recycle();

        float[] percent = getPercentFromCropType();
        if (mPercentX == -1) {
            mPercentX = percent[0];
        }
        if (mPercentY == -1) {
            mPercentY = percent[1];
        }
        if (mAutoMoveDuration < 0) {
            mAutoMoveDuration = AUTO_MOVE_ANIM_DURATION_DEFAULT;
        }
        if (mCropScale < 1) {
            mCropScale = 1;
        }
    }

    private void initAutoMoveAnim() {
        if (!mAutoMove || mAutoMoveDuration <= 0 || mAutoMoveAnim != null
                || mSmoothMoveAnim != null || !isAttachedToWindow() || !motion.getEnabled()) {
            return;
        }

        final float percentX;
        final float percentY;

        Random random = new Random();
        if (mPercentX == 0) {
            if (mPercentY == 0) {
                if (random.nextBoolean()) {
                    percentX = 1;
                    percentY = random.nextFloat();
                } else {
                    percentX = random.nextFloat();
                    percentY = 1;
                }
            } else if (mPercentY == 1) {
                if (random.nextBoolean()) {
                    percentX = 1;
                    percentY = random.nextFloat();
                } else {
                    percentX = random.nextFloat();
                    percentY = 0;
                }
            } else {
                if (random.nextBoolean()) {
                    percentX = 1;
                    percentY = random.nextFloat();
                } else {
                    if (random.nextBoolean()) {
                        percentX = random.nextFloat();
                        percentY = 0;
                    } else {
                        percentX = random.nextFloat();
                        percentY = 1;
                    }
                }
            }
        } else if (mPercentX == 1) {
            if (mPercentY == 0) {
                if (random.nextBoolean()) {
                    percentX = 0;
                    percentY = random.nextFloat();
                } else {
                    percentX = random.nextFloat();
                    percentY = 1;
                }
            } else if (mPercentY == 1) {
                if (random.nextBoolean()) {
                    percentX = 0;
                    percentY = random.nextFloat();
                } else {
                    percentX = random.nextFloat();
                    percentY = 0;
                }
            } else {
                if (random.nextBoolean()) {
                    percentX = 0;
                    percentY = random.nextFloat();
                } else {
                    if (random.nextBoolean()) {
                        percentX = random.nextFloat();
                        percentY = 0;
                    } else {
                        percentX = random.nextFloat();
                        percentY = 1;
                    }
                }
            }
        } else {
            if (mPercentY == 0) {
                if (random.nextBoolean()) {
                    percentX = random.nextFloat();
                    percentY = 1;
                } else {
                    if (random.nextBoolean()) {
                        percentX = 0;
                        percentY = random.nextFloat();
                    } else {
                        percentX = 1;
                        percentY = random.nextFloat();
                    }
                }
            } else if (mPercentY == 1) {
                if (random.nextBoolean()) {
                    percentX = random.nextFloat();
                    percentY = 0;
                } else {
                    if (random.nextBoolean()) {
                        percentX = 0;
                        percentY = random.nextFloat();
                    } else {
                        percentX = 1;
                        percentY = random.nextFloat();
                    }
                }
            } else {
                if (random.nextBoolean()) {
                    if (random.nextBoolean()) {
                        percentX = 0;
                        percentY = random.nextFloat();
                    } else {
                        percentX = 1;
                        percentY = random.nextFloat();
                    }
                } else {
                    if (random.nextBoolean()) {
                        percentX = random.nextFloat();
                        percentY = 0;
                    } else {
                        percentX = random.nextFloat();
                        percentY = 1;
                    }
                }
            }
        }

        double distance = Math.hypot(percentX - mPercentX, percentY - mPercentY);
        long duration = (long) (mAutoMoveDuration * distance / Math.sqrt(2));
        mAutoMoveAnim = createMoveAnimator(percentX, percentY);
        mAutoMoveAnim.setDuration(Math.max(1L, duration));
        mAutoMoveAnim.setInterpolator(new LinearInterpolator());
        mAutoMoveAnim.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        Drawable drawable = getDrawable();
        if (drawable == null) {
            return;
        }
        initMatrix();
        Matrix matrix = getImageMatrix();
        if (matrix == null) {
            drawable.draw(canvas);
        } else {
            final int saveCount = canvas.getSaveCount();
            canvas.save();
            canvas.concat(matrix);
            getDrawable().draw(canvas);
            canvas.restoreToCount(saveCount);
        }
        initAutoMoveAnim();
    }

    private void initMatrix() {
        Drawable drawable = getDrawable();
        if (drawable == null) {
            return;
        }
        Matrix matrix = getImageMatrix();
        if (matrix == null) {
            return;
        }

        final int dWidth = drawable.getIntrinsicWidth();
        final int dHeight = drawable.getIntrinsicHeight();

        final int vWidth = getWidth();
        final int vHeight = getHeight();

        float[] percent = getCropPercent();
        float percentX = percent[0];
        float percentY = percent[1];

        float scale;
        float dx;
        float dy;

        if (dWidth * vHeight > vWidth * dHeight) {
            scale = (float) vHeight / (float) dHeight * mCropScale;
            dx = (vWidth - dWidth * scale) * percentX;
            dy = (vHeight - dHeight * scale) * percentY;
        } else {
            scale = (float) vWidth / (float) dWidth * mCropScale;
            dx = (vWidth - dWidth * scale) * percentX;
            dy = (vHeight - dHeight * scale) * percentY;
        }

        matrix.setScale(scale, scale);
        matrix.postTranslate(Math.round(dx), Math.round(dy));
    }

    private float[] getPercentFromCropType() {
        float[] percent = new float[]{0.5f, 0.5f};
        switch (mCropType) {
            default:
                break;
            case CropType.CENTER:
                percent[0] = 0.5f;
                percent[1] = 0.5f;
                break;
            case CropType.CENTER_LEFT:
                percent[0] = 0.0f;
                percent[1] = 0.5f;
                break;
            case CropType.CENTER_RIGHT:
                percent[0] = 1.0f;
                percent[1] = 0.5f;
                break;
            case CropType.CENTER_TOP:
                percent[0] = 0.5f;
                percent[1] = 0.0f;
                break;
            case CropType.CENTER_BOTTOM:
                percent[0] = 0.5f;
                percent[1] = 1.0f;
                break;
            case CropType.TOP_LEFT:
                percent[0] = 0.0f;
                percent[1] = 0.0f;
                break;
            case CropType.BOTTOM_LEFT:
                percent[0] = 0.0f;
                percent[1] = 1.0f;
                break;
            case CropType.TOP_RIGHT:
                percent[0] = 1.0f;
                percent[1] = 0.0f;
                break;
            case CropType.BOTTOM_RIGHT:
                percent[0] = 1.0f;
                percent[1] = 1.0f;
                break;
        }
        return percent;
    }

    public interface CropType {
        int CENTER = 0;
        int CENTER_LEFT = 1;
        int CENTER_RIGHT = 2;
        int CENTER_TOP = 3;
        int CENTER_BOTTOM = 4;
        int TOP_LEFT = 5;
        int TOP_RIGHT = 6;
        int BOTTOM_LEFT = 7;
        int BOTTOM_RIGHT = 8;
    }

    @IntDef({CropType.CENTER,
            CropType.CENTER_LEFT, CropType.CENTER_RIGHT, CropType.CENTER_TOP, CropType.CENTER_BOTTOM,
            CropType.TOP_LEFT, CropType.BOTTOM_LEFT, CropType.TOP_RIGHT, CropType.BOTTOM_RIGHT})
    @Retention(RetentionPolicy.SOURCE)
    @interface Type {
    }
}
