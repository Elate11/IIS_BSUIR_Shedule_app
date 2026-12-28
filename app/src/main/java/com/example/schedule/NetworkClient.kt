package com.example.schedule

import android.content.Context
import android.content.SharedPreferences
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Production HTTP client singleton for IIS BSUIR API.
 * - Hardware-encrypted persistent Cookie Store backed by SecureAuthStorage (AES-256-GCM)
 * - Strict TLS (no cleartext traffic)
 * - Automatic bounded exponential backoff retry for transient GET failures (IOException / 502-504)
 * - Synchronized single-flight auto re-login on 401/403 (prevents login stampedes)
 */
object NetworkClient {

    private const val BASE_URL = "https://iis.bsuir.by/api/v1"
    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var initialized: Boolean = false

    private val cookieStore = mutableMapOf<String, MutableList<Cookie>>()
    private val reLoginLock = Any()

    @Volatile
    private var lastReLoginAtMs: Long = 0L

    fun init(context: Context) {
        val appCtx = context.applicationContext
        appContext = appCtx
        if (initialized) return
        synchronized(cookieStore) {
            if (initialized) return
            SecureAuthStorage.migrateLegacySecrets(appCtx)
            loadCookiesFromPrefsLocked(appCtx)
            initialized = true
        }
    }

    private fun loadCookiesFromPrefsLocked(ctx: Context) {
        try {
            val savedCookieString = SecureAuthStorage.getSavedCookies(ctx) ?: return
            val host = "iis.bsuir.by"
            val list = mutableListOf<Cookie>()
            savedCookieString.split("; ").forEach { pair ->
                val parts = pair.split("=", limit = 2)
                if (parts.size == 2 && parts[0].isNotBlank()) {
                    val cookie = Cookie.Builder()
                        .name(parts[0].trim())
                        .value(parts[1].trim())
                        .domain(host)
                        .path("/")
                        .secure()
                        .build()
                    list.add(cookie)
                }
            }
            if (list.isNotEmpty()) {
                cookieStore[host] = list
            }
        } catch (_: Exception) {
        }
    }

    private fun saveCookiesToPrefsLocked() {
        try {
            val ctx = appContext ?: return
            val hostCookies = cookieStore["iis.bsuir.by"] ?: emptyList()
            val cookieStr = hostCookies.joinToString("; ") { "${it.name}=${it.value}" }
            SecureAuthStorage.setSavedCookies(ctx, cookieStr.ifBlank { null })
        } catch (_: Exception) {
        }
    }

    private val cookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            val host = url.host
            synchronized(cookieStore) {
                val existing = cookieStore.getOrPut(host) { mutableListOf() }
                val newNames = cookies.map { it.name }.toSet()
                existing.removeAll { it.name in newNames }
                existing.addAll(cookies)
                saveCookiesToPrefsLocked()
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            synchronized(cookieStore) {
                return cookieStore[url.host]?.toList() ?: emptyList()
            }
        }
    }

    /**
     * Retries idempotent GET requests up to 2 times with exponential backoff (300ms, 900ms)
     * on transient network errors or 502/503/504 gateway responses.
     */
    private val transientRetryInterceptor = Interceptor { chain ->
        val request = chain.request()
        val isIdempotentGet = request.method.equals("GET", ignoreCase = true)
        if (!isIdempotentGet) {
            return@Interceptor chain.proceed(request)
        }

        var attempt = 0
        var lastException: IOException? = null
        val maxRetries = 2
        val backoffMs = longArrayOf(300L, 900L)

        while (attempt <= maxRetries) {
            try {
                val response = chain.proceed(request)
                if (response.code !in intArrayOf(502, 503, 504) || attempt == maxRetries) {
                    return@Interceptor response
                }
                response.close()
            } catch (ioe: IOException) {
                lastException = ioe
                if (attempt == maxRetries || chain.call().isCanceled()) {
                    throw ioe
                }
            }
            try {
                Thread.sleep(backoffMs[attempt.coerceAtMost(backoffMs.lastIndex)])
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                throw lastException ?: IOException("Request interrupted during retry")
            }
            attempt++
        }
        throw lastException ?: IOException("Request failed after retries")
    }

    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .cookieJar(cookieJar)
        .addInterceptor(transientRetryInterceptor)
        .connectionSpecs(
            listOf(
                ConnectionSpec.MODERN_TLS,
                ConnectionSpec.COMPATIBLE_TLS
            )
        )
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    /**
     * Build standard GET request. Cookies are automatically attached by CookieJar.
     * Uses FORCE_NETWORK so marks, gradebook, and omissions are always fresh.
     */
    fun buildGetRequest(url: String, manualToken: String? = null): Request {
        val builder = Request.Builder()
            .url(url)
            .cacheControl(CacheControl.FORCE_NETWORK)
            .addHeader("User-Agent", USER_AGENT)
            .addHeader("Accept", "application/json, text/plain, */*")
            .addHeader("Cache-Control", "no-cache, no-store, must-revalidate")
            .addHeader("Pragma", "no-cache")
            .get()

        if (!manualToken.isNullOrBlank()) {
            builder.addHeader("Cookie", manualToken)
        }
        return builder.build()
    }

    /**
     * Execute request with synchronized single-flight auto re-login on 401/403.
     * Callers MUST close the returned Response (e.g. via `.use { ... }`).
     */
    fun executeWithAuth(request: Request, context: Context): Response {
        init(context)
        val firstResponse = client.newCall(request).execute()

        if (firstResponse.code != 401 && firstResponse.code != 403) {
            return firstResponse
        }

        val prefs = context.applicationContext.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        val username = prefs.getString("gradebook_number", null) ?: prefs.getString("gradebook", null)
        val password = SecureAuthStorage.getSavedPassword(context)

        if (username.isNullOrBlank() || password.isNullOrBlank()) {
            return firstResponse
        }

        val tokenBeforeLock = SecureAuthStorage.getAuthToken(context)
        val reLoginSucceeded = synchronized(reLoginLock) {
            val now = System.currentTimeMillis()
            val currentToken = SecureAuthStorage.getAuthToken(context)
            // Another thread already refreshed credentials within the last 5 seconds
            if (currentToken.isNotBlank() && currentToken != tokenBeforeLock && now - lastReLoginAtMs < 5_000L) {
                true
            } else {
                val ok = login(username, password, prefs)
                if (ok) {
                    lastReLoginAtMs = System.currentTimeMillis()
                }
                ok
            }
        }

        if (!reLoginSucceeded) {
            return firstResponse
        }

        firstResponse.close()
        val freshToken = SecureAuthStorage.getAuthToken(context)
        val rebuilt = request.newBuilder().apply {
            removeHeader("Cookie")
            if (freshToken.isNotBlank()) {
                addHeader("Cookie", freshToken)
            }
        }.build()
        return client.newCall(rebuilt).execute()
    }

    /**
     * Authenticate with iis.bsuir.by and store credentials/tokens exclusively in SecureAuthStorage.
     */
    fun login(username: String, password: String, prefs: SharedPreferences): Boolean {
        val json = JSONObject().apply {
            put("username", username.trim())
            put("password", password)
        }
        val mediaType = "application/json; charset=utf-8".toMediaTypeOrNull()
        val body = json.toString().toRequestBody(mediaType)
        val request = Request.Builder()
            .url("$BASE_URL/auth/login")
            .addHeader("User-Agent", USER_AGENT)
            .addHeader("Accept", "application/json, text/plain, */*")
            .post(body)
            .build()

        return try {
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val responseBody = response.body?.string()
                    var extractedToken = ""

                    val cookies = response.headers("Set-Cookie")
                    for (cookie in cookies) {
                        if (cookie.contains("SESSION") || cookie.contains("JSESSIONID") ||
                            cookie.contains("jwt") || cookie.contains("token")
                        ) {
                            extractedToken = cookie.substringBefore(";")
                            break
                        }
                    }
                    if (extractedToken.isEmpty()) extractedToken = responseBody ?: ""

                    if (responseBody != null) {
                        appContext?.let { ctx ->
                            SecureAuthStorage.setSavedPassword(ctx, password)
                            SecureAuthStorage.setAuthToken(ctx, extractedToken)
                        }
                        try {
                            val respJson = JSONObject(responseBody)
                            prefs.edit()
                                .remove("auth_token")
                                .remove("saved_password")
                                .putString("login_fio", respJson.optString("fio"))
                                .putString("login_group", respJson.optString("group"))
                                .putString("login_photo", respJson.optString("photoUrl"))
                                .putString("gradebook_number", username.trim())
                                .apply()
                        } catch (_: Exception) {
                            prefs.edit()
                                .remove("auth_token")
                                .remove("saved_password")
                                .putString("gradebook_number", username.trim())
                                .apply()
                        }
                    }
                    true
                } else {
                    false
                }
            }
        } catch (_: Exception) {
            false
        }
    }

    fun clearCookies(context: Context? = null) {
        synchronized(cookieStore) {
            cookieStore.clear()
            initialized = false
        }
        val ctx = context ?: appContext
        ctx?.let { SecureAuthStorage.clearAll(it) }
    }
}
