package com.ryan.wanandroid.module.mine.adapter;

import android.text.Html;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.chad.library.adapter.base.BaseQuickAdapter;
import com.chad.library.adapter.base.BaseViewHolder;
import com.daimajia.swipe.SwipeLayout;
import com.ryan.wanandroid.R;
import com.ryan.wanandroid.module.main.model.CollectionLinkBean;

import java.util.ArrayList;
import java.util.List;

/**
 * @author CuiZhen
 * @date 2019/5/15
 * GitHub: https://github.com/goweii
 */
public class CollectionLinkAdapter extends BaseQuickAdapter<CollectionLinkBean, BaseViewHolder> {

    private final List<SwipeLayout> mUnCloseList = new ArrayList<>();

    public CollectionLinkAdapter() {
        super(R.layout.rv_item_collection_link);
    }

    public void closeAll(SwipeLayout layout) {
        for (SwipeLayout swipeLayout : mUnCloseList) {
            if (layout == swipeLayout) {
                continue;
            }
            if (swipeLayout.getOpenStatus() != SwipeLayout.Status.Open) {
                continue;
            }
            swipeLayout.close();
        }
    }

    public void updateWithDiff(List<CollectionLinkBean> newList) {
        DiffUtil.DiffResult diffResult = DiffUtil.calculateDiff(new DiffCallback(getData(), newList));
        getData().clear();
        getData().addAll(newList);
        diffResult.dispatchUpdatesTo(this);
    }

    @Override
    public void onAttachedToRecyclerView(RecyclerView recyclerView) {
        super.onAttachedToRecyclerView(recyclerView);
        recyclerView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                super.onScrollStateChanged(recyclerView, newState);
                if (newState == RecyclerView.SCROLL_STATE_DRAGGING) {
                    closeAll(null);
                }
            }

            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                super.onScrolled(recyclerView, dx, dy);
            }
        });
    }

    @Override
    protected void convert(BaseViewHolder helper, CollectionLinkBean item) {
        SwipeLayout sl = helper.getView(R.id.sl);

        if (sl.getTag(R.id.sl) == null) {
            sl.setTag(R.id.sl, true);
            sl.addSwipeListener(new SwipeLayout.SwipeListener() {
                @Override
                public void onStartOpen(SwipeLayout layout) {
                    closeAll(layout);
                }

                @Override
                public void onOpen(SwipeLayout layout) {
                    if (!mUnCloseList.contains(layout)) {
                        mUnCloseList.add(layout);
                    }
                }

                @Override
                public void onStartClose(SwipeLayout layout) {
                }

                @Override
                public void onClose(SwipeLayout layout) {
                    mUnCloseList.remove(layout);
                }

                @Override
                public void onUpdate(SwipeLayout layout, int leftOffset, int topOffset) {
                }

                @Override
                public void onHandRelease(SwipeLayout layout, float xvel, float yvel) {
                }
            });
        }

        helper.setText(R.id.tv_title, Html.fromHtml(item.getName()));
        helper.setText(R.id.tv_url, item.getLink());
        helper.addOnClickListener(R.id.rl_top, R.id.tv_delete, R.id.tv_edit, R.id.tv_open, R.id.tv_copy);
    }

    private static class DiffCallback extends DiffUtil.Callback {

        private final List<CollectionLinkBean> oldList;
        private final List<CollectionLinkBean> newList;

        DiffCallback(List<CollectionLinkBean> oldList, List<CollectionLinkBean> newList) {
            this.oldList = oldList;
            this.newList = newList;
        }

        @Override
        public int getOldListSize() {
            return oldList.size();
        }

        @Override
        public int getNewListSize() {
            return newList.size();
        }

        @Override
        public boolean areItemsTheSame(int oldPos, int newPos) {
            return oldList.get(oldPos).getId() == newList.get(newPos).getId();
        }

        @Override
        public boolean areContentsTheSame(int oldPos, int newPos) {
            CollectionLinkBean oldItem = oldList.get(oldPos);
            CollectionLinkBean newItem = newList.get(newPos);
            String oldName = oldItem.getName() == null ? "" : oldItem.getName();
            String oldLink = oldItem.getLink() == null ? "" : oldItem.getLink();
            String newName = newItem.getName() == null ? "" : newItem.getName();
            String newLink = newItem.getLink() == null ? "" : newItem.getLink();
            return oldName.equals(newName) && oldLink.equals(newLink);
        }
    }
}