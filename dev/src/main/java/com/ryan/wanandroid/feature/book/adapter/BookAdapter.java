package com.ryan.wanandroid.feature.book.adapter;

import androidx.annotation.NonNull;

import com.chad.library.adapter.base.BaseQuickAdapter;
import com.chad.library.adapter.base.BaseViewHolder;
import com.ryan.wanandroid.common.utils.ImageLoader;
import com.ryan.wanandroid.R;
import com.ryan.wanandroid.model.BookBean;

public class BookAdapter extends BaseQuickAdapter<BookBean, BaseViewHolder> {
    public BookAdapter() {
        super(R.layout.rv_item_book);
    }

    @Override
    protected void convert(@NonNull BaseViewHolder helper, @NonNull BookBean item) {
        ImageLoader.image(helper.getView(R.id.piv_img), item.getCover());
    }
}
