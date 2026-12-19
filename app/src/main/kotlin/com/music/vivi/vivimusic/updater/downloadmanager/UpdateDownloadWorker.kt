/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */
package com.music.vivi.vivimusic.updater.downloadmanager

import android.content.Context
import android.os.Environment
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream
import com.music.vivi.constants.AutoBackupEnabledKey
import com.music.vivi.constants.AutoBackupBeforeUpdateKey
import com.music.vivi.utils.dataStore
import com.music.vivi.utils.get
import com.music.vivi.utils.AutoBackupHelper
import timber.log.Timber

class UpdateDownloadWorker(private val context: Context, workerParams: WorkerParameters) :
    CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val apkUrl = inputData.getString("apk_url") ?: return@withContext Result.failure()
        val version = inputData.getString("version") ?: "unknown"

        try {
            val autoBackupEnabled = context.dataStore[AutoBackupEnabledKey] ?: true
            val backupBeforeUpdate = context.dataStore[AutoBackupBeforeUpdateKey] ?: true
            if (autoBackupEnabled && backupBeforeUpdate) {
                Timber.tag("UpdateDownloadWorker").d("Auto backup enabled. Creating backup before update.")
                AutoBackupHelper.performBackup(context, "before_update")
            }
        } catch (e: Exception) {
            Timber.tag("UpdateDownloadWorker").e(e, "Failed to perform auto backup before update")
        }

        val tempFiles = mutableListOf<File>()
        var connection: HttpURLConnection? = null
        try {
            val url = URL(apkUrl)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "ViViX-Updater")
                setRequestProperty("Accept", "application/octet-stream")
                connect()
            }

            if (connection.responseCode !in 200..299) {
                Timber.tag("UpdateDownloadWorker").e("Download HTTP error: ${connection.responseCode}")
                return@withContext Result.failure()
            }

            val fileLength = connection.contentLengthLong

            val downloadDir = File(
                context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
                "vivi_updates"
            )
            if (!downloadDir.exists()) {
                downloadDir.mkdirs()
            }

            val safeVersion = version.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val isZip = apkUrl.contains("nightly.link") || apkUrl.endsWith(".zip")
            val targetApkFile = File(downloadDir, "ViViX-$safeVersion.apk")
            val downloadPartFile = File(downloadDir, if (isZip) "ViViX-$safeVersion.zip.part" else "ViViX-$safeVersion.apk.part")
            tempFiles.add(downloadPartFile)
            val buffer = ByteArray(8192)
            var bytesRead: Int
            var totalBytesRead: Long = 0
            var lastProgress = -1

            connection.inputStream.use { inputStream ->
                FileOutputStream(downloadPartFile).use { outputStream ->
                    while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                        if (isStopped) {
                            downloadPartFile.delete()
                            return@withContext Result.retry()
                        }

                        outputStream.write(buffer, 0, bytesRead)
                        totalBytesRead += bytesRead

                        if (fileLength > 0) {
                            val progress = (totalBytesRead.toFloat() / fileLength.toFloat() * 100).toInt().coerceIn(0, 100)
                            if (progress != lastProgress) {
                                lastProgress = progress
                                setProgress(workDataOf("progress" to progress / 100f))
                            }
                        }
                    }
                    outputStream.flush()
                }
            }

            if (downloadPartFile.length() <= 0L) {
                downloadPartFile.delete()
                return@withContext Result.failure()
            }

            val finalFile = if (isZip) {
                val extractedPartFile = File(downloadDir, "ViViX-$safeVersion.apk.part")
                tempFiles.add(extractedPartFile)
                var extracted = false
                try {
                    ZipInputStream(downloadPartFile.inputStream()).use { zis ->
                        var entry = zis.nextEntry
                        while (entry != null) {
                            if (!entry.isDirectory && entry.name.endsWith(".apk")) {
                                FileOutputStream(extractedPartFile).use { fos ->
                                    zis.copyTo(fos)
                                }
                                extracted = true
                                break
                            }
                            entry = zis.nextEntry
                        }
                    }
                } catch (e: Exception) {
                    Timber.tag("UpdateDownloadWorker").e(e, "Failed to extract zip file")
                    return@withContext Result.failure()
                } finally {
                    downloadPartFile.delete()
                }
                if (!extracted || extractedPartFile.length() <= 0L) {
                    extractedPartFile.delete()
                    Timber.tag("UpdateDownloadWorker").e("Could not find APK in zip")
                    return@withContext Result.failure()
                }
                if (targetApkFile.exists()) targetApkFile.delete()
                if (!extractedPartFile.renameTo(targetApkFile)) {
                    extractedPartFile.copyTo(targetApkFile, overwrite = true)
                    extractedPartFile.delete()
                }
                targetApkFile
            } else {
                if (targetApkFile.exists()) targetApkFile.delete()
                if (!downloadPartFile.renameTo(targetApkFile)) {
                    downloadPartFile.copyTo(targetApkFile, overwrite = true)
                    downloadPartFile.delete()
                }
                targetApkFile
            }

            if (version.startsWith("nightly-r")) {
                val runNumberString = version.removePrefix("nightly-r")
                val runNumber = runNumberString.toIntOrNull()
                if (runNumber != null) {
                    val sharedPreferences = context.getSharedPreferences("update_settings", Context.MODE_PRIVATE)
                    sharedPreferences.edit().putInt("last_installed_nightly_run", runNumber).apply()
                }
            }

            Result.success(workDataOf("file_path" to finalFile.absolutePath))
        } catch (e: Exception) {
            tempFiles.forEach { if (it.exists()) it.delete() }
            Timber.tag("UpdateDownloadWorker").e(e, "Download failed")
            Result.failure()
        } finally {
            connection?.disconnect()
        }
    }
}
