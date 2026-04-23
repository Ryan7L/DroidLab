package com.ryan.wanandroid.model.model

data class UserProfileModel(
    val coinInfo: CoinInfoModel,
    val shareArticles: PageModel<ArticleModel>
)
