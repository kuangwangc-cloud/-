package com.example.ckwapp.data.network

import retrofit2.Call
import retrofit2.http.GET

/**
 * 青柚校园 - 资讯 API 接口
 *
 * 基础 URL：https://v.api.aa1.cn/api/
 */
interface CkwNewsService {

    /**
     * 获取校园资讯列表
     *
     * GET /api-wenan-campus/index.php
     * @return [Call] 包含 [CkwNewsResponse] 的 Retrofit 请求对象
     */
    @GET("api-wenan-campus/index.php")
    fun getCampusNews(): Call<CkwNewsResponse>
}
