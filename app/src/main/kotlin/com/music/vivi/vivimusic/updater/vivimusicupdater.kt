/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.vivimusic.updater


import com.music.vivi.constants.AppRepository
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.navigation.NavHostController
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.music.vivi.BuildConfig
import com.music.vivi.R
import com.music.vivi.vivimusic.updater.downloadmanager.UpdateDownloadWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import androidx.lifecycle.Observer
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern
import com.music.vivi.ui.component.IconButton
import com.music.vivi.ui.utils.backToMain
import com.music.vivi.ui.component.ErrorSnackbar
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.text.ClickableText
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.foundation.layout.aspectRatio
import coil3.compose.AsyncImage
import android.graphics.Typeface
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.text.style.URLSpan
import android.view.ViewGroup
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.text.HtmlCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.compose.ui.text.AnnotatedString



@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun UpdateScreen(navController: NavHostController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<ViviUpdateStatus>(ViviUpdateStatus.Idle) }
    var isDownloading by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableStateOf(0f) }
    var isDownloadComplete by remember { mutableStateOf(false) }
    var downloadedFile by remember { mutableStateOf<File?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    val currentVersion = BuildConfig.VERSION_NAME
    val autoUpdateCheckEnabled = getAutoUpdateCheckSetting(context)

    // Observe WorkManager for download progress and remove observer on dispose
    DisposableEffect(context) {
        val liveData = WorkManager.getInstance(context)
            .getWorkInfosForUniqueWorkLiveData("update_download")
        val observer = Observer<List<WorkInfo>> { workInfos ->
            val workInfo = workInfos?.firstOrNull() ?: return@Observer

            when (workInfo.state) {
                WorkInfo.State.ENQUEUED,
                WorkInfo.State.BLOCKED -> {
                    isDownloading = true
                    isDownloadComplete = false
                }
                WorkInfo.State.RUNNING -> {
                    isDownloading = true
                    isDownloadComplete = false
                    downloadProgress = workInfo.progress.getFloat("progress", 0f)
                }
                WorkInfo.State.SUCCEEDED -> {
                    isDownloading = false
                    val filePath = workInfo.outputData.getString("file_path")
                    val file = filePath?.let(::File)
                    if (file != null && file.exists() && file.length() > 0L) {
                        downloadedFile = file
                        isDownloadComplete = true
                    } else {
                        downloadedFile = null
                        isDownloadComplete = false
                    }
                }
                WorkInfo.State.FAILED -> {
                    isDownloading = false
                    isDownloadComplete = false
                    scope.launch {
                        snackbarHostState.showSnackbar(context.getString(R.string.download_failed))
                    }
                }
                WorkInfo.State.CANCELLED -> {
                    isDownloading = false
                    isDownloadComplete = false
                    downloadProgress = 0f
                }
            }
        }
        liveData.observeForever(observer)
        onDispose {
            liveData.removeObserver(observer)
        }
    }

    // Check if downloaded file still exists
    LaunchedEffect(isDownloadComplete, downloadedFile) {
        if (isDownloadComplete && downloadedFile != null) {
            if (!downloadedFile!!.exists() || downloadedFile!!.length() <= 0L) {
                isDownloadComplete = false
                downloadedFile = null
                downloadProgress = 0f
            }
        }
    }

    fun triggerUpdateCheck() {
        if (status is ViviUpdateStatus.Checking) return
        status = ViviUpdateStatus.Checking
        scope.launch {
            delay(500L)
            checkForUpdate(
                context = context,
                onSuccess = { tag, isAvailable, changelog, size, date, description, imageUrl, apkUrl ->
                    saveLastCheckedTime(context, LocalDateTime.now().format(DateTimeFormatter.ofPattern("d MMMM yyyy, h:mm a")))
                    saveUpdateAvailableState(context, isAvailable)
                    markAutoUpdateCheckDone(context)
                    if (isAvailable) {
                        val safeVersion = tag.replace(Regex("[^A-Za-z0-9._-]"), "_")
                        val existing = downloadedFile
                        if (existing != null && (!existing.exists() || existing.name != "ViViX-$safeVersion.apk")) {
                            isDownloadComplete = false
                            downloadedFile = null
                            downloadProgress = 0f
                        }
                    }
                    status = if (isAvailable) {
                        ViviUpdateStatus.Available(
                            version = tag,
                            changelog = changelog,
                            size = size,
                            releaseDate = date,
                            description = description,
                            imageUrl = imageUrl,
                            apkUrl = apkUrl
                        )
                    } else {
                        ViviUpdateStatus.NoUpdate(tag)
                    }
                },
                onError = {
                    status = ViviUpdateStatus.Error(context.getString(R.string.check_internet_connection))
                }
            )
        }
    }

    LaunchedEffect(Unit) {
        if (autoUpdateCheckEnabled) {
            triggerUpdateCheck()
        }
    }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Icon(
                        painter = painterResource(R.drawable.mobile_update),
                        contentDescription = null,
                        modifier = Modifier.size(32.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = navController::navigateUp,
                        onLongClick = navController::backToMain
                    ) {
                        Icon(
                            painterResource(R.drawable.arrow_back),
                            contentDescription = null
                        )
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(WindowInsets.navigationBars.asPaddingValues())
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    when (val currentStatus = status) {
                        is ViviUpdateStatus.Idle, is ViviUpdateStatus.Checking, is ViviUpdateStatus.NoUpdate, is ViviUpdateStatus.Error -> {
                            val btnText = if (currentStatus is ViviUpdateStatus.Error) stringResource(R.string.try_again) else stringResource(R.string.check_for_update)
                            Button(
                                onClick = { triggerUpdateCheck() },
                                enabled = currentStatus !is ViviUpdateStatus.Checking && !isDownloading,
                                modifier = Modifier.fillMaxWidth().height(56.dp)
                            ) {
                                Text(
                                    text = btnText,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                        }

                        is ViviUpdateStatus.Available -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (!isDownloading || isDownloadComplete) {
                                    Button(
                                        onClick = {
                                            if (isDownloadComplete) {
                                                val file = downloadedFile
                                                if (file == null || !file.exists() || file.length() <= 0L) {
                                                    isDownloadComplete = false
                                                    downloadedFile = null
                                                    downloadProgress = 0f
                                                    return@Button
                                                }
                                                runCatching {
                                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
                                                        val intent = Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                                                            data = Uri.parse("package:${context.packageName}")
                                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                        }
                                                        context.startActivity(intent)
                                                        return@runCatching
                                                    }
                                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", file)
                                                    val installIntent = Intent(Intent.ACTION_VIEW).apply {
                                                        setDataAndType(uri, "application/vnd.android.package-archive")
                                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    }
                                                    ContextCompat.startActivity(context, installIntent, null)
                                                }.onFailure { e ->
                                                    Log.e("UpdateScreen", "Failed to start installer", e)
                                                    scope.launch {
                                                        snackbarHostState.showSnackbar(context.getString(R.string.download_failed))
                                                    }
                                                }
                                            } else {
                                                val targetApkName = if (BuildConfig.FLAVOR.contains("foss", ignoreCase = true)) "izzydroid-universal-foss-release.apk" else "vivi.apk"
                                                val urlToDownload = currentStatus.apkUrl ?: AppRepository.releaseDownloadUrl(currentStatus.version, targetApkName)

                                                if (BuildConfig.FLAVOR.contains("foss", ignoreCase = true)) {
                                                    runCatching {
                                                        val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(urlToDownload)).apply {
                                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                        }
                                                        ContextCompat.startActivity(context, browserIntent, null)
                                                    }.onFailure { e ->
                                                        Log.e("UpdateScreen", "Failed to open browser download", e)
                                                    }
                                                } else {
                                                    val downloadRequest = OneTimeWorkRequestBuilder<UpdateDownloadWorker>()
                                                        .setInputData(workDataOf("apk_url" to urlToDownload, "version" to currentStatus.version, "file_size" to currentStatus.size))
                                                        .addTag("update_download")
                                                        .build()
                                                    WorkManager.getInstance(context).enqueueUniqueWork("update_download", ExistingWorkPolicy.REPLACE, downloadRequest)
                                                    isDownloading = true
                                                    isDownloadComplete = false
                                                }
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth().height(56.dp)
                                    ) {
                                        Text(
                                            text = if (isDownloadComplete) stringResource(R.string.install) else "Download and install",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                    }
                                }

                                OutlinedButton(
                                    onClick = {
                                        if (isDownloading && !isDownloadComplete) {
                                            WorkManager.getInstance(context).cancelUniqueWork("update_download")
                                            isDownloading = false
                                        } else {
                                            navController.navigateUp()
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().height(56.dp)
                                ) {
                                    Text(
                                        text = if (isDownloading && !isDownloadComplete) "Pause" else stringResource(R.string.later),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        snackbarHost = { ErrorSnackbar(hostState = snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .widthIn(max = 700.dp)
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection)
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                item {
                    val titleText = when (status) {
                        is ViviUpdateStatus.Checking -> "Checking for update..."
                        is ViviUpdateStatus.Available -> if (isDownloading) "Installing system update..." else "System update\navailable"
                        is ViviUpdateStatus.NoUpdate -> "Your app is up to date"
                        is ViviUpdateStatus.Error -> "Update error"
                        else -> "System update"
                    }
                    Text(
                        text = titleText,
                        style = if (status is ViviUpdateStatus.Checking || status is ViviUpdateStatus.Error) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 24.dp)
                    )
                    
                    val currentStatus = status
                    if (currentStatus is ViviUpdateStatus.Available) {
                        val rawVersion = currentStatus.version
                        val displayVer = when {
                            rawVersion.startsWith("b", ignoreCase = true) -> rawVersion.uppercase()
                            rawVersion.startsWith("v", ignoreCase = true) -> rawVersion.uppercase()
                            else -> "V${rawVersion.uppercase()}"
                        }
                        Text(
                            text = "VIVI MUSIC $displayVer",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 4.dp)
                        )
                        Text(
                            text = "Size: ${currentStatus.size} MB",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 16.dp)
                        )
                    }
                }

                if (status is ViviUpdateStatus.Checking) {
                    item {
                        val strokeWidthPx = with(LocalDensity.current) { 6.dp.toPx() }
                        val customStroke = Stroke(width = strokeWidthPx, cap = StrokeCap.Round)
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            LinearWavyProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                stroke = customStroke,
                                trackStroke = customStroke
                            )
                        }
                    }
                } else if (status is ViviUpdateStatus.Available && isDownloading) {
                    item {
                        val strokeWidthPx = with(LocalDensity.current) { 6.dp.toPx() }
                        val customStroke = Stroke(width = strokeWidthPx, cap = StrokeCap.Round)
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            LinearWavyProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                progress = { downloadProgress },
                                stroke = customStroke,
                                trackStroke = customStroke
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "Downloading and installing update",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item {
                    val contentModifier = Modifier.fillMaxWidth()

                    Box(
                        modifier = contentModifier,
                        contentAlignment = Alignment.TopStart
                    ) {
                        AnimatedContent(
                            targetState = status,
                            transitionSpec = {
                                fadeIn(animationSpec = tween(400)) togetherWith fadeOut(animationSpec = tween(400))
                            },
                            label = "statusTransition"
                        ) { currentStatus ->
                            when (currentStatus) {
                                is ViviUpdateStatus.Checking -> {
                                    Column(horizontalAlignment = Alignment.Start) {
                                        Text(
                                            text = "Please wait while we check for the latest features.",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                is ViviUpdateStatus.NoUpdate -> {
                                    val checkTime = remember { LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm")) }
                                    Column(
                                        horizontalAlignment = Alignment.Start,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        val rawVersion = currentStatus.version
                                        val displayVer = when {
                                            rawVersion.startsWith("b", ignoreCase = true) -> rawVersion.uppercase()
                                            rawVersion.startsWith("v", ignoreCase = true) -> rawVersion.uppercase()
                                            else -> "V${rawVersion.uppercase()}"
                                        }
                                        Text(
                                            text = "VIVI MUSIC VERSION $displayVer",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Build version: ${BuildConfig.VERSION_CODE}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(24.dp))
                                        Text(
                                            text = "Last successful check for update:",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = checkTime,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                        Spacer(modifier = Modifier.height(24.dp))
                                        Text(
                                            text = "\"Donations help make project development & updates faster!\"",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontStyle = FontStyle.Italic
                                        )
                                    }
                                }

                                is ViviUpdateStatus.Error -> {
                                    Column(horizontalAlignment = Alignment.Start) {
                                        Text(
                                            text = currentStatus.message,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.error,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                is ViviUpdateStatus.Available -> {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.Start
                                    ) {
                                        val desc = currentStatus.description ?: ""
                                        if (desc.isNotBlank()) {
                                            val primaryColor = MaterialTheme.colorScheme.primary
                                            val annotatedText = desc.trim().parseMarkdownAndUrls(primaryColor)
                                            ClickableText(
                                                text = annotatedText,
                                                onClick = { offset ->
                                                    annotatedText.getStringAnnotations("URL", offset, offset).firstOrNull()?.let {
                                                        ContextCompat.startActivity(context, Intent(Intent.ACTION_VIEW, Uri.parse(it.item)), null)
                                                    }
                                                },
                                                style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground)
                                            )
                                            Spacer(modifier = Modifier.height(16.dp))
                                        }
                                        if (currentStatus.changelog.isNotEmpty()) {
                                            currentStatus.changelog.forEach { section ->
                                                if (section.title.isNotBlank()) {
                                                    Text(
                                                        text = section.title,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onBackground,
                                                        modifier = Modifier.padding(bottom = 16.dp)
                                                    )
                                                }
                                                if (!section.description.isNullOrBlank()) {
                                                    val primaryColor = MaterialTheme.colorScheme.primary
                                                    val annotatedText = section.description.trim().parseMarkdownAndUrls(primaryColor)
                                                    ClickableText(
                                                        text = annotatedText,
                                                        onClick = { offset ->
                                                            annotatedText.getStringAnnotations("URL", offset, offset).firstOrNull()?.let {
                                                                ContextCompat.startActivity(context, Intent(Intent.ACTION_VIEW, Uri.parse(it.item)), null)
                                                            }
                                                        },
                                                        style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground),
                                                        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
                                                    )
                                                }
                                                section.items.filter { it.isNotBlank() }.forEach { item ->
                                                    val trimmed = item.trim()
                                                    val headingMatch = Regex("""^(#{1,6})\s+(.+)$""").matchEntire(trimmed)
                                                    if (headingMatch != null) {
                                                        val level = headingMatch.groupValues[1].length
                                                        val headingText = headingMatch.groupValues[2]
                                                        val headingStyle = when (level) {
                                                            1 -> MaterialTheme.typography.titleLarge
                                                            2 -> MaterialTheme.typography.titleMedium
                                                            else -> MaterialTheme.typography.titleSmall
                                                        }
                                                        Spacer(Modifier.height(12.dp))
                                                        Text(
                                                            text = headingText,
                                                            style = headingStyle,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
                                                        )
                                                    } else {
                                                        val primaryColor = MaterialTheme.colorScheme.primary
                                                        val annotatedText = "• $trimmed".parseMarkdownAndUrls(primaryColor)
                                                        ClickableText(
                                                            text = annotatedText,
                                                            onClick = { offset ->
                                                                annotatedText.getStringAnnotations("URL", offset, offset).firstOrNull()?.let {
                                                                    ContextCompat.startActivity(context, Intent(Intent.ACTION_VIEW, Uri.parse(it.item)), null)
                                                                }
                                                            },
                                                            style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground),
                                                            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
                                                        )
                                                    }
                                                }
                                                // Dynamic SDUI blocks rendered beautifully
                                                section.blocks?.filter { b ->
                                                    when (b.type) {
                                                        "image", "video" -> !b.url.isNullOrBlank()
                                                        "row", "column" -> !b.children.isNullOrEmpty()
                                                        else -> true
                                                    }
                                                }?.forEach { block ->
                                                    RenderSDUIBlock(block = block)
                                                    Spacer(modifier = Modifier.height(16.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                                is ViviUpdateStatus.Idle -> {}
                                else -> {}
                            }
                        }
                    }
                }
            }
        }
    }
}


// Utility functions for SharedPreferences uses now view model
const val PREFS_NAME = "settings"
const val KEY_AUTO_UPDATE_CHECK = "auto_update_check"
const val KEY_LAST_CHECKED_TIME = "last_checked_time"
const val KEY_BETA_UPDATES = "beta_updates"
const val KEY_UPDATE_AVAILABLE = "update_available"

fun getUpdateAvailableState(context: Context): Boolean {
    val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    return sharedPrefs.getBoolean(KEY_UPDATE_AVAILABLE, false)
}

fun saveUpdateAvailableState(context: Context, available: Boolean) {
    val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    sharedPrefs.edit().putBoolean(KEY_UPDATE_AVAILABLE, available).apply()
}

fun getAutoUpdateCheckSetting(context: Context): Boolean {
    val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    return sharedPrefs.getBoolean(KEY_AUTO_UPDATE_CHECK, true)
}

fun saveAutoUpdateCheckSetting(context: Context, enabled: Boolean) {
    val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    sharedPrefs.edit().putBoolean(KEY_AUTO_UPDATE_CHECK, enabled).apply()
}

const val KEY_UPDATE_NOTIFICATIONS = "update_notifications"

fun getUpdateNotificationsSetting(context: Context): Boolean {
    val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    return sharedPrefs.getBoolean(KEY_UPDATE_NOTIFICATIONS, true)
}

fun saveUpdateNotificationsSetting(context: Context, enabled: Boolean) {
    val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    sharedPrefs.edit().putBoolean(KEY_UPDATE_NOTIFICATIONS, enabled).apply()
}

fun saveLastCheckedTime(context: Context, timestamp: String) {
    val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    sharedPrefs.edit().putString(KEY_LAST_CHECKED_TIME, timestamp).apply()
}

fun getLastCheckedTime(context: Context): String {
    val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    return sharedPrefs.getString(KEY_LAST_CHECKED_TIME, "") ?: ""
}

fun getBetaUpdatesSetting(context: Context): Boolean {
    val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    return sharedPrefs.getBoolean(KEY_BETA_UPDATES, false)
}

fun saveBetaUpdatesSetting(context: Context, enabled: Boolean) {
    val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    sharedPrefs.edit()
        .putBoolean(KEY_BETA_UPDATES, enabled)
        .remove(KEY_LAST_AUTO_CHECK_MS)
        .putBoolean(KEY_UPDATE_AVAILABLE, false)
        .apply()
}

const val KEY_LAST_AUTO_CHECK_MS = "last_auto_check_ms"
const val AUTO_CHECK_COOLDOWN_MS = 15 * 60 * 1000L

private val updateHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
}

fun shouldRunAutoUpdateCheck(context: Context): Boolean {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val lastCheckMs = prefs.getLong(KEY_LAST_AUTO_CHECK_MS, 0L)
    if (lastCheckMs <= 0L) return true
    val elapsed = System.currentTimeMillis() - lastCheckMs
    return elapsed < 0L || elapsed >= AUTO_CHECK_COOLDOWN_MS
}

fun markAutoUpdateCheckDone(context: Context) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putLong(KEY_LAST_AUTO_CHECK_MS, System.currentTimeMillis())
        .apply()
}

private fun formatGitHubDate(githubDate: String): String = try {
    val displayFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy, h:mm a", Locale.getDefault())
    Instant.parse(githubDate)
        .atZone(ZoneId.systemDefault())
        .format(displayFormatter)
} catch (e: Exception) {
    githubDate
}

private fun compareBaseVersion(a: String, b: String): Int {
    val aParts = a.removePrefix("b").removePrefix("v").substringBefore("-r").split(".").map { it.toIntOrNull() ?: 0 }
    val bParts = b.removePrefix("b").removePrefix("v").substringBefore("-r").split(".").map { it.toIntOrNull() ?: 0 }
    for (i in 0 until maxOf(aParts.size, bParts.size)) {
        val diff = aParts.getOrElse(i) { 0 } - bParts.getOrElse(i) { 0 }
        if (diff != 0) return diff
    }
    return 0
}

// Robust version comparison: returns true if latestVersion > currentVersion
fun isNewerVersion(latestVersion: String, currentVersion: String, preferBeta: Boolean = false): Boolean {
    val baseCmp = compareBaseVersion(latestVersion, currentVersion)
    if (baseCmp != 0) return baseCmp > 0

    val latestRun = Regex("-r(\\d+)").find(latestVersion)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    val currentRun = Regex("-r(\\d+)").find(currentVersion)?.groupValues?.get(1)?.toIntOrNull() ?: 0

    val latestIsBeta = latestVersion.startsWith("b", ignoreCase = true)
    val currentIsBeta = currentVersion.startsWith("b", ignoreCase = true)
    if (preferBeta) {
        if (latestIsBeta != currentIsBeta) return latestIsBeta && latestRun > currentRun
        return latestRun > currentRun
    }

    if (currentIsBeta && !latestIsBeta) return true
    if (!currentIsBeta && latestIsBeta) return false

    return latestRun > currentRun
}

private fun findApkAsset(release: JSONObject, expectedApkName: String): Pair<String, String>? {
    val assets = release.optJSONArray("assets") ?: return null
    for (j in 0 until assets.length()) {
        val asset = assets.optJSONObject(j) ?: continue
        if (asset.optString("name") == expectedApkName) {
            val downloadUrl = asset.optString("browser_download_url")
            if (downloadUrl.isNotEmpty()) {
                val sizeMB = String.format(Locale.US, "%.1f", asset.optLong("size", 0L) / (1024.0 * 1024.0))
                return sizeMB to downloadUrl
            }
        }
    }
    return null
}

// Fetches releases, finds the latest valid version with the expected APK asset, and returns its info
suspend fun checkForUpdate(
    context: Context,
    onSuccess: (tag: String, isAvailable: Boolean, changelog: List<ChangelogSection>, size: String, date: String, description: String?, imageUrl: String?, apkUrl: String?) -> Unit,
    onError: () -> Unit,
) {
    withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("${AppRepository.RELEASES_API_URL}?per_page=100")
                .header("User-Agent", "ViViX-Updater")
                .header("Accept", "application/vnd.github+json")
                .build()
            val json = updateHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.e("UpdateCheck", "GitHub API HTTP ${response.code}")
                    withContext(Dispatchers.Main) { onError() }
                    return@withContext
                }
                response.body?.string().orEmpty()
            }
            val releases = JSONArray(json)

            val currentVersion = BuildConfig.VERSION_NAME
            val betaEnabled = getBetaUpdatesSetting(context)
            val expectedApkName = if (BuildConfig.FLAVOR.contains("foss", ignoreCase = true)) {
                "izzydroid-universal-foss-release.apk"
            } else {
                "vivi.apk"
            }

            var bestStableRelease: JSONObject? = null
            var bestBetaRelease: JSONObject? = null

            for (i in 0 until releases.length()) {
                val release = releases.optJSONObject(i) ?: continue
                if (release.optBoolean("draft", false)) continue
                val tagName = release.optString("tag_name")
                if (tagName.isEmpty()) continue
                if (findApkAsset(release, expectedApkName) == null) continue
                val isBeta = tagName.startsWith("b", ignoreCase = true)

                if (isBeta) {
                    if (bestBetaRelease == null || isNewerVersion(tagName, bestBetaRelease.getString("tag_name"), preferBeta = true)) {
                        bestBetaRelease = release
                    }
                } else {
                    if (bestStableRelease == null || isNewerVersion(tagName, bestStableRelease.getString("tag_name"))) {
                        bestStableRelease = release
                    }
                }
            }

            val targetRelease = if (betaEnabled) {
                when {
                    bestBetaRelease == null -> bestStableRelease
                    bestStableRelease == null -> bestBetaRelease
                    else -> {
                        val baseCmp = compareBaseVersion(
                            bestBetaRelease.getString("tag_name"),
                            bestStableRelease.getString("tag_name"),
                        )
                        when {
                            baseCmp > 0 -> bestBetaRelease
                            baseCmp < 0 -> bestStableRelease
                            else -> {
                                val betaPublished = runCatching { Instant.parse(bestBetaRelease.optString("published_at")) }.getOrNull()
                                val stablePublished = runCatching { Instant.parse(bestStableRelease.optString("published_at")) }.getOrNull()
                                if (betaPublished != null && stablePublished != null && stablePublished.isAfter(betaPublished)) {
                                    bestStableRelease
                                } else {
                                    bestBetaRelease
                                }
                            }
                        }
                    }
                }
            } else {
                bestStableRelease
            }

            if (targetRelease != null) {
                val targetTagName = targetRelease.getString("tag_name")
                val isNewer = isNewerVersion(targetTagName, currentVersion, preferBeta = betaEnabled)

                val currentIsBeta = currentVersion.startsWith("b", ignoreCase = true)
                val targetIsStable = targetTagName.startsWith("v", ignoreCase = true)

                val currentClean = currentVersion.removePrefix("b").removePrefix("v")
                val targetClean = targetTagName.removePrefix("b").removePrefix("v")
                val isDifferentVersion = currentClean != targetClean

                val targetIsNewerStableRelease = betaEnabled && bestBetaRelease != null &&
                    targetRelease === bestStableRelease && currentIsBeta &&
                    compareBaseVersion(targetTagName, currentVersion) == 0

                var shouldShow = isNewer || targetIsNewerStableRelease
                if (!shouldShow && !betaEnabled) {
                    if (currentIsBeta && targetIsStable) {
                        shouldShow = true
                    } else if (isDifferentVersion && targetIsStable) {
                        shouldShow = true
                    }
                }

                if (shouldShow) {
                    val apkAsset = findApkAsset(targetRelease, expectedApkName)
                    if (apkAsset != null) {
                        val (apkSizeInMB, apkDownloadUrl) = apkAsset

                        val changelogList = mutableListOf<ChangelogSection>()
                        var description: String? = null
                        var imageUrl: String? = null
                        try {
                            val changelogRequest = Request.Builder()
                                .url(AppRepository.changelogUrl(targetTagName, cacheBust = true))
                                .header("User-Agent", "ViViX-Updater")
                                .header("Accept", "application/json")
                                .build()
                            val changelogJson = updateHttpClient.newCall(changelogRequest).execute().use { response ->
                                if (!response.isSuccessful) error("HTTP ${response.code}")
                                response.body?.string().orEmpty()
                            }
                            val changelogData = JSONObject(changelogJson)

                            description = changelogData.optString("description").takeIf { it.isNotEmpty() }
                            imageUrl = changelogData.optString("image").takeIf { it.isNotEmpty() }

                            val changelogArray = changelogData.getJSONArray("changelog")
                            for (j in 0 until changelogArray.length()) {
                                val sectionObj = changelogArray.getJSONObject(j)
                                val title = sectionObj.optString("title", "")
                                val secDesc = sectionObj.optString("description").takeIf { it.isNotBlank() }
                                val itemsArray = sectionObj.optJSONArray("items")
                                val itemsList = mutableListOf<String>()
                                if (itemsArray != null) {
                                    for (k in 0 until itemsArray.length()) {
                                        itemsList.add(itemsArray.getString(k))
                                    }
                                }

                                val blocksArray = sectionObj.optJSONArray("blocks")
                                var blocksList: List<SDUIBlock>? = null
                                if (blocksArray != null) {
                                    val sduiList = mutableListOf<SDUIBlock>()
                                    for (k in 0 until blocksArray.length()) {
                                        sduiList.add(parseSDUIBlock(blocksArray.getJSONObject(k)))
                                    }
                                    blocksList = sduiList
                                }

                                changelogList.add(ChangelogSection(title, itemsList, secDesc, blocksList))
                            }
                        } catch (e: Exception) {
                            val body = targetRelease.optString("body", context.getString(R.string.no_changelog_available))
                            val fallbackItems = body.split("\n").filter { it.isNotBlank() }
                            changelogList.add(ChangelogSection(context.getString(R.string.changelog), fallbackItems))
                        }

                        val publishedAt = targetRelease.optString("published_at", "")
                        val formattedReleaseDate = formatGitHubDate(publishedAt)

                        withContext(Dispatchers.Main) {
                            onSuccess(targetTagName, true, changelogList, apkSizeInMB, formattedReleaseDate, description, imageUrl, apkDownloadUrl)
                        }
                        return@withContext
                    }
                }
            }

            withContext(Dispatchers.Main) {
                onSuccess(currentVersion, false, emptyList(), "", "", null, null, null)
            }
        } catch (e: Exception) {
            Log.e("UpdateCheck", "Error checking for updates: ${e.message}", e)
            withContext(Dispatchers.Main) { onError() }
        }
    }
}
fun String.extractUrls(): List<Pair<IntRange, String>> {
    val urlPattern = Pattern.compile(
        "(?:^|[\\s])((https?://|www\\.|pic\\.)[\\w-]+(\\.[\\w-]+)+([/?].*)?)"
    )
    val matcher = urlPattern.matcher(this)
    val urlList = mutableListOf<Pair<IntRange, String>>()

    while (matcher.find()) {
        val url = matcher.group(1)?.trim() ?: continue
        val range = IntRange(matcher.start(1), matcher.end(1) - 1)
        // Ensure URL has proper scheme
        val fullUrl = if (url.startsWith("http")) url else "https://$url"
        urlList.add(range to fullUrl)
    }

    return urlList
}

// Helper to dynamically parse robust HTML payloads and raw URLs flawlessly into Compose UI strings
fun String.parseMarkdownAndUrls(primaryColor: Color): AnnotatedString {
    val mdToHtml = this
        .replace(Regex("""\[([^\]]+)]\(([^)]+)\)"""), "<a href=\"$2\">$1</a>")
        .replace(Regex("""\*\*(.+?)\*\*"""), "<b>$1</b>")
        .replace(Regex("""__(.+?)__"""), "<b>$1</b>")
        .replace(Regex("""\*(.+?)\*"""), "<i>$1</i>")
        .replace(Regex("""_(.+?)_"""), "<i>$1</i>")
        .replace(Regex("""~~(.+?)~~"""), "<s>$1</s>")
        .replace(Regex("""`(.+?)`"""), "<tt>$1</tt>")
    val cleanHtml = mdToHtml.replace("\n", "<br>")
    val spanned = HtmlCompat.fromHtml(cleanHtml, HtmlCompat.FROM_HTML_MODE_COMPACT)
    
    return buildAnnotatedString {
        val plainText = spanned.toString()
        append(plainText)
        
        // Map Native HTML Spans to Compose Spans
        spanned.getSpans(0, spanned.length, Any::class.java).forEach { span ->
            val start = spanned.getSpanStart(span)
            val end = spanned.getSpanEnd(span)
            when (span) {
                is StyleSpan -> {
                    when (span.style) {
                        Typeface.BOLD -> addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, end)
                        Typeface.ITALIC -> addStyle(SpanStyle(fontStyle = FontStyle.Italic), start, end)
                        Typeface.BOLD_ITALIC -> addStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic), start, end)
                    }
                }
                is URLSpan -> {
                    addStyle(SpanStyle(color = primaryColor, textDecoration = TextDecoration.Underline), start, end)
                    addStringAnnotation("URL", span.url, start, end)
                }
                is RelativeSizeSpan -> {
                    addStyle(SpanStyle(fontSize = TextUnit(span.sizeChange, TextUnitType.Em)), start, end)
                }
                is ForegroundColorSpan -> {
                    addStyle(SpanStyle(color = Color(span.foregroundColor)), start, end)
                }
            }
        }
        
        // Safely extract raw text-based URLs that didn't use an <a href> tag natively
        val rawUrls = plainText.extractUrls()
        rawUrls.forEach { (range, url) ->
            addStyle(
                SpanStyle(color = primaryColor, textDecoration = TextDecoration.Underline),
                range.first, range.last + 1
            )
            addStringAnnotation("URL", url, range.first, range.last + 1)
        }
    }
}

// JSON Block parser
fun parseSDUIBlock(json: JSONObject): SDUIBlock {
    val type = json.optString("type", "text")
    val url = json.optString("url").takeIf { it.isNotEmpty() }
    
    var modifierParams: SDUIModifier? = null
    if (json.has("modifier")) {
        val modJson = json.getJSONObject("modifier")
        modifierParams = SDUIModifier(
            weight = if (modJson.has("weight")) modJson.getDouble("weight").toFloat() else null,
            heightDp = if (modJson.has("height")) modJson.getInt("height") else null,
            fillMaxWidth = modJson.optBoolean("fillMaxWidth", false),
            paddingDp = if (modJson.has("padding")) modJson.getInt("padding") else null,
            aspectRatio = if (modJson.has("aspectRatio")) modJson.getDouble("aspectRatio").toFloat() else null
        )
    }
    
    var children: List<SDUIBlock>? = null
    if (json.has("children")) {
        val childrenArray = json.getJSONArray("children")
        val parsedList = mutableListOf<SDUIBlock>()
        for (i in 0 until childrenArray.length()) {
            parsedList.add(parseSDUIBlock(childrenArray.getJSONObject(i)))
        }
        children = parsedList
    }
    
    return SDUIBlock(type, url, modifierParams, children)
}

// Dynamic Jetpack Compose layout renderer
@Composable
fun RowScope.RowSDUIItem(child: SDUIBlock) {
    val w = child.modifierParams?.weight
    val childModifier = if (w != null) Modifier.weight(w) else Modifier
    RenderSDUIBlock(child, parentModifier = childModifier)
}

@Composable
fun RenderSDUIBlock(block: SDUIBlock, parentModifier: Modifier = Modifier) {
    var mod = parentModifier
    block.modifierParams?.let { params ->
        if (params.fillMaxWidth) mod = mod.fillMaxWidth()
        if (params.heightDp != null) mod = mod.height(params.heightDp.dp)
        if (params.paddingDp != null) mod = mod.padding(params.paddingDp.dp)
        if (params.aspectRatio != null) mod = mod.aspectRatio(params.aspectRatio)
    }

    when (block.type) {
        "row" -> {
            if (block.children.isNullOrEmpty()) return
            Row(modifier = mod.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                block.children?.forEach { child -> RowSDUIItem(child) }
            }
        }
        "image" -> {
           if (block.url.isNullOrBlank()) return
           AsyncImage(
                model = block.url,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = mod.clip(RoundedCornerShape(12.dp))
            )
        }
        "video" -> {
            if (block.url.isNullOrBlank()) return
            val context = LocalContext.current
            val exoPlayer = remember {
                ExoPlayer.Builder(context).build().apply {
                    val mediaItem = MediaItem.fromUri(block.url ?: "")
                    setMediaItem(mediaItem)
                    prepare()
                    playWhenReady = true
                    repeatMode = Player.REPEAT_MODE_ALL
                }
            }
            DisposableEffect(exoPlayer) {
                onDispose { exoPlayer.release() }
            }
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = false // looping aesthetics
                        setShowNextButton(false)
                        setShowPreviousButton(false)
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                modifier = mod.clip(RoundedCornerShape(12.dp))
            )
        }
    }
}
