package com.sonorastream.app.domain.common

/**
 * Contenedor algebraico tipado para propagar resultados de red o persistencia
 * hacia la capa de presentación sin exponer excepciones no controladas.
 */
sealed interface AppResult<out T> {

    data class Success<out T>(val data: T) : AppResult<T>

    data class Error(
        val message: String,
        val cause: Throwable? = null
    ) : AppResult<Nothing>
}

inline fun <T, R> AppResult<T>.map(transform: (T) -> R): AppResult<R> = when (this) {
    is AppResult.Success -> AppResult.Success(transform(data))
    is AppResult.Error -> this
}

inline fun <T> AppResult<T>.getOrDefault(defaultValue: T): T = when (this) {
    is AppResult.Success -> data
    is AppResult.Error -> defaultValue
}
