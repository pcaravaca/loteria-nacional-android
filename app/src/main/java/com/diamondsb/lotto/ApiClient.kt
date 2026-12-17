package com.diamondsb.lotto

import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

object ApiClient {

    private val sessionExpired = AtomicBoolean(false)

    /** Se activa cuando el backend rechaza el token (401). */
    var onSessionExpired: (() -> Unit)? = null

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val token = SessionStore.token
            val req = if (token.isNullOrBlank()) chain.request() else chain.request().newBuilder()
                .addHeader("Authorization", "Bearer $token")
                .build()
            val response = chain.proceed(req)

            val esLogin = req.url.encodedPath.endsWith("/auth/login")
            if (response.code == 401 && !esLogin && sessionExpired.compareAndSet(false, true)) {
                SessionStore.clear()
                onSessionExpired?.invoke()
            }
            response
        }
        .build()

    val api: LottoApi by lazy {
        Retrofit.Builder()
            .baseUrl(BuildConfig.LOTERIA_URL.trimEnd('/') + "/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(LottoApi::class.java)
    }

    /** Tras un login nuevo, permitir otra vez detectar un 401. */
    fun resetSessionExpired() {
        sessionExpired.set(false)
    }
}