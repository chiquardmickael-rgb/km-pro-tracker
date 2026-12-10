package fr.kmpro.tracker.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import fr.kmpro.tracker.BuildConfig
import fr.kmpro.tracker.KmProApp
import fr.kmpro.tracker.data.ThemeMode
import fr.kmpro.tracker.domain.IkMode
import fr.kmpro.tracker.ui.MainViewModel
import fr.kmpro.tracker.ui.NeonTopBar
import fr.kmpro.tracker.ui.components.DecimalField
import fr.kmpro.tracker.ui.components.FormRow
import fr.kmpro.tracker.ui.components.GhostButton
import fr.kmpro.tracker.ui.components.GlassCard
import fr.kmpro.tracker.ui.components.MoneyField
import fr.kmpro.tracker.ui.components.NeonChip
import fr.kmpro.tracker.ui.components.NeonTextField
import fr.kmpro.tracker.ui.components.SectionTitle
import fr.kmpro.tracker.ui.components.SwitchRow
import fr.kmpro.tracker.ui.theme.LocalNeon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(vm: MainViewModel, onBack: () -> Unit, onBackup: () -> Unit, onTrash: () -> Unit, onScales: () -> Unit) {
    val neon = LocalNeon.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val s by vm.settings.collectAsState()
    val files = KmProApp.instance.container.files
    fun upd(t: (fr.kmpro.tracker.data.AppSettings) -> fr.kmpro.tracker.data.AppSettings) = vm.updateSettings(t)
    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val r = withContext(Dispatchers.IO) { files.importUri(uri) }
            if (r != null) upd { it.copy(logoPath = files.relativePath(r.first)) }
        }
    }

    Column(Modifier.fillMaxSize()) {
        NeonTopBar("Paramètres", onBack = onBack)
        LazyColumn(Modifier.imePadding(), contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 140.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                GlassCard(Modifier.fillMaxWidth(), tilt = false) {
                    SectionTitle("Profil (en-tête des rapports)")
                    FormRow {
                        NeonTextField(s.firstName, { v -> upd { it.copy(firstName = v) } }, "Prénom", Modifier.weight(1f))
                        NeonTextField(s.lastName, { v -> upd { it.copy(lastName = v) } }, "Nom", Modifier.weight(1f))
                    }
                    FormRow {
                        NeonTextField(s.employeeId, { v -> upd { it.copy(employeeId = v) } }, "Matricule", Modifier.weight(1f))
                        NeonTextField(s.department, { v -> upd { it.copy(department = v) } }, "Service", Modifier.weight(1f))
                    }
                    NeonTextField(s.company, { v -> upd { it.copy(company = v) } }, "Entreprise")
                    Spacer(Modifier.height(6.dp))
                    NeonTextField(s.address, { v -> upd { it.copy(address = v) } }, "Adresse", singleLine = false)
                    Spacer(Modifier.height(6.dp))
                    NeonTextField(s.email, { v -> upd { it.copy(email = v) } }, "E-mail (facultatif)")
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (s.logoPath.isNotBlank()) AsyncImage(files.resolve(s.logoPath), "Logo", Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)))
                        GhostButton(if (s.logoPath.isBlank()) "Ajouter un logo" else "Changer le logo", { logoPicker.launch("image/*") }, icon = Icons.Filled.Image)
                        if (s.logoPath.isNotBlank()) GhostButton("Retirer", { upd { it.copy(logoPath = "") } }, color = neon.error)
                    }
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth(), tilt = false) {
                    SectionTitle("Indemnités kilométriques")
                    IkMode.entries.forEach { m -> NeonChip(m.label, s.ikMode == m, { upd { it.copy(ikMode = m) } }, Modifier.fillMaxWidth()) ; Spacer(Modifier.height(6.dp)) }
                    if (s.ikMode == IkMode.FIXED_RATE) DecimalField(s.fixedRatePerKm, { v -> upd { it.copy(fixedRatePerKm = v ?: 0.0) } }, "Taux employeur", suffix = "€/km", decimals = 4)
                    if (s.ikMode == IkMode.SCALE) GhostButton("Modifier les barèmes", onScales, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    DecimalField(s.commuteKm, { v -> upd { it.copy(commuteKm = v ?: 0.0) } }, "Trajet domicile-travail habituel (aller)", suffix = "km", decimals = 1)
                    SwitchRow("Déduire le domicile-travail par défaut", s.deductCommuteByDefault, { v -> upd { it.copy(deductCommuteByDefault = v) } }, subtitle = "Selon la règle de votre employeur")
                    SwitchRow("Aller-retour par défaut", s.defaultRoundTrip, { v -> upd { it.copy(defaultRoundTrip = v) } })
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth(), tilt = false) {
                    SectionTitle("Plafonds de frais (0 = aucun)")
                    MoneyField(s.mealCapCents, { v -> upd { it.copy(mealCapCents = v) } }, "Plafond repas (par couvert)")
                    FormRow {
                        MoneyField(s.hotelParisCapCents, { v -> upd { it.copy(hotelParisCapCents = v) } }, "Nuitée Paris / IDF", Modifier.weight(1f))
                        MoneyField(s.hotelProvinceCapCents, { v -> upd { it.copy(hotelProvinceCapCents = v) } }, "Nuitée province", Modifier.weight(1f))
                    }
                    DecimalField(s.defaultVatRate, { v -> upd { it.copy(defaultVatRate = v ?: 20.0) } }, "Taux de TVA par défaut", suffix = "%", decimals = 1)
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth(), tilt = false) {
                    SectionTitle("Apparence")
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { m -> NeonChip(m.label, s.themeMode == m, { upd { it.copy(themeMode = m) } }) }
                    }
                    SwitchRow("Réduire les animations", s.reduceAnimations, { v -> upd { it.copy(reduceAnimations = v) } }, subtitle = "Économise la batterie ; respecte aussi le réglage d'accessibilité Android")
                    SwitchRow("Parallaxe gyroscopique", s.gyroParallax, { v -> upd { it.copy(gyroParallax = v) } }, subtitle = "Les cartes suivent l'inclinaison du téléphone")
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth(), tilt = false) {
                    SectionTitle("Données")
                    SwitchRow("Verrouiller les lignes envoyées", s.lockSent, { v -> upd { it.copy(lockSent = v) } }, subtitle = "Lignes « Envoyé » / « Remboursé » en lecture seule (déverrouillables)")
                    GhostButton("Sauvegarde, restauration et exports", onBackup, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    GhostButton("Corbeille (30 jours)", onTrash, Modifier.fillMaxWidth(), color = neon.warn)
                    Spacer(Modifier.height(8.dp))
                    GhostButton("Optimisation de la batterie (suivi GPS)", {
                        runCatching { ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
                    }, Modifier.fillMaxWidth(), icon = Icons.Filled.BatteryAlert, color = neon.violet)
                    Spacer(Modifier.height(8.dp))
                    GhostButton("Autorisations de l'application", {
                        runCatching { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName))) }
                    }, Modifier.fillMaxWidth(), color = neon.violet)
                }
            }
            item {
                Text(
                    "KM Pro Tracker v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) — toutes les données restent sur ce téléphone. " +
                        "Seules les tuiles de carte OpenStreetMap sont téléchargées pour l'affichage du tracé.",
                    style = MaterialTheme.typography.bodySmall, color = neon.textMuted,
                )
            }
        }
    }
}
