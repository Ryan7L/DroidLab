package com.ryan.dev.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class ReaderRuleModel(
    val platform: String,
    val domain: String,
    val regex: String
)
