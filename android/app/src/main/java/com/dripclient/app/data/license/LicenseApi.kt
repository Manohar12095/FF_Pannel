package com.dripclient.app.data.license

import com.dripclient.app.util.AppError
import com.dripclient.app.util.AppResult
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

/**
 * Thin client for the public license API (docs/BACKEND_API.md 4).
 * Blocking; call it from Dispatchers.IO. Every call has a 10 s timeout and a typed error.
 */
class LicenseApi(
    private val baseUrl: String,
    private val client: OkHttpClient = defaultClient(),
    private val json: Json = DEFAULT_JSON,
) {
    fun activate(body: LicenseRequestDto): AppResult<LicenseResponseDto> = postJson(
        path = "/license/activate",
        payload = json.encodeToString(LicenseRequestDto.serializer(), body),
        deserializer = LicenseResponseDto.serializer(),
    )

    fun validate(body: LicenseRequestDto): AppResult<LicenseResponseDto> = postJson(
        path = "/license/validate",
        payload = json.encodeToString(LicenseRequestDto.serializer(), body),
        deserializer = LicenseResponseDto.serializer(),
    )

    fun deactivate(body: DeactivateRequestDto): AppResult<Unit> = postUnit(
        path = "/license/deactivate",
        payload = json.encodeToString(DeactivateRequestDto.serializer(), body),
    )

    fun appConfig(): AppResult<AppConfigDto> = execute(
        request = Request.Builder().url(url("/app/config")).get().build(),
        deserializer = AppConfigDto.serializer(),
    )

    // ---------------------------------------------------------------- plumbing

    private fun url(path: String): String = "${baseUrl.trimEnd('/')}$path"

    private fun <T> postJson(
        path: String,
        payload: String,
        deserializer: DeserializationStrategy<T>,
    ): AppResult<T> = execute(
        request = Request.Builder()
            .url(url(path))
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build(),
        deserializer = deserializer,
    )

    private fun postUnit(path: String, payload: String): AppResult<Unit> = try {
        client.newCall(
            Request.Builder()
                .url(url(path))
                .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                .build(),
        ).execute().use { response ->
            if (response.isSuccessful) {
                AppResult.Ok(Unit)
            } else {
                AppResult.Err(errorFrom(response.code, response.body?.string()))
            }
        }
    } catch (timeout: SocketTimeoutException) {
        AppResult.Err(AppError.Timeout(timeout.message ?: "timeout"))
    } catch (io: IOException) {
        AppResult.Err(AppError.Network(io.message ?: "network"))
    }

    private fun <T> execute(request: Request, deserializer: DeserializationStrategy<T>): AppResult<T> = try {
        client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                AppResult.Err(errorFrom(response.code, text))
            } else {
                val decoded = try {
                    json.decodeFromString(deserializer, text)
                } catch (error: Exception) {
                    null
                }
                if (decoded == null) {
                    AppResult.Err(AppError.Malformed("unparseable success body"))
                } else {
                    AppResult.Ok(decoded)
                }
            }
        }
    } catch (timeout: SocketTimeoutException) {
        AppResult.Err(AppError.Timeout(timeout.message ?: "timeout"))
    } catch (io: IOException) {
        AppResult.Err(AppError.Network(io.message ?: "network"))
    }

    private fun errorFrom(status: Int, body: String?): AppError {
        val apiCode = body?.let {
            try {
                json.decodeFromString(ApiErrorEnvelope.serializer(), it).error.code
            } catch (_: Exception) {
                null
            }
        }
        val known = LicenseErrorCode.fromApiCode(apiCode)
        return if (known != null) {
            AppError.Api(known.code, "http $status $apiCode")
        } else {
            AppError.Server(status, "http $status")
        }
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        val DEFAULT_JSON: Json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .callTimeout(10, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build()
    }
}
