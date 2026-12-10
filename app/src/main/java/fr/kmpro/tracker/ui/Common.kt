package fr.kmpro.tracker.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import fr.kmpro.tracker.KmProApp
import fr.kmpro.tracker.data.Attachment
import fr.kmpro.tracker.data.Category
import fr.kmpro.tracker.data.Client
import fr.kmpro.tracker.data.Expense
import fr.kmpro.tracker.data.OwnerType
import fr.kmpro.tracker.data.Trip
import fr.kmpro.tracker.data.Vehicle
import fr.kmpro.tracker.data.km
import fr.kmpro.tracker.data.title
import fr.kmpro.tracker.domain.Dates
import fr.kmpro.tracker.domain.IkResult
import fr.kmpro.tracker.domain.Money
import fr.kmpro.tracker.domain.TripStatus
import fr.kmpro.tracker.ui.components.CategoryIcons
import fr.kmpro.tracker.ui.components.GhostButton
import fr.kmpro.tracker.ui.components.GlassCard
import fr.kmpro.tracker.ui.components.IconBubble
import fr.kmpro.tracker.ui.components.LocalUndo
import fr.kmpro.tracker.ui.components.StatusBadge
import fr.kmpro.tracker.ui.theme.LocalNeon
import fr.kmpro.tracker.ui.theme.NeonPalette
import fr.kmpro.tracker.ui.theme.Orbitron
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun statusColor(s: TripStatus, n: NeonPalette): Color = when (s) {
    TripStatus.DRAFT -> n.textMuted
    TripStatus.VALIDATED -> n.cyan
    TripStatus.SENT -> n.violet
    TripStatus.REIMBURSED -> n.green
}

fun formatTimestamp(ms: Long): String =
    if (ms <= 0) "—" else SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE).format(Date(ms))

@Composable
fun NeonTopBar(title: String, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    val neon = LocalNeon.current
    Row(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(neon.bg.copy(alpha = 0.92f), neon.bg.copy(alpha = 0.6f))))
            .statusBarsPadding()
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .height(52.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour", tint = neon.cyan) }
        else Spacer(Modifier.width(12.dp))
        Text(
            title.uppercase(), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium.copy(fontFamily = Orbitron, fontWeight = FontWeight.Bold),
            color = neon.text, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        actions()
    }
}

/** Ligne d'un déplacement (listes, tableau de bord). */
@Composable
fun TripRow(
    trip: Trip,
    ik: IkResult?,
    client: Client?,
    category: Category?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {},
) {
    val neon = LocalNeon.current
    GlassCard(modifier.fillMaxWidth(), onClick = onClick, contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp), tilt = true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBubble(CategoryIcons.get(category?.icon ?: "car"), neon.cyan)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(trip.title, style = MaterialTheme.typography.titleSmall, color = neon.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val sub = listOfNotNull(
                    Dates.formatEpochDay(trip.date),
                    client?.name,
                    trip.purpose.takeIf { it.isNotBlank() && trip.title != it },
                ).joinToString(" • ")
                Text(sub, style = MaterialTheme.typography.bodySmall, color = neon.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusBadge(trip.status.label, statusColor(trip.status, neon))
                    if (trip.roundTrip) StatusBadge("A/R", neon.violet)
                    if (trip.rebillable) StatusBadge("Refacturable", neon.warn)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(Money.formatKm(trip.km), fontFamily = Orbitron, fontWeight = FontWeight.Bold, color = neon.cyan, style = MaterialTheme.typography.bodyMedium)
                Text(ik?.let { Money.format(it.amount) } ?: "—", color = neon.green, style = MaterialTheme.typography.labelLarge)
            }
            trailing()
        }
    }
}

@Composable
fun ExpenseRow(
    e: Expense,
    category: Category?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    hasReceipt: Boolean = false,
    trailing: @Composable () -> Unit = {},
) {
    val neon = LocalNeon.current
    GlassCard(modifier.fillMaxWidth(), onClick = onClick, accent = neon.magenta, contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBubble(CategoryIcons.get(category?.icon), neon.magenta)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    e.label.ifBlank { category?.name ?: "Frais" }, style = MaterialTheme.typography.titleSmall, color = neon.text,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOf(Dates.formatEpochDay(e.date), e.supplier, e.payment.label).filter { it.isNotBlank() }.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall, color = neon.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusBadge(e.status.label, statusColor(e.status, neon))
                    if (hasReceipt) StatusBadge("Justificatif", neon.green)
                    if (!e.payment.reimbursable) StatusBadge("Non remboursable", neon.textMuted)
                }
            }
            Text(Money.formatCents(e.amountCents), fontFamily = Orbitron, fontWeight = FontWeight.Bold, color = neon.magenta, style = MaterialTheme.typography.bodyMedium)
            trailing()
        }
    }
}

fun vehicleLabel(v: Vehicle): String = buildString {
    append(v.name.ifBlank { v.model })
    if (v.plate.isNotBlank()) append(" (").append(v.plate).append(")")
    append(" — ").append(v.fiscalHp).append(" CV")
}

/** Prise de photo avec demande de permission caméra au moment du besoin ; repli sur la galerie si refus. */
@Composable
fun rememberPhotoCapture(onPhoto: (File) -> Unit): () -> Unit {
    val ctx = LocalContext.current
    val files = KmProApp.instance.container.files
    val undo = LocalUndo.current
    val scope = rememberCoroutineScope()
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    val take = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val f = pending?.let { File(it) }
        pending = null
        if (ok && f != null && f.exists() && f.length() > 0) {
            scope.launch {
                withContext(Dispatchers.IO) { files.compressImage(f) }
                onPhoto(f)
            }
        } else f?.delete()
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val r = withContext(Dispatchers.IO) { files.importUri(uri) }
            if (r != null) onPhoto(r.first)
        }
    }
    fun launchCamera() {
        val f = files.newPhotoFile()
        pending = f.path
        try { take.launch(files.uriFor(f)) } catch (e: ActivityNotFoundException) {
            undo.message("Aucune application photo : choisissez une image.")
            gallery.launch("image/*")
        }
    }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launchCamera() else {
            undo.message("Caméra refusée : sélection d'une image dans la galerie.")
            gallery.launch("image/*")
        }
    }
    return {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) launchCamera()
        else perm.launch(Manifest.permission.CAMERA)
    }
}

fun openFile(ctx: android.content.Context, file: File, mime: String) {
    val uri = KmProApp.instance.container.files.uriFor(file)
    val i = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { ctx.startActivity(Intent.createChooser(i, "Ouvrir").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** Section des pièces jointes (photos, PDF) d'un élément. */
@Composable
fun AttachmentsSection(vm: MainViewModel, ownerType: OwnerType, ownerId: Long, enabled: Boolean, title: String = "Justificatifs / pièces jointes", photoLabel: String = "") {
    val neon = LocalNeon.current
    val ctx = LocalContext.current
    val list by remember(ownerId) { vm.repo.attachmentsFor(ownerType, ownerId) }.collectAsState(initial = emptyList())
    val files = KmProApp.instance.container.files
    val scope = rememberCoroutineScope()
    var viewing by remember { mutableStateOf<Attachment?>(null) }
    val capture = rememberPhotoCapture { f ->
        scope.launch { vm.repo.addAttachment(ownerType, ownerId, files.relativePath(f), "image/jpeg", photoLabel) }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val r = withContext(Dispatchers.IO) { files.importUri(uri) }
            if (r != null) vm.repo.addAttachment(ownerType, ownerId, files.relativePath(r.first), r.second, photoLabel)
        }
    }
    Column {
        Text(title, style = MaterialTheme.typography.titleSmall, color = neon.text)
        Spacer(Modifier.height(6.dp))
        if (list.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(list, key = { it.id }) { a ->
                    Box(
                        Modifier.size(84.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, neon.glassBorder, RoundedCornerShape(12.dp))
                            .background(neon.glass).clickable {
                                if (a.mime.startsWith("image")) viewing = a else openFile(ctx, files.resolve(a.path), a.mime)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (a.mime.startsWith("image")) AsyncImage(model = files.resolve(a.path), contentDescription = a.label, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        else Icon(Icons.Filled.PictureAsPdf, null, tint = neon.magenta, modifier = Modifier.size(36.dp))
                        if (a.label.isNotBlank()) Text(
                            a.label, style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1,
                            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(alpha = 0.55f)).padding(2.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GhostButton("Photo", capture, icon = Icons.Filled.PhotoCamera, enabled = enabled, modifier = Modifier.weight(1f))
            GhostButton("Fichier / PDF", { picker.launch(arrayOf("image/*", "application/pdf")) }, icon = Icons.Filled.AttachFile, enabled = enabled, modifier = Modifier.weight(1f))
        }
    }
    viewing?.let { a ->
        Dialog(onDismissRequest = { viewing = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                AsyncImage(model = files.resolve(a.path), contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                Row(Modifier.align(Alignment.TopEnd).statusBarsPadding()) {
                    if (enabled) IconButton(onClick = {
                        scope.launch { vm.repo.deleteAttachment(a) }
                        viewing = null
                    }) { Icon(Icons.Filled.Delete, "Supprimer", tint = Color.White) }
                    IconButton(onClick = { viewing = null }) { Icon(Icons.Filled.Close, "Fermer", tint = Color.White) }
                }
            }
        }
    }
}
