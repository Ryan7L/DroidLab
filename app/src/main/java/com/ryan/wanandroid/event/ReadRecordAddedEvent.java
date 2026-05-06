package com.ryan.wanandroid.event;

import com.ryan.wanandroid.model.entity.ReadHistoryEntity;
import com.ryan.wanandroid.model.entity.ReadingRecordEntity;

import io.reactivex.annotations.NonNull;

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
public class ReadRecordAddedEvent extends BaseEvent {
    private final ReadingRecordEntity readRecordModel;

    public ReadRecordAddedEvent(@NonNull ReadingRecordEntity readRecordModel) {
        this.readRecordModel = readRecordModel;
    }

    @NonNull
    public ReadingRecordEntity getReadRecordModel() {
        return readRecordModel;
    }
}
