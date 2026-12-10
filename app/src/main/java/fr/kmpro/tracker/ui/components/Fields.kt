package fr.kmpro.tracker.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import fr.kmpro.tracker.domain.Dates
import fr.kmpro.tracker.domain.Money
import fr.kmpro.tracker.ui.theme.LocalNeon
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun neonFieldColors() = LocalNeon.current.let { n ->
    OutlinedTextFieldDefaults.colors(
        focusedBorderColor = n.cyan,
        unfocusedBorderColor = n.glassBorder,
        focusedLabelColor = n.cyan,
        unfocusedLabelColor = n.textMuted,
        cursorColor = n.cyan,
        focusedTextColor = n.text,
        unfocusedTextColor = n.text,
        disabledTextColor = n.textMuted,
        disabledBorderColor = n.glassBorder.copy(alpha = 0.3f),
        disabledLabelColor = n.textMuted,
        focusedContainerColor = n.glass,
        unfocusedContainerColor = n.glass.copy(alpha = n.glass.alpha * 0.5f),
        disabledContainerColor = n.glass.copy(alpha = n.glass.alpha * 0.3f),
    )
}

@Composable
fun NeonTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardType: KeyboardType = KeyboardType.Text,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.Sentences,
    suffix: String? = null,
    supporting: String? = null,
    isError: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        singleLine = singleLine,
        minLines = minLines,
        isError = isError,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, capitalization = capitalization),
        suffix = suffix?.let { { Text(it) } },
        supportingText = supporting?.let { { Text(it) } },
        trailingIcon = trailing,
        colors = neonFieldColors(),
        shape = MaterialTheme.shapes.medium,
    )
}

/** Champ décimal (virgule acceptée) synchronisé avec une valeur numérique. */
@Composable
fun DecimalField(
    value: Double?,
    onValue: (Double?) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    suffix: String? = null,
    decimals: Int = 2,
    supporting: String? = null,
    isError: Boolean = false,
) {
    fun fmt(v: Double?): String = when {
        v == null -> ""
        v == Math.floor(v) && !v.isInfinite() -> v.toLong().toString()
        else -> String.format(java.util.Locale.FRANCE, "%.${decimals}f", v).trimEnd('0').trimEnd(',')
    }
    var text by remember { mutableStateOf(fmt(value)) }
    LaunchedEffect(value) {
        if (Money.parse(text) != value) text = fmt(value)
    }
    NeonTextField(
        value = text,
        onValueChange = { t ->
            val filtered = t.filter { it.isDigit() || it == ',' || it == '.' || it == '-' }
            text = filtered
            onValue(Money.parse(filtered))
        },
        label = label, modifier = modifier, enabled = enabled, keyboardType = KeyboardType.Decimal,
        suffix = suffix, supporting = supporting, isError = isError,
    )
}

/** Montant en euros stocké en centimes. */
@Composable
fun MoneyField(cents: Long, onCents: (Long) -> Unit, label: String, modifier: Modifier = Modifier, enabled: Boolean = true, supporting: String? = null, isError: Boolean = false) {
    DecimalField(
        value = if (cents == 0L) null else Money.fromCents(cents),
        onValue = { onCents(if (it == null) 0 else Money.toCents(it)) },
        label = label, modifier = modifier, enabled = enabled, suffix = "€", supporting = supporting, isError = isError,
    )
}

@Composable
fun IntField(value: Int?, onValue: (Int?) -> Unit, label: String, modifier: Modifier = Modifier, enabled: Boolean = true, suffix: String? = null) {
    var text by remember { mutableStateOf(value?.toString() ?: "") }
    LaunchedEffect(value) { if (text.toIntOrNull() != value) text = value?.toString() ?: "" }
    NeonTextField(
        value = text,
        onValueChange = { t -> text = t.filter { it.isDigit() }; onValue(text.toIntOrNull()) },
        label = label, modifier = modifier, enabled = enabled, keyboardType = KeyboardType.Number, suffix = suffix,
    )
}

/** Champ texte avec suggestions issues des saisies précédentes. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutoCompleteField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    suggestions: List<String>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    val filtered = remember(value, suggestions) {
        if (value.isBlank()) suggestions.take(8)
        else suggestions.filter { it.contains(value, ignoreCase = true) && !it.equals(value, ignoreCase = true) }.take(8)
    }
    ExposedDropdownMenuBox(expanded = expanded && filtered.isNotEmpty() && enabled, onExpandedChange = { expanded = it }, modifier = modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = { onValueChange(it); expanded = true },
            label = { Text(label) },
            singleLine = true,
            enabled = enabled,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryEditable, enabled),
            colors = neonFieldColors(),
            shape = MaterialTheme.shapes.medium,
        )
        ExposedDropdownMenu(expanded = expanded && filtered.isNotEmpty() && enabled, onDismissRequest = { expanded = false }) {
            filtered.forEach { s ->
                DropdownMenuItem(text = { Text(s) }, onClick = { onValueChange(s); expanded = false })
            }
        }
    }
}

/** Liste déroulante générique. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> DropdownField(
    label: String,
    options: List<T>,
    selected: T?,
    optionLabel: (T) -> String,
    onSelect: (T?) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    noneLabel: String? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded && enabled, onExpandedChange = { if (enabled) expanded = it }, modifier = modifier) {
        OutlinedTextField(
            value = selected?.let(optionLabel) ?: (noneLabel ?: ""),
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled),
            colors = neonFieldColors(),
            shape = MaterialTheme.shapes.medium,
            singleLine = true,
        )
        ExposedDropdownMenu(expanded = expanded && enabled, onDismissRequest = { expanded = false }) {
            if (noneLabel != null) DropdownMenuItem(text = { Text(noneLabel) }, onClick = { onSelect(null); expanded = false })
            options.forEach { o ->
                DropdownMenuItem(text = { Text(optionLabel(o)) }, onClick = { onSelect(o); expanded = false })
            }
        }
    }
}

/** Champ cliquable en lecture seule (ouvre un sélecteur). */
@Composable
private fun PickerField(text: String, label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier, enabled: Boolean, onClick: () -> Unit) {
    Box(modifier) {
        OutlinedTextField(
            value = text, onValueChange = {}, readOnly = true, enabled = enabled,
            label = { Text(label) }, trailingIcon = { Icon(icon, null) },
            modifier = Modifier.fillMaxWidth(), colors = neonFieldColors(), shape = MaterialTheme.shapes.medium, singleLine = true,
        )
        Box(Modifier.matchParentSize().clickable(enabled = enabled, onClick = onClick))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(label: String, epochDay: Long?, onChange: (Long?) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, clearable: Boolean = false) {
    var open by remember { mutableStateOf(false) }
    PickerField(epochDay?.let { Dates.formatEpochDay(it) } ?: "", label, Icons.Filled.CalendarMonth, modifier, enabled) { open = true }
    if (open) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = (epochDay ?: LocalDate.now().toEpochDay()) * 86_400_000L,
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        onChange(Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay())
                    }
                    open = false
                }) { Text("OK") }
            },
            dismissButton = {
                Row {
                    if (clearable) TextButton(onClick = { onChange(null); open = false }) { Text("Effacer") }
                    TextButton(onClick = { open = false }) { Text("Annuler") }
                }
            },
        ) { DatePicker(state = state, showModeToggle = true) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeField(label: String, minutes: Int?, onChange: (Int?) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    var open by remember { mutableStateOf(false) }
    PickerField(Dates.formatMinutes(minutes), label, Icons.Filled.Schedule, modifier, enabled) { open = true }
    if (open) {
        val state = rememberTimePickerState(initialHour = (minutes ?: 480) / 60, initialMinute = (minutes ?: 0) % 60, is24Hour = true)
        AlertDialog(
            onDismissRequest = { open = false },
            confirmButton = { TextButton(onClick = { onChange(state.hour * 60 + state.minute); open = false }) { Text("OK") } },
            dismissButton = {
                Row {
                    TextButton(onClick = { onChange(null); open = false }) { Text("Effacer") }
                    TextButton(onClick = { open = false }) { Text("Annuler") }
                }
            },
            text = { TimePicker(state = state) },
        )
    }
}

@Composable
fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, subtitle: String? = null, enabled: Boolean = true) {
    val neon = LocalNeon.current
    Row(
        modifier.fillMaxWidth().clickable(enabled = enabled) { onChange(!checked) }.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = neon.text)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = neon.textMuted)
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked, onCheckedChange = onChange, enabled = enabled,
            colors = SwitchDefaults.colors(checkedThumbColor = neon.bg, checkedTrackColor = neon.cyan, uncheckedTrackColor = neon.glass),
        )
    }
}

@Composable
fun FormRow(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp), content = content)
}

@Composable
fun FormSpacer() = Spacer(Modifier.padding(4.dp))

@Composable
fun DropIcon() = Icon(Icons.Filled.ArrowDropDown, null)
