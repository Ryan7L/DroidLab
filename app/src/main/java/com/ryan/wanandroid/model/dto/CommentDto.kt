package com.ryan.wanandroid.model.dto

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 *      {
 *         "anonymous": 0,
 *         "appendForContent": 0,
 *         "articleId": 26578,
 *         "canEdit": true,
 *         "content": "\u003Cp\u003E尽管这个问题挺沙雕，那我也是运行看了看，确实有一些疑惑，主要是在对应的.name上，如果我们没有继承ParentJava，那么对应的kotlin会调用getName方法的形式调用，而如果继承了Parent，这里反编译后能看到他是通过.name的形式调用的，而同时我们也知道属性同名是会被覆盖的，这里出现的问题就是public name，结果被private name覆盖了。（这原则上是不行的，你可以尝试用java写写看），而Kotlin这个地方没有这方面检查，反而调用的时候还直接替换成了.name调用了。站在我的视角理解，我觉得这是有问题的，可能Kotlin自己也清楚？所以提供了JVMField来告诉你，如果你出现了这种继承覆盖什么的，你给我用他保证在这种继承关系上不要出问题。\u003C/p\u003E",
 *         "contentMd": "尽管这个问题挺沙雕，那我也是运行看了看，确实有一些疑惑，主要是在对应的.name上，如果我们没有继承ParentJava，那么对应的kotlin会调用getName方法的形式调用，而如果继承了Parent，这里反编译后能看到他是通过.name的形式调用的，而同时我们也知道属性同名是会被覆盖的，这里出现的问题就是public name，结果被private name覆盖了。（这原则上是不行的，你可以尝试用java写写看），而Kotlin这个地方没有这方面检查，反而调用的时候还直接替换成了.name调用了。站在我的视角理解，我觉得这是有问题的，可能Kotlin自己也清楚？所以提供了JVMField来告诉你，如果你出现了这种继承覆盖什么的，你给我用他保证在这种继承关系上不要出问题。",
 *         "id": 2783,
 *         "niceDate": "2023-06-08 15:55",
 *         "publishDate": 1686210945000,
 *         "replyCommentId": 0,
 *         "replyComments": [],
 *         "rootCommentId": 0,
 *         "status": 0,
 *         "toUserId": 0,
 *         "toUserName": "",
 *         "userId": 142332,
 *         "userName": "lucidreamiss",
 *         "zan": 6
 *      }
 *
 */

@Serializable
data class CommentDto(
    val anonymous: Int,
    val appendForContent: Int,
    val articleId: Int,
    val canEdit: Boolean,
    val content: String,
    val contentMd: String,
    val id: Int,
    val niceDate: String,
    val publishDate: Long,
    val replyCommentId: Int,
    val replyComments: List<JsonElement>,
    val rootCommentId:Int,
    val status:Int,
    val toUserId:Int,
    val toUserName: String,
    val userId: String,
    val zan: Int
)
