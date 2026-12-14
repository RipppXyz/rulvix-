package com.rulvix

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.allowHardware
import coil3.request.bitmapConfig
import coil3.request.crossfade
import com.rulvix.app.plugin.PluginRepositoryService
import com.rulvix.core.network.DohDns
import com.rulvix.core.registry.PluginRegistry
import com.rulvix.core.util.AppSessionManager
import com.rulvix.data.preferences.PreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import okio.Path.Companion.toOkioPath
import java.util.concurrent.TimeUnit

/** Minimum gap between retries after a failed automatic plugin sync (it never re-runs hourly). */
private const val PLUGIN_AUTO_SYNC_INTERVAL_MS = 10L * 60L * 1000L

class EuthopiarApp : Application(), SingletonImageLoader.Factory {
    override fun onCreate() {
        super.onCreate()
        com.rulvix.ui.util.CrashReporter.install(this)
        val prefs = getSharedPreferences("euthopiar_session", Context.MODE_PRIVATE)
        val lastIndex = prefs.getInt("launch_session_index", 0)
        val nextIndex = lastIndex + 1
        prefs.edit().putInt("launch_session_index", nextIndex).apply()
        AppSessionManager.initialize(nextIndex)

        // Initialize 50MB HTTP disk cache and connection pool immediately
        DohDns.initHttpCache(cacheDir)
        com.rulvix.core.util.TmdbBridge.initDiskCache(cacheDir)
        com.rulvix.core.util.TmdbBridge.configureStaticCatalog(com.rulvix.core.BuildConfig.STATIC_CATALOG_BASE_URL)

        com.rulvix.data.notifications.ReleaseNotifications.load(this)
        try { com.rulvix.data.notifications.ReleaseCheckWorker.schedule(this) } catch (_: Throwable) { }

        // Immediately warm DNS in parallel for all critical media, poster CDN, and metadata hosts
        // BEFORE any UI, catalog, or Coil image requests fire!
        DohDns.DEFAULT.prefetch(
            "image.tmdb.org",
            "api.themoviedb.org",
            "graphql.anilist.co"
        )

        // Synchronously initialize JsPluginStorage, AddonRepository, and P2P engine instances
        com.rulvix.core.js.JsPluginStorage.getInstance(this)
        com.rulvix.core.addons.AddonRepository.getInstance(this)
        com.rulvix.core.p2p.P2pStreamingEngine.initialize(this)
        com.rulvix.core.p2p.P2pSettingsRepository.initialize(this)
        com.rulvix.core.browser.HeadlessWebResolver.getInstance(this)
        com.rulvix.data.tv.TvCompanionManager.getInstance(this)

        val appScope = CoroutineScope(Dispatchers.IO)

        // Critical startup path: initialize plugins & restore active provider immediately
        appScope.launch {
            try {
                com.rulvix.core.js.JsPluginStorage.getInstance(this@EuthopiarApp).initialize()
                com.rulvix.core.addons.AddonRepository.getInstance(this@EuthopiarApp).initialize()
            } catch (_: Exception) {}

            try {
                val savedProvider = PreferencesRepository.getInstance(this@EuthopiarApp).activeProvider.first()
                if (savedProvider.isNotBlank()) {
                    PluginRegistry.Default.setActivePlugin(savedProvider)
                }
            } catch (_: Exception) {}

            try {
                PluginRepositoryService.getInstance(this@EuthopiarApp).initializePlugins()
            } catch (_: Exception) {}

            try {
                val prefsRepo = PreferencesRepository.getInstance(this@EuthopiarApp)
                val savedProvider = prefsRepo.activeProvider.first()
                if (savedProvider.isNotBlank() && PluginRegistry.Default.getPlugin(savedProvider) != null) {
                    PluginRegistry.Default.setActivePlugin(savedProvider)
                } else {
                    val firstPublic = PluginRepositoryService.getInstance(this@EuthopiarApp)
                        .getInstalledPublicPlugins()
                        .firstOrNull { it.isEnabled }
                    if (firstPublic != null) {
                        PluginRegistry.Default.setActivePlugin(firstPublic.name)
                        prefsRepo.setActiveProvider(firstPublic.name)
                    }
                }
            } catch (_: Exception) {}
        }

        // Independent preference observers (P2P policy & Debrid) — never block plugin init
        appScope.launch {
            try {
                val prefsRepo = PreferencesRepository.getInstance(this@EuthopiarApp)
                launch {
                    prefsRepo.p2pStreamsEnabled.collect { enabled ->
                        com.rulvix.core.p2p.P2pSettingsRepository.setP2pEnabled(enabled)
                    }
                }
                launch {
                    kotlinx.coroutines.flow.combine(
                        prefsRepo.debridEnabled,
                        prefsRepo.activeDebridProvider,
                        prefsRepo.realDebridApiKey,
                        prefsRepo.allDebridApiKey,
                        prefsRepo.torBoxApiKey
                    ) { enabled, provider, rdKey, adKey, tbKey ->
                        if (!enabled) {
                            com.rulvix.core.debrid.DebridManager.getInstance().setActiveProviders(emptyList())
                            return@combine
                        }
                        val pType = com.rulvix.core.debrid.DebridProviderType.fromId(provider)
                        val key = when (pType) {
                            com.rulvix.core.debrid.DebridProviderType.REAL_DEBRID -> rdKey
                            com.rulvix.core.debrid.DebridProviderType.ALL_DEBRID -> adKey
                            com.rulvix.core.debrid.DebridProviderType.TORBOX -> tbKey
                            com.rulvix.core.debrid.DebridProviderType.NONE -> ""
                        }
                        if (pType != com.rulvix.core.debrid.DebridProviderType.NONE && key.isNotBlank()) {
                            com.rulvix.core.debrid.DebridManager.getInstance().setActiveProviders(
                                listOf(com.rulvix.core.debrid.DebridManager.ActiveDebridProvider(pType, true))
                            )
                        } else {
                            com.rulvix.core.debrid.DebridManager.getInstance().setActiveProviders(emptyList())
                        }
                    }.collect { }
                }
            } catch (_: Exception) {}
        }

        // Deferred smart cache maintenance: runs well after Home catalog & posters finish hydrating
        // so it NEVER competes with startup disk I/O or network fetches.
        appScope.launch {
            delay(20_000L)
            try {
                com.rulvix.data.cache.AppCacheManager.runAutomaticMaintenance(this@EuthopiarApp)
            } catch (_: Exception) {}
        }

        // Battery-friendly plugin auto-sync: no WorkManager, alarms or background services.
        // It only checks when an activity comes to the foreground and runs at most once per hour.
        registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: android.app.Activity) { maybeAutoSyncPlugins() }
            override fun onActivityCreated(activity: android.app.Activity, savedInstanceState: android.os.Bundle?) {}
            override fun onActivityResumed(activity: android.app.Activity) {}
            override fun onActivityPaused(activity: android.app.Activity) {}
            override fun onActivityStopped(activity: android.app.Activity) {}
            override fun onActivitySaveInstanceState(activity: android.app.Activity, outState: android.os.Bundle) {}
            override fun onActivityDestroyed(activity: android.app.Activity) {}
        })
    }

    private val pluginAutoSyncRunning = java.util.concurrent.atomic.AtomicBoolean(false)

    /** Plugins sync automatically only once per installed app version (first launch after install/update). */
    private fun currentVersionCode(): Long = try {
        androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(packageManager.getPackageInfo(packageName, 0))
    } catch (_: Exception) {
        -1L
    }

    private fun maybeAutoSyncPlugins() {
        val sp = getSharedPreferences("euthopiar_plugin_autosync", Context.MODE_PRIVATE)
        val versionCode = currentVersionCode()
        if (sp.getLong("synced_version_code", -1L) == versionCode) return
        val now = System.currentTimeMillis()
        val lastAttempt = sp.getLong("last_attempt_ms", 0L)
        val elapsed = now - lastAttempt
        if (lastAttempt > 0L && elapsed >= 0L && elapsed < PLUGIN_AUTO_SYNC_INTERVAL_MS) return
        if (!pluginAutoSyncRunning.compareAndSet(false, true)) return
        sp.edit().putLong("last_attempt_ms", now).apply()

        CoroutineScope(Dispatchers.IO).launch {
            var success = false
            try {
                delay(3_000L) // let startup settle first
                val prefsRepo = PreferencesRepository.getInstance(this@EuthopiarApp)
                val service = PluginRepositoryService.getInstance(this@EuthopiarApp)
                val official = PluginRepositoryService.OFFICIAL_REPO_URL
                val existing = prefsRepo.repositoryUrls.first().filter { it.isNotBlank() }
                if (existing.none { com.rulvix.core.js.isOfficialEuthopiarRepo(it) }) {
                    prefsRepo.addRepositoryUrl(official)
                }
                val urls = (listOf(official) + existing).distinct()
                for (url in urls) {
                    if (service.installAllFromRepo(url) >= 0) success = true
                }
                if (success) {
                    sp.edit().putLong("synced_version_code", versionCode).apply()
                    // Make sure a provider is active so playback works right away on a fresh install
                    val saved = prefsRepo.activeProvider.first()
                    if (saved.isBlank() || PluginRegistry.Default.getPlugin(saved) == null) {
                        val firstPublic = service.getInstalledPublicPlugins().firstOrNull { it.isEnabled }
                        if (firstPublic != null) {
                            PluginRegistry.Default.setActivePlugin(firstPublic.name)
                            prefsRepo.setActiveProvider(firstPublic.name)
                        }
                    }
                }
            } catch (_: Exception) {
            } finally {
                // On failure "synced_version_code" stays unset, so a later foreground retries (after the cooldown).
                pluginAutoSyncRunning.set(false)
            }
        }
    }

    private val imageHttpClient by lazy {
        DohDns.sharedBaseClient.newBuilder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .dispatcher(
                okhttp3.Dispatcher().apply {
                    maxRequests = 64
                    maxRequestsPerHost = 20
                }
            )
            .addInterceptor { chain ->
                val orig = chain.request()
                val req = if (orig.header("User-Agent") == null) {
                    orig.newBuilder()
                        .header(
                            "User-Agent",
                            "Mozilla/5.0 (Linux; Android 14; Pixel 8 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
                        )
                        .build()
                } else {
                    orig
                }
                try {
                    val response = chain.proceed(req)
                    if (!response.isSuccessful && (response.code == 429 || response.code in 500..599)) {
                        response.close()
                        chain.proceed(req)
                    } else {
                        response
                    }
                } catch (e: java.io.IOException) {
                    if (chain.call().isCanceled()) throw e
                    chain.proceed(req)
                }
            }
            .build()
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return ImageLoader.Builder(context)
            .components {
                add(
                    OkHttpNetworkFetcherFactory(
                        callFactory = { imageHttpClient }
                    )
                )
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache").toOkioPath())
                    .maxSizeBytes(com.rulvix.data.cache.AppCacheManager.getCoilDiskCacheCapBytes(this))
                    .build()
            }
            .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    allowHardware(true)
                } else {
                    bitmapConfig(Bitmap.Config.ARGB_8888)
                    allowHardware(false)
                }
            }
            .crossfade(140)
            .build()
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // Coil 3 trims memory proportionally on routine trim events.
        // Only clear the entire bitmap cache under extreme background eviction pressure
        // so browsing between Home, Details, Search, and Library never forces poster reloads.
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_COMPLETE) {
            runCatching {
                coil3.SingletonImageLoader.get(this).memoryCache?.clear()
            }
        }
    }
}
