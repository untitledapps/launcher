package app.untitledlauncher.system

import app.untitledlauncher.search.Money
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import app.untitledlauncher.LauncherApp
import app.untitledlauncher.R
import io.github.untitledapps.kit.backup.BackupSource
import io.github.untitledapps.kit.backup.backUpNow
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

/** The launcher's data, as the kit's backups take it. */
class LauncherBackups(private val app: LauncherApp) : BackupSource {
    override val appName = "Untitled Launcher"
    override val fileName = "untitled-launcher"
    override val replaceText = R.string.import_confirm

    override val folder get() = app.store.settings.value.backupFolder
    override val lastAt get() = app.store.settings.value.lastBackupAt

    override fun chooseFolder(folder: String?) {
        app.store.updateSettings { it.copy(backupFolder = folder) }
        AutoBackup.schedule(app, folder != null)
    }

    override suspend fun backedUp(at: Long) {
        app.store.updateSettings { it.copy(lastBackupAt = at) }
        app.store.written()
    }

    override fun export(): String = app.store.exportJson()

    override fun read(json: String): (() -> String)? {
        val backup = app.store.readBackup(json) ?: return null
        return {
            val place = app.store.settings.value.weatherPlace
            app.store.restore(backup)
            // What was fetched for the settings before.
            val s = app.store.settings.value
            if (!s.weather || s.weatherPlace != place) app.weather.forget()
            app.weather.refresh()
            if (!s.quickAnswers || !s.currencies) Money.forget(app)
            app.icons.clear()
            app.getString(R.string.backup_restored)
        }
    }
}

/**
 * The daily job, by Android's own scheduler: a whole library for one job a day would only make the
 * launcher heavier. It doesn't outlive a restart of the phone by itself, but the launcher starts
 * with the phone and [resume]s it.
 */
object AutoBackup {
    internal const val JOB = 1

    /** Starts or stops it. */
    fun schedule(context: Context, enabled: Boolean) {
        val jobs = context.getSystemService(JobScheduler::class.java)
        if (enabled) jobs.schedule(JobInfo.Builder(JOB, ComponentName(context, BackupJob::class.java)).setPeriodic(TimeUnit.DAYS.toMillis(1)).build())
        else jobs.cancel(JOB)
    }

    /** Backups on with no job waiting (the phone restarted): started again, its day not begun anew otherwise. */
    fun resume(context: Context, enabled: Boolean) {
        if (enabled && context.getSystemService(JobScheduler::class.java).getPendingJob(JOB) == null) schedule(context, true)
    }
}

class BackupJob : JobService() {
    private var work: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        val app = application as LauncherApp
        val backups = LauncherBackups(app)
        if (backups.folder == null) return false
        work = app.scope.launch {
            // The folder briefly out of reach: tried again later.
            val ok = runCatching { backups.backUpNow(app) }.isSuccess
            jobFinished(params, !ok)
        }
        return true
    }

    /** Asked to stop: what's being written goes to its end, the job comes back. */
    override fun onStopJob(params: JobParameters): Boolean = true
}
