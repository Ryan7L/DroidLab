package com.ryan.droidlab.model.model

import kotlinx.serialization.Serializable

@Serializable
data class CoinRecordModel(val count: Int,
                           val desc: String,) {
}