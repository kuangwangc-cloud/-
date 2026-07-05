package com.example.ckwapp.data.network

import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * ============================================================================
 * 青柚校园 - Retrofit 网络请求单例
 *
 * 基础 URL：https://v.api.aa1.cn/api/
 *
 * 使用方式：
 *   val newsService = CkwRetrofitClient.newsService
 *   newsService.getCampusNews().enqueue(...)
 * ============================================================================
 */
object CkwRetrofitClient {

    /** 校园资讯接口基础地址 */
    private const val BASE_URL = "https://v.api.aa1.cn/api/"

    /** 连接超时时间（秒） */
    private const val CONNECT_TIMEOUT = 15L

    /** 读取超时时间（秒） */
    private const val READ_TIMEOUT = 15L

    // ==================== OkHttpClient（懒加载） ====================

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(CONNECT_TIMEOUT, TimeUnit.SECONDS)
            .readTimeout(READ_TIMEOUT, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)                          // 自动重连
            .addInterceptor(loggingInterceptor)                      // 日志拦截器
            .build()
    }

    /**
     * HTTP 日志拦截器
     * Debug 模式下打印请求/响应 Headers + Body
     */
    private val loggingInterceptor: HttpLoggingInterceptor by lazy {
        HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }
    }

    // ==================== Retrofit 实例 ====================

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())      // Gson 解析
            .build()
    }

    // ==================== API 接口实例 ====================

    /** 校园资讯 API 服务 */
    val newsService: CkwNewsService by lazy {
        retrofit.create(CkwNewsService::class.java)
    }
}
