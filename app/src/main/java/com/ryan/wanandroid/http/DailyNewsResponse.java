package com.ryan.wanandroid.http;

import com.ryan.wanandroid.model.dto.DailyNewsDto;
import com.ryan.wanandroid.model.model.DailyNewsModel;

import java.util.Collections;
import java.util.List;

import per.goweii.rxhttp.request.base.BaseResponse;

public class DailyNewsResponse implements BaseResponse<List<DailyNewsDto>> {
    private String status;
    private List<DailyNewsDto> data;
    private String msg;
    private String date;


    @Override
    public int getCode() {
        return Integer.parseInt(status);
    }

    @Override
    public void setCode(int code) {
        status = String.valueOf(code);
    }

    @Override
    public List<DailyNewsDto> getData() {
        return data;
    }

    @Override
    public void setData(List<DailyNewsDto> data) {
        this.data = data;
    }

    @Override
    public String getMsg() {
        return date;
    }

    @Override
    public void setMsg(String msg) {
        this.msg = msg;
    }
    public String getDate() {
        return date;
    }

    public void setDate(String date) {
        this.date = date;
    }
}
