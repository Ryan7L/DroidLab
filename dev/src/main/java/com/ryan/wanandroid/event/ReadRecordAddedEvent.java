package com.ryan.wanandroid.event;

import com.ryan.wanandroid.domain.model.ReadingRecordModel;

import io.reactivex.annotations.NonNull;

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
public class ReadRecordAddedEvent extends BaseEvent {
    private final ReadingRecordModel readRecordModel;

    public ReadRecordAddedEvent(@NonNull ReadingRecordModel readRecordModel) {
        this.readRecordModel = readRecordModel;
    }

    @NonNull
    public ReadingRecordModel getReadRecordModel() {
        return readRecordModel;
    }
}
