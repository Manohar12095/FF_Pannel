package com.dripclient.app.util

/** Every failure the UI can show. No raw exceptions reach the UI (docs/ARCHITECTURE.md 10). */
sealed interface AppError {
    val code: String
    val logMessage: String

    data class Network(val log: String) : AppError {
        override val code: String get() = "NETWORK"
        override val logMessage: String get() = log
    }

    data class Timeout(val log: String) : AppError {
        override val code: String get() = "TIMEOUT"
        override val logMessage: String get() = log
    }

    data class Server(val status: Int, val log: String) : AppError {
        override val code: String get() = "SERVER"
        override val logMessage: String get() = log
    }

    data class Api(val apiCode: String, val log: String) : AppError {
        override val code: String get() = apiCode
        override val logMessage: String get() = log
    }

    data class Malformed(val log: String) : AppError {
        override val code: String get() = "MALFORMED"
        override val logMessage: String get() = log
    }
}

/** Small result type, so call sites cannot forget the failure branch. */
sealed interface AppResult<out T> {
    data class Ok<T>(val value: T) : AppResult<T>
    data class Err(val error: AppError) : AppResult<Nothing>
}
