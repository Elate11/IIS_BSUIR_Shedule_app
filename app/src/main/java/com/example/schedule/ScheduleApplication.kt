package com.example.schedule

import android.app.Application
import android.content.Context
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.imageLoader
import coil.memory.MemoryCache
import coil.request.CachePolicy
import coil.request.ImageRequest
import java.io.File
import java.util.Collections

class ScheduleApplication : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        CrashGuard.install(this)
        NetworkClient.init(this)
        BsuirApi.initCache(this)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .okHttpClient { NetworkClient.client }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(filesDir, "avatar_image_cache"))
                    .maxSizeBytes(64L * 1024 * 1024)
                    .build()
            }
            // iis.bsuir.by photo endpoints may omit or disable HTTP cache headers;
            // keep avatars cached on disk and in memory across sessions.
            .respectCacheHeaders(false)
            .diskCachePolicy(CachePolicy.ENABLED)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .networkCachePolicy(CachePolicy.ENABLED)
            .crossfade(true)
            .build()
    }
}

object TeacherAvatarCache {
    private val prefetchedUrls = Collections.synchronizedSet(mutableSetOf<String>())

    fun normalizeUrl(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isBlank() || trimmed.endsWith("/photo/")) return null
        return trimmed
    }

    fun avatarRequest(context: Context, url: String, sizePx: Int = 256): ImageRequest {
        return ImageRequest.Builder(context)
            .data(url)
            .size(sizePx)
            .diskCacheKey(url)
            .memoryCacheKey(url)
            .diskCachePolicy(CachePolicy.ENABLED)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .networkCachePolicy(CachePolicy.ENABLED)
            .crossfade(true)
            .build()
    }

    fun prefetch(context: Context, urls: Collection<String>) {
        if (urls.isEmpty()) return
        val appContext = context.applicationContext
        val loader = appContext.imageLoader
        for (raw in urls) {
            val url = normalizeUrl(raw) ?: continue
            if (prefetchedUrls.add(url)) {
                loader.enqueue(avatarRequest(appContext, url))
            }
        }
    }

    fun getCacheSizeBytes(context: Context): Long {
        val dir = File(context.applicationContext.filesDir, "avatar_image_cache")
        return try {
            dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        } catch (_: Exception) {
            0L
        }
    }

    fun clearCache(context: Context) {
        prefetchedUrls.clear()
        try {
            val loader = context.applicationContext.imageLoader
            loader.memoryCache?.clear()
            loader.diskCache?.clear()
        } catch (_: Exception) {
        }
    }
}
