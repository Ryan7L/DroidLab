package com.crayon.droidlab.common.core.network.mock

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody

object MockResponse {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    fun success(request: Request, body: String, code: Int = 200): Response {
        return Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("OK")
            .header("Content-Type", "application/json")
            .body(body.toResponseBody(jsonMediaType))
            .build()
    }

    fun error(request: Request, code: Int, body: String = ""): Response {
        return Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("Mock Error")
            .header("Content-Type", "application/json")
            .body(body.toResponseBody(jsonMediaType))
            .build()
    }
}
