package com.ryan.droidlab.core.utils.ext

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

fun <T> StateFlow<T>.collectIn(scope: CoroutineScope, action: suspend (T) -> Unit) {
    scope.launch {
        collect { action(it) }
    }
}
fun <T> SharedFlow<T>.collectIn(scope: CoroutineScope, action: suspend (T) -> Unit) {
    scope.launch {
        collect { action(it) }
    }
}