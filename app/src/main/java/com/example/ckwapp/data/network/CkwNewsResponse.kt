package com.example.ckwapp.data.network

import com.google.gson.annotations.SerializedName

/**
 * 青柚校园 - 校园资讯接口通用响应体
 *
 * 接口地址：https://v.api.aa1.cn/api/api-wenan-campus/index.php
 */
data class CkwNewsResponse(

    /** 状态码（200 = 成功） */
    @SerializedName("code")
    val code: Int = 0,

    /** 提示信息 */
    @SerializedName("msg")
    val msg: String? = null,

    /** 资讯列表 */
    @SerializedName("data")
    val data: List<CkwNewsItem>? = null

) {
    /** 是否请求成功 */
    val isSuccess: Boolean get() = code == 200
}

/**
 * 青柚校园 - 单条校园资讯
 */
data class CkwNewsItem(

    /** 资讯唯一标识 */
    @SerializedName("aa")
    val id: String? = null,

    /** 标题 */
    @SerializedName("title")
    val title: String? = null,

    /** 副标题 */
    @SerializedName("title2")
    val subtitle: String? = null,

    /** 正文内容 */
    @SerializedName("content")
    val content: String? = null,

    /** 分类/类型 */
    @SerializedName("type")
    val type: String? = null,

    /** 发布时间 */
    @SerializedName("time")
    val time: String? = null,

    /** 封面图片URL */
    @SerializedName("cover")
    val coverUrl: String? = null
)
