package com.crayon.droidlab.data.remote.repository

import com.crayon.droidlab.common.network.token.TokenManager
import com.crayon.droidlab.data.remote.api.PoetryApi
import com.crayon.droidlab.data.remote.dto.SentenceDataDto
import com.crayon.droidlab.data.remote.response.PoetryResponse

/**
 * 诗词 API 数据仓库
 *
 * 封装 Token 获取逻辑，调用方无需关心 Token 生命周期：
 * 1. 首次调用任何方法时，自动获取 Token 并持久化
 * 2. 后续调用直接使用本地 Token
 */
class PoetryRepository(
    private val poetryApi: PoetryApi,
    private val tokenManager: TokenManager
) {
    /**
     * 获取随机古诗词句子
     *
     * 首次调用会自动获取 Token，之后直接复用本地 Token。
     */
    suspend fun getSentence(): PoetryResponse<SentenceDataDto> {
        tokenManager.getOrFetchToken(TOKEN_NAME)
        return poetryApi.getSentence()
    }

    companion object {
        const val TOKEN_NAME = "poetry"
    }
}
