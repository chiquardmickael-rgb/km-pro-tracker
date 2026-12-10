package fr.kmpro.tracker.export

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import fr.kmpro.tracker.KmProApp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Sauvegarde automatique planifiée vers un dossier choisi par l'utilisateur (ex. Google Drive). */
class AutoBackupWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as KmProApp
        val c = app.container
        val st = c.settings.current()
        if (!st.autoBackupEnabled || st.autoBackupTreeUri.isBlank()) return Result.success()
        return runCatching {
            val tree = Uri.parse(st.autoBackupTreeUri)
            val dir = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
            val name = "KmPro-sauvegarde-" + SimpleDateFormat("yyyyMMdd-HHmm", Locale.FRANCE).format(Date()) + ".zip"
            val doc = DocumentsContract.createDocument(applicationContext.contentResolver, dir, "application/zip", name) ?: error("création impossible")
            applicationContext.contentResolver.openOutputStream(doc)!!.use { BackupManager(applicationContext, c).writeZip(it) }
            c.settings.update { it.copy(lastAutoBackup = System.currentTimeMillis()) }
            Result.success()
        }.getOrElse { if (runAttemptCount < 3) Result.retry() else Result.failure() }
    }

    companion object {
        private const val NAME = "auto-backup"

        fun schedule(ctx: Context, enabled: Boolean, days: Int) {
            val wm = WorkManager.getInstance(ctx)
            if (!enabled) { wm.cancelUniqueWork(NAME); return }
            val req = PeriodicWorkRequestBuilder<AutoBackupWorker>(days.coerceIn(1, 30).toLong(), TimeUnit.DAYS).build()
            wm.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, req)
        }

        fun runNow(ctx: Context) {
            WorkManager.getInstance(ctx).enqueue(androidx.work.OneTimeWorkRequestBuilder<AutoBackupWorker>().build())
        }
    }
}
