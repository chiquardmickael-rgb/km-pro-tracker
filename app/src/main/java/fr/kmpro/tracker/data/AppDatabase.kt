package fr.kmpro.tracker.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration

/**
 * Base locale. Règle d'or : à chaque changement de schéma, incrémenter [version] ET ajouter une
 * [Migration] dans [MIGRATIONS] — jamais de fallbackToDestructiveMigration (aucune perte de données).
 * Les schémas exportés sont versionnés dans app/schemas/.
 */
@Database(
    entities = [
        Vehicle::class, Client::class, Category::class, Trip::class, TrackPoint::class,
        Expense::class, Attachment::class, FavoriteRoute::class, RateScale::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun vehicles(): VehicleDao
    abstract fun clients(): ClientDao
    abstract fun categories(): CategoryDao
    abstract fun trips(): TripDao
    abstract fun trackPoints(): TrackPointDao
    abstract fun expenses(): ExpenseDao
    abstract fun attachments(): AttachmentDao
    abstract fun favorites(): FavoriteDao
    abstract fun rateScales(): RateScaleDao

    companion object {
        const val NAME = "kmpro.db"

        /** Migrations futures : ajouter ici MIGRATION_1_2, etc. */
        val MIGRATIONS: Array<Migration> = arrayOf()

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, NAME)
                .addMigrations(*MIGRATIONS)
                .build()
    }
}
