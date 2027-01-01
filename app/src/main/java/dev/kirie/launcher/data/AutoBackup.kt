package dev.kirie.launcher.data

import android.content.Context
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.kirie.launcher.billing.Ultimate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/** Everything a backup file holds, read from storage. */
suspend fun backupText(context: Context): String {
    val home = LayoutRepository(context).current()
    val placed = home.items.flatMap { if (it is HomeItem.Stack) it.widgets else listOf(it) }
    fun idsOf(kind: KirieWidget) = placed.filter { it is HomeItem.Builtin && it.kind == kind }.map { it.id }
    return Backup.build(
        SettingsRepository(context).exportJson(), home,
        OverridesRepository(context).overrides.first(),
        notes = NoteStore.export(context, idsOf(KirieWidget.NOTE)),
        clocks = WorldClock.export(context, idsOf(KirieWidget.WORLD_CLOCK)),
        widgets = WidgetStore.export(context, placed.map { it.id }),
    ).toString(2)
}

/**
 * Writes a backup file to Downloads once a week (Ultimate), the same file each time.
 * Android 10 and later: older ones want a storage permission for Downloads.
 */
object AutoBackup {
    private const val WORK = "kirie-auto-backup"
    private const val NAME = "kirie-auto-backup.json"

    val supported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    private fun prefs(context: Context) = context.getSharedPreferences("auto_backup", Context.MODE_PRIVATE)

    fun isOn(context: Context): Boolean = prefs(context).getBoolean("on", false)

    /** When the file was last written, or 0. */
    fun lastSaved(context: Context): Long = prefs(context).getLong("last", 0)

    fun setOn(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean("on", on).apply()
        val work = WorkManager.getInstance(context)
        if (on) {
            // The first one runs straight away.
            work.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, PeriodicWorkRequestBuilder<AutoBackupWorker>(7, TimeUnit.DAYS).build())
        } else {
            work.cancelUniqueWork(WORK)
        }
    }

    /**
     * Queues the weekly backup again if it is on and nothing is queued. Android's own backup brings the
     * switch to a new phone, but not the queued work, so this runs each time Kirie starts.
     */
    fun ensureScheduled(context: Context) {
        if (!isOn(context)) return
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<AutoBackupWorker>(7, TimeUnit.DAYS).build())
    }

    internal suspend fun run(context: Context) = withContext(Dispatchers.IO) {
        if (!isOn(context) || !Ultimate.get(context).owned) return@withContext
        val previous = prefs(context).getString("uri", null)?.let(Uri::parse)
        val uri = BackupFile.saveToDownloads(context, NAME, backupText(context))
        if (!prefs(context).edit().putString("uri", uri.toString()).putLong("last", System.currentTimeMillis()).commit()) {
            throw java.io.IOException("Couldn't record the new backup")
        }
        // Keep the previous good copy until both the new file and its reference are durable.
        if (previous != null && previous != uri) {
            runCatching { context.contentResolver.delete(previous, null, null) }
                .onFailure { Log.w("KirieBackup", "Couldn't remove the earlier automatic backup", it) }
        }
    }
}

class AutoBackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        AutoBackup.run(applicationContext)
        Result.success()
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("KirieBackup", "Automatic backup failed", e)
        if (runAttemptCount < 3) Result.retry() else Result.failure()
    }
}
