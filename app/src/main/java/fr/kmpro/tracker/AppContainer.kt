package fr.kmpro.tracker

import android.content.Context
import fr.kmpro.tracker.data.AppDatabase
import fr.kmpro.tracker.data.FileStore
import fr.kmpro.tracker.data.Repository
import fr.kmpro.tracker.data.SettingsStore

/** Injection de dépendances manuelle (simple et sans génération de code). */
class AppContainer(context: Context) {
    val db: AppDatabase = AppDatabase.build(context)
    val settings = SettingsStore(context)
    val files = FileStore(context)
    val repository = Repository(db, settings, files)
}
