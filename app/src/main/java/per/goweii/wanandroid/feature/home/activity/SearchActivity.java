package per.goweii.wanandroid.feature.home.activity;

import android.content.Context;
import android.content.Intent;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import per.goweii.actionbarex.common.ActionIconView;
import per.goweii.core.base.BaseActivity;
import per.goweii.core.base.BasePresenter;
import per.goweii.core.mvp.MvpPresenter;
import per.goweii.core.util.EditTextUtils;
import per.goweii.core.util.InputMethodUtils;
import per.goweii.wanandroid.R;
import per.goweii.wanandroid.databinding.ActivitySearchBinding;
import per.goweii.wanandroid.feature.home.fragment.SearchHistoryFragment;
import per.goweii.wanandroid.feature.home.fragment.SearchResultFragment;

/**
 * @author CuiZhen
 * @date 2019/5/18
 * GitHub: https://github.com/goweii
 */
public class SearchActivity extends BaseActivity<BasePresenter, ActivitySearchBinding> {

    private SearchHistoryFragment mSearchHistoryFragment;
    private SearchResultFragment mSearchResultFragment;
    private FragmentManager mFragmentManager;
    private EditText mEtSearch;

    private boolean mIsResultPage = false;

    public static void start(Context context) {
        Intent intent = new Intent(context, SearchActivity.class);
        context.startActivity(intent);
    }

    @Nullable
    @Override
    protected ActivitySearchBinding initViewBinding(@NonNull LayoutInflater inflater) {
        return ActivitySearchBinding.inflate(inflater);
    }

    @Nullable
    @Override
    protected BasePresenter initPresenter() {
        return null;
    }

    @Override
    protected void initView() {
        ActionIconView aivBack = binding.ab.getView(R.id.aiv_back);
        ActionIconView aivSearch = binding.ab.getView(R.id.aiv_search);
        ActionIconView aivClear = binding.ab.getView(R.id.aiv_clear);
        mEtSearch = binding.ab.getView(R.id.et_search);
        aivBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (mIsResultPage) {
                    showHistoryFragment();
                } else {
                    finish();
                }
            }
        });
        aivSearch.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String key = mEtSearch.getText().toString();
                search(key);
            }
        });
        aivClear.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mEtSearch.setText("");
                InputMethodUtils.hide(mEtSearch);
                mEtSearch.clearFocus();
            }
        });
        mEtSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                String key = mEtSearch.getText().toString();
                if (TextUtils.isEmpty(key)) {
                    aivClear.setVisibility(View.INVISIBLE);
                    showHistoryFragment();
                    mSearchResultFragment.clear();
                } else {
                    aivClear.setVisibility(View.VISIBLE);
                }
            }
        });
        mEtSearch.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if ((actionId == EditorInfo.IME_ACTION_SEARCH)) {
                    String key = mEtSearch.getText().toString();
                    search(key);
                    return true;
                }
                return false;
            }
        });
        mFragmentManager = getSupportFragmentManager();
        FragmentTransaction transaction = mFragmentManager.beginTransaction();
        Fragment searchHistoryFragment = mFragmentManager.findFragmentByTag(SearchHistoryFragment.class.getName());
        if (searchHistoryFragment == null) {
            mSearchHistoryFragment = SearchHistoryFragment.create();
            transaction.add(R.id.fl, mSearchHistoryFragment, SearchHistoryFragment.class.getName());
        } else {
            mSearchHistoryFragment = (SearchHistoryFragment) searchHistoryFragment;
        }
        Fragment searchResultFragment = mFragmentManager.findFragmentByTag(SearchResultFragment.class.getName());
        if (searchResultFragment == null) {
            mSearchResultFragment = SearchResultFragment.create();
            transaction.add(R.id.fl, mSearchResultFragment, SearchResultFragment.class.getName());
        } else {
            mSearchResultFragment = (SearchResultFragment) searchResultFragment;
        }
        transaction.show(mSearchHistoryFragment);
        transaction.hide(mSearchResultFragment);
        transaction.commit();
    }

    @Override
    protected void loadData() {
    }

    @Override
    public void onBackPressed() {
        if (mIsResultPage) {
            showHistoryFragment();
        } else {
            super.onBackPressed();
        }
    }

    public void search(String key) {
        InputMethodUtils.hide(mEtSearch);
        mEtSearch.clearFocus();
        if (TextUtils.isEmpty(key)) {
            showHistoryFragment();
            mSearchResultFragment.clear();
        } else {
            EditTextUtils.setTextWithSelection(mEtSearch, key);
            showResultFragment();
            mSearchHistoryFragment.addHistory(key);
            mSearchResultFragment.search(key);
        }
    }

    private void showHistoryFragment() {
        if (!mIsResultPage) return;
        mIsResultPage = false;
        FragmentTransaction t = mFragmentManager.beginTransaction();
        t.hide(mSearchResultFragment);
        t.show(mSearchHistoryFragment);
        t.commit();
    }

    private void showResultFragment() {
        if (mIsResultPage) return;
        mIsResultPage = true;
        FragmentTransaction t = mFragmentManager.beginTransaction();
        t.hide(mSearchHistoryFragment);
        t.show(mSearchResultFragment);
        t.commit();
    }
}
