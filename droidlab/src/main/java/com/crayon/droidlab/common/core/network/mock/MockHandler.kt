package com.crayon.droidlab.common.core.network.mock

import okhttp3.Request
import okhttp3.Response

interface MockHandler {

    fun match(request: Request): Boolean

    fun response(request: Request): Response
}
