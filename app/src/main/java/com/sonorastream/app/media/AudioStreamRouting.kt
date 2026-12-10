package com.sonorastream.app.media

import java.util.Locale

enum class DataSourceRoute {
    LOCAL_FILE,
    OFFLINE_DOWNLOAD,
    VOD_CACHE,
    LIVE_HTTP,
    PLATFORM_CONTENT
}

/**
 * Clasificador puro y determinista para enrutar URI y DataSpec en Media3 sin riesgos
 * de enviar file:// hacia OkHttp ni radios infinitas hacia SimpleCache.
 */
object AudioStreamRouting {

    fun resolveRoute(
        scheme: String?,
        path: String?,
        cacheKey: String?,
        hasCompletedOfflineFile: Boolean
    ): DataSourceRoute {
        val normalizedScheme = scheme?.lowercase(Locale.ROOT)?.trim()
        val hasKey = !cacheKey.isNullOrEmpty()

        return when {
            normalizedScheme == "file" || (normalizedScheme == null && path?.startsWith("/") == true) -> {
                DataSourceRoute.LOCAL_FILE
            }
            normalizedScheme == "content" ||
                normalizedScheme == "android.resource" ||
                normalizedScheme == "asset" -> {
                DataSourceRoute.PLATFORM_CONTENT
            }
            hasCompletedOfflineFile -> {
                DataSourceRoute.OFFLINE_DOWNLOAD
            }
            (normalizedScheme == "http" || normalizedScheme == "https") && hasKey -> {
                DataSourceRoute.VOD_CACHE
            }
            normalizedScheme == "http" || normalizedScheme == "https" -> {
                DataSourceRoute.LIVE_HTTP
            }
            else -> DataSourceRoute.PLATFORM_CONTENT
        }
    }
}
