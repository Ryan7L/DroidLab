package com.ryan.devdroid.model.model

data class UserProfileModel(
    val coinInfo: CoinInfoModel,
    val shareArticles: PageModel<ArticleModel>
)
