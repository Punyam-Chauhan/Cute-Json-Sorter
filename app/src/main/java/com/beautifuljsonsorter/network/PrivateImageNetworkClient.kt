package com.beautifuljsonsorter.network

import android.annotation.SuppressLint
import android.graphics.BitmapFactory
import com.beautifuljsonsorter.data.model.AuthType
import com.beautifuljsonsorter.data.model.PrivateImageServerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Credentials
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

data class ImageTestResult(
    val success: Boolean,
    val resolvedUrl: String,
    val httpStatus: Int? = null,
    val latencyMs: Long = 0L,
    val contentType: String? = null,
    val byteSize: Int = 0,
    val imageWidth: Int? = null,
    val imageHeight: Int? = null,
    val previewBytes: ByteArray? = null,
    val message: String
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ImageTestResult) return false
        return success == other.success &&
            resolvedUrl == other.resolvedUrl &&
            httpStatus == other.httpStatus &&
            latencyMs == other.latencyMs &&
            contentType == other.contentType &&
            byteSize == other.byteSize &&
            imageWidth == other.imageWidth &&
            imageHeight == other.imageHeight &&
            (previewBytes contentEquals other.previewBytes) &&
            message == other.message
    }

    override fun hashCode(): Int {
        var result = success.hashCode()
        result = 31 * result + resolvedUrl.hashCode()
        result = 31 * result + (httpStatus ?: 0)
        result = 31 * result + latencyMs.hashCode()
        result = 31 * result + (contentType?.hashCode() ?: 0)
        result = 31 * result + byteSize
        result = 31 * result + (imageWidth ?: 0)
        result = 31 * result + (imageHeight ?: 0)
        result = 31 * result + (previewBytes?.contentHashCode() ?: 0)
        result = 31 * result + message.hashCode()
        return result
    }
}

class PrivateImageNetworkClient {

    private val currentConfig = AtomicReference(PrivateImageServerConfig())

    // Single shared OkHttp base client so dispatcher threads & socket connection pool are always reused
    private val plainClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val standardClient: OkHttpClient = buildClient(allowSelfSigned = false, configProvider = { currentConfig.get() })
    private val relaxedTlsClient: OkHttpClient = buildClient(allowSelfSigned = true, configProvider = { currentConfig.get() })

    val dynamicCallFactory: Call.Factory = Call.Factory { request ->
        val cfg = currentConfig.get()
        val client = if (cfg.allowSelfSignedCerts) relaxedTlsClient else standardClient
        client.newCall(request)
    }

    fun updateConfig(config: PrivateImageServerConfig) {
        currentConfig.set(config)
    }

    suspend fun testImageFetch(
        resolvedUrl: String,
        configOverride: PrivateImageServerConfig
    ): ImageTestResult = withContext(Dispatchers.IO) {
        if (resolvedUrl.startsWith("http://", ignoreCase = true) && !configOverride.allowCleartextHttp) {
            return@withContext ImageTestResult(
                success = false,
                resolvedUrl = resolvedUrl,
                message = "Cleartext HTTP is disabled in your settings."
            )
        }

        val tempClient = buildClient(
            allowSelfSigned = configOverride.allowSelfSignedCerts,
            configProvider = { configOverride }
        )

        val startedAt = System.nanoTime()
        runCatching {
            val request = Request.Builder()
                .url(resolvedUrl)
                .get()
                .build()
            tempClient.newCall(request).execute().use { response ->
                val elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt)
                val contentType = response.header("Content-Type")
                val bodyBytes = response.body?.bytes() ?: ByteArray(0)

                if (!response.isSuccessful) {
                    return@use ImageTestResult(
                        success = false,
                        resolvedUrl = resolvedUrl,
                        httpStatus = response.code,
                        latencyMs = elapsedMs,
                        contentType = contentType,
                        byteSize = bodyBytes.size,
                        message = "HTTP ${response.code} ${response.message}"
                    )
                }

                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bodyBytes, 0, bodyBytes.size, bounds)
                val validImage = bounds.outWidth > 0 && bounds.outHeight > 0

                if (!validImage) {
                    return@use ImageTestResult(
                        success = false,
                        resolvedUrl = resolvedUrl,
                        httpStatus = response.code,
                        latencyMs = elapsedMs,
                        contentType = contentType,
                        byteSize = bodyBytes.size,
                        message = "Server returned HTTP ${response.code}, but payload is not a valid image (${contentType ?: "unknown type"}). If using GitHub, make sure '/blob/' is rewritten to raw."
                    )
                }

                ImageTestResult(
                    success = true,
                    resolvedUrl = resolvedUrl,
                    httpStatus = response.code,
                    latencyMs = elapsedMs,
                    contentType = contentType,
                    byteSize = bodyBytes.size,
                    imageWidth = bounds.outWidth,
                    imageHeight = bounds.outHeight,
                    previewBytes = bodyBytes,
                    message = "Connected (${response.code} OK · ${bounds.outWidth}×${bounds.outHeight} · ${elapsedMs} ms)"
                )
            }
        }.getOrElse { error ->
            val elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt)
            ImageTestResult(
                success = false,
                resolvedUrl = resolvedUrl,
                latencyMs = elapsedMs,
                message = error.localizedMessage ?: error::class.java.simpleName
            )
        }
    }

    suspend fun fetchTextFromUrl(url: String, usePrivateAuth: Boolean): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cfg = currentConfig.get()
            if (url.startsWith("http://", ignoreCase = true) && !cfg.allowCleartextHttp) {
                error("Cleartext HTTP is blocked by settings.")
            }
            val client = if (usePrivateAuth) {
                if (cfg.allowSelfSignedCerts) relaxedTlsClient else standardClient
            } else {
                plainClient
            }
            val request = Request.Builder().url(url).get().build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("HTTP ${response.code} ${response.message}")
                }
                response.body?.string() ?: error("Empty response body")
            }
        }
    }

    private fun buildClient(
        allowSelfSigned: Boolean,
        configProvider: () -> PrivateImageServerConfig
    ): OkHttpClient {
        val builder = plainClient.newBuilder()
            .addInterceptor(createAuthInterceptor(configProvider))

        if (allowSelfSigned) {
            configureRelaxedTls(builder)
        }
        return builder.build()
    }

    private fun createAuthInterceptor(configProvider: () -> PrivateImageServerConfig): Interceptor {
        return Interceptor { chain ->
            val cfg = configProvider()
            val original = chain.request()
            val reqBuilder = original.newBuilder()

            when (cfg.authType) {
                AuthType.NONE -> Unit
                AuthType.BEARER_TOKEN -> {
                    val token = cfg.bearerToken.trim()
                    if (token.isNotEmpty() && original.header("Authorization") == null) {
                        reqBuilder.header("Authorization", "Bearer $token")
                    }
                }
                AuthType.BASIC_AUTH -> {
                    if ((cfg.basicUsername.isNotEmpty() || cfg.basicPassword.isNotEmpty()) &&
                        original.header("Authorization") == null
                    ) {
                        reqBuilder.header("Authorization", Credentials.basic(cfg.basicUsername, cfg.basicPassword))
                    }
                }
                AuthType.CUSTOM_HEADER -> {
                    val headerName = cfg.customHeaderName.trim()
                    val headerValue = cfg.customHeaderValue
                    if (headerName.isNotEmpty() && headerValue.isNotEmpty() && original.header(headerName) == null) {
                        reqBuilder.header(headerName, headerValue)
                    }
                }
            }

            chain.proceed(reqBuilder.build())
        }
    }

    @SuppressLint("CustomX509TrustManager", "TrustAllX509TrustManager")
    private fun configureRelaxedTls(builder: OkHttpClient.Builder) {
        val trustAllCert = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
        val sslContext = SSLContext.getInstance("TLS").apply {
            init(null, arrayOf<TrustManager>(trustAllCert), SecureRandom())
        }
        builder.sslSocketFactory(sslContext.socketFactory, trustAllCert)
        builder.hostnameVerifier(HostnameVerifier { _, _ -> true })
    }
}
