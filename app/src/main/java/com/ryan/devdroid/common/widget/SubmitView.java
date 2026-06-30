package com.ryan.devdroid.common.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.AttributeSet;
import android.view.View;
import android.widget.EditText;

import androidx.appcompat.widget.AppCompatTextView;

import com.ryan.devdroid.common.ext.EditTextExtKt;
import com.ryan.wanandroid.R;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * @author CuiZhen
 * @date 2019/5/16
 * GitHub: https://github.com/goweii
 */
public class SubmitView extends AppCompatTextView implements TextWatcher {

    private int[] mBindIds;
    // 用 LinkedHashSet 保证唯一性 + 顺序，支持动态增删
    private final Set<EditText> mEditTexts = new LinkedHashSet<>();
    private boolean mXmlInited = false;

    public SubmitView(Context context) {
        this(context, null);
    }

    public SubmitView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public SubmitView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        initAttrs(attrs);
    }

    private void initAttrs(AttributeSet attrs) {
        TypedArray typedArray = getContext().obtainStyledAttributes(attrs, R.styleable.SubmitView);
        mBindIds = new int[]{
                typedArray.getResourceId(R.styleable.SubmitView_sv_bindEditText1, NO_ID),
                typedArray.getResourceId(R.styleable.SubmitView_sv_bindEditText2, NO_ID),
                typedArray.getResourceId(R.styleable.SubmitView_sv_bindEditText3, NO_ID)
        };
        typedArray.recycle();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        initXmlBindViewsIfNeed();
    }

    /**
     * 只处理 XML 声明的绑定，且只执行一次。
     * 动态绑定走 {@link #bindEditText} / {@link #unbindEditText}，不受此开关影响。
     */
    private void initXmlBindViewsIfNeed() {
        if (mXmlInited) {
            return;
        }
        mXmlInited = true;
        if (mBindIds == null) {
            return;
        }
        for (int id : mBindIds) {
            if (id == NO_ID) {
                continue;
            }
            View bindView = getRootView().findViewById(id);
            EditText editText = resolveEditText(bindView);
            if (editText != null) {
                bindEditText(editText);
            }
        }
        checkState();
    }

    private EditText resolveEditText(View bindView) {
        if (bindView instanceof EditText) {
            return (EditText) bindView;
        } else if (bindView instanceof EditTextWrapper) {
            return ((EditTextWrapper) bindView).getEditText();
        }
        return null;
    }

    /**
     * 动态绑定一个或多个 EditText（也可以是实现了 EditTextWrapper 的 View）
     */
    public void bindEditText(View... views) {
        if (views == null) {
            return;
        }
        for (View view : views) {
            EditText editText = resolveEditText(view);
            if (editText == null || mEditTexts.contains(editText)) {
                continue;
            }
            mEditTexts.add(editText);
            editText.addTextChangedListener(this);
            // 保持原逻辑：绑定时按当前内容重置一次光标/文本
            EditTextExtKt.setTextWithSelection(editText, editText.getText().toString());
        }
        checkState();
    }

    /**
     * 动态解绑一个或多个 EditText
     */
    public void unbindEditText(View... views) {
        if (views == null) {
            return;
        }
        for (View view : views) {
            EditText editText = resolveEditText(view);
            if (editText == null) {
                continue;
            }
            if (mEditTexts.remove(editText)) {
                editText.removeTextChangedListener(this);
            }
        }
        checkState();
    }

    /**
     * 解绑全部
     */
    public void unbindAll() {
        for (EditText et : mEditTexts) {
            et.removeTextChangedListener(this);
        }
        mEditTexts.clear();
        checkState();
    }

    @Override
    public void beforeTextChanged(CharSequence s, int start, int count, int after) {
    }

    @Override
    public void onTextChanged(CharSequence s, int start, int before, int count) {
    }

    @Override
    public void afterTextChanged(Editable s) {
        checkState();
    }

    private void checkState() {
        boolean hasEmpty = false;
        for (EditText et : mEditTexts) {
            if (TextUtils.isEmpty(et.getText().toString())) {
                hasEmpty = true;
                break;
            }
        }
        if (hasEmpty) {
            setAlpha(0.7F);
            setEnabled(false);
        } else {
            setAlpha(1.0F);
            setEnabled(true);
        }
    }

    /**
     * 视图销毁时记得调用，避免持有外部 EditText 引用导致内存泄漏
     */
    public void release() {
        unbindAll();
    }

    public interface EditTextWrapper {
        EditText getEditText();
    }
}