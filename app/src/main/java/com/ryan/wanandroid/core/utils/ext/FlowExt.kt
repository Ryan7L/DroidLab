package com.ryan.wanandroid.core.utils.ext

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

fun <T> Flow<T>.collectIn(scope: CoroutineScope, action: suspend (T) -> Unit) {
    scope.launch {
        collect { action(it) }
    }
}