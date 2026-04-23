package com.ryan.wanandroid.event;

import com.ryan.wanandroid.model.model.MessageModel;

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
public class MessageDeleteEvent extends BaseEvent {

    private MessageModel bean;

    public static void post(MessageModel bean) {
        new MessageDeleteEvent(bean).post();
    }

    private MessageDeleteEvent(MessageModel bean) {
        this.bean = bean;
    }

    public MessageModel getMessageBean() {
        return bean;
    }
}
