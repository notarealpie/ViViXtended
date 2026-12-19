/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.datastore.preferences.core.edit
import androidx.work.Configuration
import org.json.JSONObject
import com.music.spotify.Spotify
import com.music.spotify.SpotifyAuth
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.request.CachePolicy
import coil3.request.allowHardware
import coil3.request.crossfade
import com.music.innertube.SmartDns
import com.music.innertube.YouTube
import com.music.innertube.models.IpVersion
import com.music.innertube.models.YouTubeLocale
import com.music.kugou.KuGou
import com.music.lastfm.LastFM
import com.music.vivi.constants.*
import com.music.vivi.di.ApplicationScope
import com.music.vivi.extensions.toEnum
import com.music.vivi.extensions.toInetSocketAddress
import com.music.vivi.utils.AutoBackupHelper
import com.music.vivi.utils.CrashHandler
import com.music.vivi.utils.InnerTubeXPlayer
import com.music.vivi.utils.cachedPreferences
import com.music.vivi.utils.cipher.CipherDeobfuscator
import com.music.vivi.utils.dataStore
import com.music.vivi.utils.normalizeDataSyncId
import com.music.vivi.utils.reportException
import com.music.vivi.utils.warmCache
import com.music.vivi.ui.utils.isDataSaverEnabled
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import okhttp3.Credentials
import timber.log.Timber
import java.net.Authenticator
import java.net.PasswordAuthentication
import java.net.Proxy
import java.util.Locale
import javax.inject.Inject

@HiltAndroidApp
class App : Application(), SingletonImageLoader.Factory,
Configuration.Provider {

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setMinimumLoggingLevel(if (BuildConfig.DEBUG) android.util.Log.DEBUG else android.util.Log.ERROR)
            .build()


    @Inject
    @ApplicationScope
    lateinit var applicationScope: CoroutineScope

    override fun onCreate() {
        super.onCreate()
        context = this

        if (isCrashProcess()) {
            Timber.plant(Timber.DebugTree())
            return
        }

        // Install crash handler first
        CrashHandler.install(this)

        Timber.plant(Timber.DebugTree())

        // Warm DataStore cache and initialize settings on IO dispatcher (never block main thread)
        applicationScope.launch(Dispatchers.IO) {
            initializeSettings()
            observeSettingsChanges()
        }

        // Initialize stream extractor & cipher deobfuscator off the main thread
        applicationScope.launch(Dispatchers.IO) {
            runCatching { InnerTubeXPlayer.initialize(this@App) }
            runCatching { CipherDeobfuscator.initialize(this@App) }
            runCatching { InnerTubeXPlayer.prewarm() }
        }
    }

    private fun isCrashProcess(): Boolean {
        val processName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            getProcessName()
        } else {
            try {
                val pid = android.os.Process.myPid()
                val am = getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
                am?.runningAppProcesses?.firstOrNull { it.pid == pid }?.processName
            } catch (_: Exception) {
                null
            }
        }
        return processName?.endsWith(":crash") == true
    }

    private suspend fun initializeSettings() {
        val settings = dataStore.warmCache()
        val locale = Locale.getDefault()
        val languageTag = locale.language

        YouTube.locale = YouTubeLocale(
            gl = settings[ContentCountryKey]?.takeIf { it != SYSTEM_DEFAULT && it != "system" }
                ?: locale.country.takeIf { it in CountryCodeToName }
                ?: "US",
            hl = settings[ContentLanguageKey]?.takeIf { it != SYSTEM_DEFAULT && it != "system" }
                ?: locale.language.takeIf { it in LanguageCodeToName }
                ?: languageTag.takeIf { it in LanguageCodeToName }
                ?: "en"
        )

        if (languageTag == "zh-TW") {
            KuGou.useTraditionalChinese = true
        }

        // Initialize LastFM with API keys from BuildConfig (GitHub Secrets)
        LastFM.initialize(
            apiKey = BuildConfig.LASTFM_API_KEY.takeIf { it.isNotEmpty() } ?: "",
            secret = BuildConfig.LASTFM_SECRET.takeIf { it.isNotEmpty() } ?: ""
        )

        if (settings[ProxyEnabledKey] == true) {
            val username = settings[ProxyUsernameKey].orEmpty()
            val password = settings[ProxyPasswordKey].orEmpty()
            val type = settings[ProxyTypeKey].toEnum(defaultValue = Proxy.Type.HTTP)

            if (username.isNotEmpty() || password.isNotEmpty()) {
                if (type == Proxy.Type.HTTP) {
                    YouTube.proxyAuth = Credentials.basic(username, password)
                } else {
                    Authenticator.setDefault(object : Authenticator() {
                        override fun getPasswordAuthentication(): PasswordAuthentication =
                            PasswordAuthentication(username, password.toCharArray())
                    })
                }
            }
            try {
                settings[ProxyUrlKey]?.let {
                    YouTube.proxy = Proxy(type, it.toInetSocketAddress())
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@App, getString(R.string.failed_to_parse_proxy), Toast.LENGTH_SHORT).show()
                }
                reportException(e)
            }
        }

        YouTube.useLoginForBrowse = settings[UseLoginForBrowse] ?: true
        YouTube.ipVersion = settings[IpVersionKey]?.toEnum(defaultValue = IpVersion.AUTO) ?: IpVersion.AUTO
        if (YouTube.ipVersion == IpVersion.AUTO) {
            SmartDns.prewarm("music.youtube.com")
        }
        isDataSaverEnabled = settings[DataSaverKey] ?: false
        AutoBackupHelper.updateWeeklyBackupWork(
            this@App,
            (settings[AutoBackupEnabledKey] ?: ViViXDefaults.AUTO_BACKUP_ENABLED) &&
                (settings[AutoBackupWeeklyKey] ?: ViViXDefaults.AUTO_BACKUP_WEEKLY)
        )

        val channel = NotificationChannel(
            "updates",
            getString(R.string.update_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = getString(R.string.update_channel_desc)
        }
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(channel)
    }

    private fun observeSettingsChanges() {
        YouTube.onCookieChanged = { updatedCookie ->
            applicationScope.launch(Dispatchers.IO) {
                dataStore.edit { preferences ->
                    preferences[InnerTubeCookieKey] = updatedCookie
                }
            }
        }

        YouTube.onVisitorCookieChanged = { updatedVisitorCookie ->
            applicationScope.launch(Dispatchers.IO) {
                dataStore.edit { preferences ->
                    preferences[VisitorCookieKey] = updatedVisitorCookie
                }
            }
        }

        androidx.work.WorkManager.getInstance(this).cancelUniqueWork("NewReleaseCheckWork")

        // Single consolidated DataStore collector eliminates 9 duplicate startup flows
        applicationScope.launch(Dispatchers.IO) {
            var initialized = false
            var lastVisitorData: String? = null
            var lastSpotifySession: String? = null
            var lastDataSyncId: String? = null
            var lastVisitorCookie: String? = null
            var lastInnerTubeCookie: String? = null
            var lastLastFmSession: String? = null
            var lastLocaleTriple: Triple<String?, String?, String?>? = null
            var lastIpVersion: String? = null
            var lastDataSaver: Boolean? = null

            dataStore.data.collect { prefs ->
                cachedPreferences = prefs

                val visitorData = prefs[VisitorDataKey]
                if (!initialized || visitorData != lastVisitorData) {
                    lastVisitorData = visitorData
                    val validVisitor = visitorData?.takeIf { it != "null" }
                    if (validVisitor != null) {
                        YouTube.visitorData = validVisitor
                    } else {
                        applicationScope.launch(Dispatchers.IO) {
                            YouTube.visitorData().getOrNull()?.let { newVisitorData ->
                                YouTube.visitorData = newVisitorData
                                dataStore.edit { settings ->
                                    settings[VisitorDataKey] = newVisitorData
                                }
                            }
                        }
                    }
                }

                val spotifySession = prefs[SpotifySessionKey]
                if (!initialized || spotifySession != lastSpotifySession) {
                    lastSpotifySession = spotifySession
                    if (!spotifySession.isNullOrBlank()) {
                        applicationScope.launch(Dispatchers.IO) {
                            try {
                                val json = JSONObject(spotifySession)
                                val token = json.optString("accessToken", "")
                                val expiresAt = json.optLong("expiresAt", 0L)
                                val spDc = json.optString("spDc", "")
                                val spKey = json.optString("spKey", "")

                                if (token.isNotEmpty() && expiresAt > System.currentTimeMillis() + 60_000L) {
                                    Spotify.accessToken = token
                                } else if (spDc.isNotEmpty()) {
                                    val result = SpotifyAuth.fetchAccessToken(spDc, spKey).getOrNull()
                                    if (result != null) {
                                        Spotify.accessToken = result.accessToken
                                        val newSession = json.apply {
                                            put("accessToken", result.accessToken)
                                            put("expiresAt", result.accessTokenExpirationTimestampMs)
                                        }
                                        dataStore.edit { settings ->
                                            settings[SpotifySessionKey] = newSession.toString()
                                        }
                                    }
                                }
                            } catch (e: Exception) {
                                reportException(e)
                            }
                        }
                    }
                }

                val dataSyncId = prefs[DataSyncIdKey]
                if (!initialized || dataSyncId != lastDataSyncId) {
                    lastDataSyncId = dataSyncId
                    YouTube.dataSyncId = normalizeDataSyncId(dataSyncId)
                }

                val visitorCookie = prefs[VisitorCookieKey]
                if (!initialized || visitorCookie != lastVisitorCookie) {
                    lastVisitorCookie = visitorCookie
                    YouTube.visitorCookie = visitorCookie
                }

                val cookie = prefs[InnerTubeCookieKey]
                if (!initialized || cookie != lastInnerTubeCookie) {
                    lastInnerTubeCookie = cookie
                    try {
                        YouTube.cookie = cookie
                    } catch (e: Exception) {
                        Timber.e(e, "Could not parse cookie. Clearing existing cookie.")
                        forgetAccount(this@App)
                    }
                }

                val lastFmSession = prefs[LastFMSessionKey]
                if (!initialized || lastFmSession != lastLastFmSession) {
                    lastLastFmSession = lastFmSession
                    try {
                        LastFM.sessionKey = lastFmSession
                    } catch (e: Exception) {
                        Timber.e("Error while loading last.fm session key. %s", e.message)
                    }
                }

                val localeTriple = Triple(
                    prefs[ContentCountryKey],
                    prefs[ContentLanguageKey],
                    prefs[AppLanguageKey]
                )
                if (!initialized || localeTriple != lastLocaleTriple) {
                    lastLocaleTriple = localeTriple
                    val (contentCountry, contentLanguage, appLanguage) = localeTriple
                    val systemLocale = Locale.getDefault()
                    val effectiveAppLocale = appLanguage
                        ?.takeUnless { it == SYSTEM_DEFAULT }
                        ?.let { Locale.forLanguageTag(it) }
                        ?: systemLocale

                    val previousGl = YouTube.locale.gl
                    val newGl = contentCountry?.takeIf { it != SYSTEM_DEFAULT && it != "system" }
                        ?: effectiveAppLocale.country.takeIf { it in CountryCodeToName }
                        ?: systemLocale.country.takeIf { it in CountryCodeToName }
                        ?: "US"
                    val newHl = contentLanguage?.takeIf { it != SYSTEM_DEFAULT && it != "system" }
                        ?: effectiveAppLocale.toLanguageTag().takeIf { it in LanguageCodeToName }
                        ?: effectiveAppLocale.language.takeIf { it in LanguageCodeToName }
                        ?: "en"

                    YouTube.locale = YouTubeLocale(gl = newGl, hl = newHl)

                    if (initialized && previousGl != newGl) {
                        applicationScope.launch(Dispatchers.IO) {
                            YouTube.refreshVisitorData().onSuccess { newVisitorData ->
                                dataStore.edit { settings ->
                                    settings[VisitorDataKey] = newVisitorData
                                }
                            }
                        }
                    }
                }

                val ipVersion = prefs[IpVersionKey]
                if (!initialized || ipVersion != lastIpVersion) {
                    lastIpVersion = ipVersion
                    YouTube.ipVersion = ipVersion?.toEnum(defaultValue = IpVersion.AUTO) ?: IpVersion.AUTO
                }

                val dataSaver = prefs[DataSaverKey] ?: false
                if (!initialized || dataSaver != lastDataSaver) {
                    lastDataSaver = dataSaver
                    isDataSaverEnabled = dataSaver
                }

                initialized = true
            }
        }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        // Non-blocking read from warmed cache (falls back to default 512MB without stalling main thread)
        val cacheSize = cachedPreferences?.get(MaxImageCacheSizeKey) ?: 512
        return ImageLoader.Builder(this).apply {
            crossfade(true)
            allowHardware(Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
            // Memory cache for fast image loading (prevents network requests on recomposition)
            memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.25)
                    .build()
            }
            if (cacheSize == 0) {
                diskCachePolicy(CachePolicy.DISABLED)
            } else {
                diskCache(
                    DiskCache.Builder()
                        .directory(cacheDir.resolve("coil"))
                        .maxSizeBytes(cacheSize * 1024 * 1024L)
                        .build()
                )
            }
        }.build()
    }

    companion object {
        lateinit var context: Context
            private set

        val applicationScope: CoroutineScope
            get() = (context as App).applicationScope

        suspend fun forgetAccount(context: Context) {
            Timber.d("forgetAccount: Starting logout process")

            // Clear DataStore preferences
            Timber.d("forgetAccount: Clearing DataStore preferences")
            context.dataStore.edit { settings ->
                settings.remove(InnerTubeCookieKey)
                settings.remove(VisitorCookieKey)
                settings.remove(VisitorDataKey)
                settings.remove(DataSyncIdKey)
                settings.remove(AccountNameKey)
                settings.remove(AccountEmailKey)
                settings.remove(AccountChannelHandleKey)
            }
            Timber.d("forgetAccount: DataStore preferences cleared")

            // Immediately clear YouTube object's auth state
            Timber.d("forgetAccount: Clearing YouTube object auth state")
            Timber.d("forgetAccount: Before - cookie=${YouTube.cookie?.take(50)}, visitorData=${YouTube.visitorData?.take(20)}, dataSyncId=${YouTube.dataSyncId?.take(20)}")
            YouTube.cookie = null
            YouTube.visitorCookie = null
            YouTube.visitorData = null
            YouTube.dataSyncId = null
            Timber.d("forgetAccount: After - cookie=${YouTube.cookie}, visitorData=${YouTube.visitorData}, dataSyncId=${YouTube.dataSyncId}")

            // Clear WebView cookies to prevent auto-relogin
            Timber.d("forgetAccount: Clearing WebView CookieManager")
            withContext(Dispatchers.Main) {
                android.webkit.CookieManager.getInstance().apply {
                    removeAllCookies { removed ->
                        Timber.d("forgetAccount: CookieManager.removeAllCookies callback: removed=$removed")
                    }
                    flush()
                }
            }
            Timber.d("forgetAccount: Logout process complete")
        }
    }
}
