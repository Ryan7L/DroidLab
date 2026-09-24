package com.ryan.dev.common.network.cookie

import okhttp3.Cookie

interface CookiePersistor {
    fun loadAll(): List<Cookie>
    fun saveAll(cookies: List<Cookie>)
    fun clear()
}
