package com.sonorastream.app.data.remote.radiobrowser

import com.sonorastream.app.BuildConfig
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

/**
 * Interceptor de producción para Radio Browser API:
 * 1. Inyecta el header `User-Agent` obligatorio por los términos de uso del servicio.
 * 2. Implementa failover transparente entre espejos del cluster (de1 -> at1 -> nl1)
 *    ante timeouts o errores 5xx sin romper la experiencia en vivo.
 */
class RadioBrowserInterceptor : Interceptor {

    private val mirrorHosts = listOf(
        "de1.api.radio-browser.info",
        "at1.api.radio-browser.info",
        "nl1.api.radio-browser.info"
    )

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val userAgent = "SonoraStream/${BuildConfig.VERSION_NAME} (Android; Media3)"

        var lastException: IOException? = null

        for ((index, host) in mirrorHosts.withIndex()) {
            val updatedUrl = originalRequest.url.newBuilder()
                .scheme("https")
                .host(host)
                .build()

            val requestWithHeaders = originalRequest.newBuilder()
                .url(updatedUrl)
                .header("User-Agent", userAgent)
                .header("Accept", "application/json")
                .build()

            try {
                val response = chain.proceed(requestWithHeaders)
                val isLastMirror = index == mirrorHosts.lastIndex

                // Si responde correctamente o es error 4xx (error de cliente), devolvemos de inmediato
                if (response.isSuccessful || response.code < 500 || isLastMirror) {
                    return response
                }

                // Cerramos el body para evitar fugas de sockets antes de rotar al siguiente mirror
                response.close()
            } catch (ioException: IOException) {
                lastException = ioException
                if (index == mirrorHosts.lastIndex) {
                    throw ioException
                }
            }
        }

        throw lastException ?: IOException("Todos los mirrors de Radio Browser no responden.")
    }
}
