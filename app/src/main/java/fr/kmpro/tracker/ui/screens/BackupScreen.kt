package fr.kmpro.tracker.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import fr.kmpro.tracker.KmProApp
import fr.kmpro.tracker.export.AutoBackupWorker
import fr.kmpro.tracker.export.BackupData
import fr.kmpro.tracker.export.BackupManager
import fr.kmpro.tracker.export.CsvWriter
import fr.kmpro.tracker.export.XlsxWriter
import fr.kmpro.tracker.ui.MainViewModel
import fr.kmpro.tracker.ui.NeonTopBar
import fr.kmpro.tracker.ui.formatTimestamp
import fr.kmpro.tracker.ui.components.GhostButton
import fr.kmpro.tracker.ui.components.GlassCard
import fr.kmpro.tracker.ui.components.IntField
import fr.kmpro.tracker.ui.components.LocalUndo
import fr.kmpro.tracker.ui.components.NeonButton
import fr.kmpro.tracker.ui.components.SectionTitle
import fr.kmpro.tracker.ui.components.SwitchRow
import fr.kmpro.tracker.ui.theme.LocalNeon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BackupScreen(vm: MainViewModel, onBack: () -> Unit) {
    val neon = LocalNeon.current
    val ctx = LocalContext.current
    val undo = LocalUndo.current
    val scope = rememberCoroutineScope()
    val s by vm.settings.collectAsState()
    val container = KmProApp.instance.container
    val bm = remember { BackupManager(ctx.applicationContext, container) }
    var busy by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<BackupData?>(null) }
    val stamp = SimpleDateFormat("yyyyMMdd", Locale.FRANCE).format(Date())

    fun work(label: String, block: suspend () -> String) {
        busy = true
        scope.launch {
            val r = runCatching { withContext(Dispatchers.IO) { block() } }
            busy = false
            undo.message(r.getOrElse { "$label : échec (${it.message})" })
        }
    }

    fun tables() = Triple(vm.trips.value, vm.expenses.value, vm.ik.value).let { (t, e, ik) ->
        val v = vm.vehicles.value.associateBy { it.id }
        val c = vm.clients.value.associateBy { it.id }
        val k = vm.categories.value.associateBy { it.id }
        listOf(bm.tripsTable(t, v, c, k, ik), bm.expensesTable(e, t.associateBy { it.id }, c, k))
    }

    val zipOut = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) work("Sauvegarde") { ctx.contentResolver.openOutputStream(uri)!!.use { bm.writeZip(it) }; "Sauvegarde complète enregistrée" }
    }
    val jsonOut = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) work("Export JSON") { ctx.contentResolver.openOutputStream(uri)!!.use { bm.exportJson(it) }; "Export JSON enregistré" }
    }
    val csvTrips = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) work("Export CSV") { ctx.contentResolver.openOutputStream(uri)!!.use { CsvWriter.write(tables()[0], it) }; "CSV des déplacements enregistré" }
    }
    val csvExp = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) work("Export CSV") { ctx.contentResolver.openOutputStream(uri)!!.use { CsvWriter.write(tables()[1], it) }; "CSV des frais enregistré" }
    }
    val xlsxOut = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")) { uri ->
        if (uri != null) work("Export Excel") { ctx.contentResolver.openOutputStream(uri)!!.use { XlsxWriter.write(tables(), it) }; "Classeur Excel enregistré" }
    }
    val restoreIn = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                val r = runCatching {
                    withContext(Dispatchers.IO) {
                        val name = bm.displayName(uri).lowercase()
                        ctx.contentResolver.openInputStream(uri)!!.use { bm.read(it, isZip = !name.endsWith(".json")) }
                    }
                }
                busy = false
                r.onSuccess { pending = it }.onFailure { undo.message("Fichier illisible : ${it.message}") }
            }
        }
    }
    val csvIn = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) work("Import CSV") {
            val text = ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
            "Importé : " + bm.importCsv(text)
        }
    }
    val treePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
            vm.updateSettings { it.copy(autoBackupTreeUri = uri.toString(), autoBackupEnabled = true) }
            AutoBackupWorker.schedule(ctx, true, s.autoBackupDays)
            undo.message("Dossier de sauvegarde automatique choisi")
        }
    }

    Column(Modifier.fillMaxSize()) {
        NeonTopBar("Sauvegarde et exports", onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 140.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (busy) item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { CircularProgressIndicator(color = neon.cyan) } }
            item {
                GlassCard(Modifier.fillMaxWidth(), tilt = false, accent = neon.green) {
                    SectionTitle("Sauvegarde complète")
                    Text(
                        "Base de données + photos + justificatifs dans un fichier .zip. Choisissez Google Drive ou un autre emplacement dans le sélecteur Android.",
                        style = MaterialTheme.typography.bodySmall, color = neon.textMuted,
                    )
                    Spacer(Modifier.height(8.dp))
                    NeonButton("Sauvegarder (.zip)", { zipOut.launch("KmPro-sauvegarde-$stamp.zip") }, Modifier.fillMaxWidth(), icon = Icons.Filled.Backup, color = neon.green, color2 = neon.cyan)
                    Spacer(Modifier.height(8.dp))
                    GhostButton("Restaurer / importer (.zip ou .json)", { restoreIn.launch(arrayOf("application/zip", "application/json", "application/octet-stream", "*/*")) }, Modifier.fillMaxWidth(), icon = Icons.Filled.Restore)
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth(), tilt = false) {
                    SectionTitle("Sauvegarde automatique")
                    SwitchRow("Activer", s.autoBackupEnabled, { on ->
                        if (on && s.autoBackupTreeUri.isBlank()) treePicker.launch(null)
                        else { vm.updateSettings { it.copy(autoBackupEnabled = on) }; AutoBackupWorker.schedule(ctx, on, s.autoBackupDays) }
                    })
                    IntField(s.autoBackupDays, { d -> val days = (d ?: 7).coerceIn(1, 30); vm.updateSettings { it.copy(autoBackupDays = days) }; if (s.autoBackupEnabled) AutoBackupWorker.schedule(ctx, true, days) }, "Fréquence", suffix = "jour(s)")
                    Spacer(Modifier.height(6.dp))
                    GhostButton(if (s.autoBackupTreeUri.isBlank()) "Choisir le dossier" else "Changer de dossier", { treePicker.launch(null) }, Modifier.fillMaxWidth())
                    if (s.autoBackupEnabled) {
                        Spacer(Modifier.height(6.dp))
                        GhostButton("Sauvegarder maintenant", { AutoBackupWorker.runNow(ctx); undo.message("Sauvegarde lancée") }, Modifier.fillMaxWidth())
                    }
                    Text("Dernière sauvegarde automatique : ${formatTimestamp(s.lastAutoBackup)}", style = MaterialTheme.typography.bodySmall, color = neon.textMuted)
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth(), tilt = false, accent = neon.magenta) {
                    SectionTitle("Exports")
                    GhostButton("Excel (.xlsx) — déplacements + frais", { xlsxOut.launch("KmPro-$stamp.xlsx") }, Modifier.fillMaxWidth(), icon = Icons.Filled.TableChart, color = neon.green)
                    Spacer(Modifier.height(8.dp))
                    GhostButton("CSV des déplacements", { csvTrips.launch("KmPro-deplacements-$stamp.csv") }, Modifier.fillMaxWidth(), icon = Icons.Filled.FileDownload)
                    Spacer(Modifier.height(8.dp))
                    GhostButton("CSV des frais", { csvExp.launch("KmPro-frais-$stamp.csv") }, Modifier.fillMaxWidth(), icon = Icons.Filled.FileDownload)
                    Spacer(Modifier.height(8.dp))
                    GhostButton("JSON complet", { jsonOut.launch("KmPro-$stamp.json") }, Modifier.fillMaxWidth(), icon = Icons.Filled.FileDownload)
                    Text("CSV : séparateur « ; », UTF-8 avec BOM (ouverture directe dans Excel).", style = MaterialTheme.typography.bodySmall, color = neon.textMuted)
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth(), tilt = false, accent = neon.violet) {
                    SectionTitle("Import CSV")
                    Text("Ajoute les lignes d'un CSV exporté par l'application (déplacements ou frais) aux données existantes.", style = MaterialTheme.typography.bodySmall, color = neon.textMuted)
                    Spacer(Modifier.height(8.dp))
                    GhostButton("Importer un CSV", { csvIn.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*")) }, Modifier.fillMaxWidth(), icon = Icons.Filled.FileUpload, color = neon.violet)
                }
            }
        }
    }

    pending?.let { d ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Restaurer la sauvegarde ?") },
            text = {
                Text(
                    "Sauvegarde du ${formatTimestamp(d.exportedAt)} (v${d.appVersion}) : ${d.trips.size} déplacements, ${d.expenses.size} frais, ${d.vehicles.size} véhicules.\n\n" +
                        "« Remplacer » efface les données actuelles. « Fusionner » ajoute les éléments de la sauvegarde aux données actuelles.",
                )
            },
            confirmButton = {
                Row {
                    TextButton(onClick = { pending = null; work("Fusion") { "Fusion terminée : " + bm.restoreMerge(d) } }) { Text("Fusionner") }
                    TextButton(onClick = { pending = null; work("Restauration") { "Restauration terminée : " + bm.restoreReplace(d) } }) { Text("Remplacer", color = neon.error) }
                }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Annuler") } },
        )
    }
}
