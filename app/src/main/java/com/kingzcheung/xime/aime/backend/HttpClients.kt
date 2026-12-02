package com.kingzcheung.xime.aime.backend

import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/** 全进程共用一个 OkHttpClient（连接池复用，配合 prewarm 降低首字延迟）。 */
object HttpClients {
    val shared: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }
}
