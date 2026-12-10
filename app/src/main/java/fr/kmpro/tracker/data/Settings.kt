package fr.kmpro.tracker.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import fr.kmpro.tracker.domain.IkMode
import fr.kmpro.tracker.domain.IkSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

enum class ThemeMode(val label: String) { DARK("Sombre"), LIGHT("Clair"), SYSTEM("Système") }

@Serializable
data class AppSettings(
    // Profil (en-tête des rapports PDF)
    val lastName: String = "",
    val firstName: String = "",
    val employeeId: String = "",
    val department: String = "",
    val company: String = "",
    val address: String = "",
    val email: String = "",
    val logoPath: String = "",
    // Indemnités
    val ikMode: IkMode = IkMode.SCALE,
    val fixedRatePerKm: Double = 0.0,
    val commuteKm: Double = 0.0,
    val deductCommuteByDefault: Boolean = false,
    val defaultRoundTrip: Boolean = false,
    // Plafonds (centimes, 0 = pas de plafond)
    val mealCapCents: Long = 0,
    val hotelParisCapCents: Long = 0,
    val hotelProvinceCapCents: Long = 0,
    val defaultVatRate: Double = 20.0,
    // Apparence
    val themeMode: ThemeMode = ThemeMode.DARK,
    val reduceAnimations: Boolean = false,
    val gyroParallax: Boolean = true,
    // Divers
    val lockSent: Boolean = true,
    val markSentOnReport: Boolean = false,
    val nextReportNumber: Int = 1,
    val autoBackupEnabled: Boolean = false,
    val autoBackupTreeUri: String = "",
    val autoBackupDays: Int = 7,
    val lastAutoBackup: Long = 0,
    val seeded: Boolean = false,
    val batteryHintShown: Boolean = false,
) {
    val ik: IkSettings get() = IkSettings(ikMode, fixedRatePerKm)
    val fullName: String get() = listOf(firstName, lastName).filter { it.isNotBlank() }.joinToString(" ")
}

class SettingsStore(private val context: Context) {
    private object K {
        val lastName = stringPreferencesKey("lastName")
        val firstName = stringPreferencesKey("firstName")
        val employeeId = stringPreferencesKey("employeeId")
        val department = stringPreferencesKey("department")
        val company = stringPreferencesKey("company")
        val address = stringPreferencesKey("address")
        val email = stringPreferencesKey("email")
        val logoPath = stringPreferencesKey("logoPath")
        val ikMode = stringPreferencesKey("ikMode")
        val fixedRate = doublePreferencesKey("fixedRate")
        val commuteKm = doublePreferencesKey("commuteKm")
        val deductCommute = booleanPreferencesKey("deductCommute")
        val defaultRoundTrip = booleanPreferencesKey("defaultRoundTrip")
        val mealCap = longPreferencesKey("mealCap")
        val hotelParisCap = longPreferencesKey("hotelParisCap")
        val hotelProvinceCap = longPreferencesKey("hotelProvinceCap")
        val defaultVat = doublePreferencesKey("defaultVat")
        val theme = stringPreferencesKey("theme")
        val reduceAnim = booleanPreferencesKey("reduceAnim")
        val gyro = booleanPreferencesKey("gyro")
        val lockSent = booleanPreferencesKey("lockSent")
        val markSent = booleanPreferencesKey("markSent")
        val nextReport = intPreferencesKey("nextReport")
        val autoBackup = booleanPreferencesKey("autoBackup")
        val autoBackupUri = stringPreferencesKey("autoBackupUri")
        val autoBackupDays = intPreferencesKey("autoBackupDays")
        val lastAutoBackup = longPreferencesKey("lastAutoBackup")
        val seeded = booleanPreferencesKey("seeded")
        val batteryHint = booleanPreferencesKey("batteryHint")
    }

    val flow: Flow<AppSettings> = context.dataStore.data.map { p -> readFrom(p, AppSettings()) }

    suspend fun current(): AppSettings = flow.first()

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { p ->
            val s = transform(readFrom(p, AppSettings()))
            p[K.lastName] = s.lastName
            p[K.firstName] = s.firstName
            p[K.employeeId] = s.employeeId
            p[K.department] = s.department
            p[K.company] = s.company
            p[K.address] = s.address
            p[K.email] = s.email
            p[K.logoPath] = s.logoPath
            p[K.ikMode] = s.ikMode.name
            p[K.fixedRate] = s.fixedRatePerKm
            p[K.commuteKm] = s.commuteKm
            p[K.deductCommute] = s.deductCommuteByDefault
            p[K.defaultRoundTrip] = s.defaultRoundTrip
            p[K.mealCap] = s.mealCapCents
            p[K.hotelParisCap] = s.hotelParisCapCents
            p[K.hotelProvinceCap] = s.hotelProvinceCapCents
            p[K.defaultVat] = s.defaultVatRate
            p[K.theme] = s.themeMode.name
            p[K.reduceAnim] = s.reduceAnimations
            p[K.gyro] = s.gyroParallax
            p[K.lockSent] = s.lockSent
            p[K.markSent] = s.markSentOnReport
            p[K.nextReport] = s.nextReportNumber
            p[K.autoBackup] = s.autoBackupEnabled
            p[K.autoBackupUri] = s.autoBackupTreeUri
            p[K.autoBackupDays] = s.autoBackupDays
            p[K.lastAutoBackup] = s.lastAutoBackup
            p[K.seeded] = s.seeded
            p[K.batteryHint] = s.batteryHintShown
        }
    }

    private fun readFrom(p: Preferences, d: AppSettings) = AppSettings(
        lastName = p[K.lastName] ?: d.lastName,
        firstName = p[K.firstName] ?: d.firstName,
        employeeId = p[K.employeeId] ?: d.employeeId,
        department = p[K.department] ?: d.department,
        company = p[K.company] ?: d.company,
        address = p[K.address] ?: d.address,
        email = p[K.email] ?: d.email,
        logoPath = p[K.logoPath] ?: d.logoPath,
        ikMode = p[K.ikMode]?.let { runCatching { IkMode.valueOf(it) }.getOrNull() } ?: d.ikMode,
        fixedRatePerKm = p[K.fixedRate] ?: d.fixedRatePerKm,
        commuteKm = p[K.commuteKm] ?: d.commuteKm,
        deductCommuteByDefault = p[K.deductCommute] ?: d.deductCommuteByDefault,
        defaultRoundTrip = p[K.defaultRoundTrip] ?: d.defaultRoundTrip,
        mealCapCents = p[K.mealCap] ?: d.mealCapCents,
        hotelParisCapCents = p[K.hotelParisCap] ?: d.hotelParisCapCents,
        hotelProvinceCapCents = p[K.hotelProvinceCap] ?: d.hotelProvinceCapCents,
        defaultVatRate = p[K.defaultVat] ?: d.defaultVatRate,
        themeMode = p[K.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: d.themeMode,
        reduceAnimations = p[K.reduceAnim] ?: d.reduceAnimations,
        gyroParallax = p[K.gyro] ?: d.gyroParallax,
        lockSent = p[K.lockSent] ?: d.lockSent,
        markSentOnReport = p[K.markSent] ?: d.markSentOnReport,
        nextReportNumber = p[K.nextReport] ?: d.nextReportNumber,
        autoBackupEnabled = p[K.autoBackup] ?: d.autoBackupEnabled,
        autoBackupTreeUri = p[K.autoBackupUri] ?: d.autoBackupTreeUri,
        autoBackupDays = p[K.autoBackupDays] ?: d.autoBackupDays,
        lastAutoBackup = p[K.lastAutoBackup] ?: d.lastAutoBackup,
        seeded = p[K.seeded] ?: d.seeded,
        batteryHintShown = p[K.batteryHint] ?: d.batteryHintShown,
    )
}
