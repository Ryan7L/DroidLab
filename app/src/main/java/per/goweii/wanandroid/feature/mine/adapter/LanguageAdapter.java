package per.goweii.wanandroid.feature.mine.adapter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.chad.library.adapter.base.BaseQuickAdapter;
import com.chad.library.adapter.base.BaseViewHolder;

import java.util.Locale;

import per.goweii.wanandroid.core.l10n.L10nManager;
import per.goweii.wanandroid.R;

public class LanguageAdapter extends BaseQuickAdapter<Locale, BaseViewHolder> {
    @Nullable
    private final Locale mAppLocale;
    @Nullable
    private final Locale mSysLocale;

    public LanguageAdapter(@Nullable Locale appLocale, @Nullable Locale sysLocale) {
        super(R.layout.rv_item_language);
        this.mAppLocale = appLocale;
        this.mSysLocale = sysLocale;
    }

    @Override
    protected void convert(@NonNull BaseViewHolder helper, @Nullable Locale item) {
        if (item == null) {
            helper.setText(R.id.tv_title, R.string.follow_the_system);
            if (mSysLocale == null) {
                helper.setVisible(R.id.tv_subtitle, false);
            } else {
                helper.setVisible(R.id.tv_subtitle, true);
                helper.setText(R.id.tv_subtitle, L10nManager.getNativeDisplayName(mSysLocale));
            }
            helper.setVisible(R.id.iv_checked, mAppLocale == null);
        } else {
            helper.setText(R.id.tv_title, L10nManager.getDisplayName(item));
            helper.setText(R.id.tv_subtitle, L10nManager.getNativeDisplayName(item));
            helper.setVisible(R.id.iv_checked, L10nManager.isSameLocale(item, mAppLocale));
        }
    }
}
