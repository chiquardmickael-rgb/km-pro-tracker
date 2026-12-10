package fr.kmpro.tracker.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VehicleDao {
    @Query("SELECT * FROM vehicles WHERE deletedAt IS NULL ORDER BY isDefault DESC, name")
    fun observeActive(): Flow<List<Vehicle>>
    @Query("SELECT * FROM vehicles WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observeTrash(): Flow<List<Vehicle>>
    @Query("SELECT * FROM vehicles WHERE id = :id") suspend fun get(id: Long): Vehicle?
    @Query("SELECT * FROM vehicles") suspend fun all(): List<Vehicle>
    @Insert suspend fun insert(v: Vehicle): Long
    @Update suspend fun update(v: Vehicle)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertAll(list: List<Vehicle>)
    @Query("UPDATE vehicles SET deletedAt = :now WHERE id = :id") suspend fun softDelete(id: Long, now: Long)
    @Query("UPDATE vehicles SET deletedAt = NULL WHERE id = :id") suspend fun restore(id: Long)
    @Query("DELETE FROM vehicles WHERE id = :id") suspend fun hardDelete(id: Long)
    @Query("DELETE FROM vehicles WHERE deletedAt IS NOT NULL AND deletedAt < :before") suspend fun purge(before: Long)
    @Query("UPDATE vehicles SET isDefault = 0") suspend fun clearDefault()
    @Query("DELETE FROM vehicles") suspend fun deleteAll()
}

@Dao
interface ClientDao {
    @Query("SELECT * FROM clients WHERE deletedAt IS NULL ORDER BY name COLLATE NOCASE")
    fun observeActive(): Flow<List<Client>>
    @Query("SELECT * FROM clients WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observeTrash(): Flow<List<Client>>
    @Query("SELECT * FROM clients WHERE id = :id") suspend fun get(id: Long): Client?
    @Query("SELECT * FROM clients WHERE deletedAt IS NULL AND name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findByName(name: String): Client?
    @Query("SELECT * FROM clients") suspend fun all(): List<Client>
    @Insert suspend fun insert(c: Client): Long
    @Update suspend fun update(c: Client)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertAll(list: List<Client>)
    @Query("UPDATE clients SET deletedAt = :now WHERE id = :id") suspend fun softDelete(id: Long, now: Long)
    @Query("UPDATE clients SET deletedAt = NULL WHERE id = :id") suspend fun restore(id: Long)
    @Query("DELETE FROM clients WHERE id = :id") suspend fun hardDelete(id: Long)
    @Query("DELETE FROM clients WHERE deletedAt IS NOT NULL AND deletedAt < :before") suspend fun purge(before: Long)
    @Query("DELETE FROM clients") suspend fun deleteAll()
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories WHERE deletedAt IS NULL ORDER BY kind, position, name")
    fun observeActive(): Flow<List<Category>>
    @Query("SELECT * FROM categories WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observeTrash(): Flow<List<Category>>
    @Query("SELECT * FROM categories WHERE id = :id") suspend fun get(id: Long): Category?
    @Query("SELECT * FROM categories") suspend fun all(): List<Category>
    @Query("SELECT COUNT(*) FROM categories") suspend fun count(): Int
    @Insert suspend fun insert(c: Category): Long
    @Insert suspend fun insertAll(list: List<Category>)
    @Update suspend fun update(c: Category)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertAll(list: List<Category>)
    @Query("UPDATE categories SET deletedAt = :now WHERE id = :id") suspend fun softDelete(id: Long, now: Long)
    @Query("UPDATE categories SET deletedAt = NULL WHERE id = :id") suspend fun restore(id: Long)
    @Query("DELETE FROM categories WHERE id = :id") suspend fun hardDelete(id: Long)
    @Query("DELETE FROM categories WHERE deletedAt IS NOT NULL AND deletedAt < :before") suspend fun purge(before: Long)
    @Query("DELETE FROM categories") suspend fun deleteAll()
}

@Dao
interface TripDao {
    @Query("SELECT * FROM trips WHERE deletedAt IS NULL AND recording = 0 ORDER BY date DESC, departureMin DESC, id DESC")
    fun observeActive(): Flow<List<Trip>>
    @Query("SELECT * FROM trips WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observeTrash(): Flow<List<Trip>>
    @Query("SELECT * FROM trips WHERE id = :id") suspend fun get(id: Long): Trip?
    @Query("SELECT * FROM trips WHERE id = :id") fun observe(id: Long): Flow<Trip?>
    @Query("SELECT * FROM trips WHERE recording = 1 AND deletedAt IS NULL ORDER BY id DESC LIMIT 1")
    suspend fun currentRecording(): Trip?
    @Query("SELECT * FROM trips") suspend fun all(): List<Trip>
    @Insert suspend fun insert(t: Trip): Long
    @Update suspend fun update(t: Trip)
    @Update suspend fun updateAll(list: List<Trip>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertAll(list: List<Trip>)
    @Query("UPDATE trips SET deletedAt = :now WHERE id = :id") suspend fun softDelete(id: Long, now: Long)
    @Query("UPDATE trips SET deletedAt = NULL WHERE id = :id") suspend fun restore(id: Long)
    @Query("DELETE FROM trips WHERE id = :id") suspend fun hardDelete(id: Long)
    @Query("SELECT id FROM trips WHERE deletedAt IS NOT NULL AND deletedAt < :before") suspend fun purgeable(before: Long): List<Long>
    @Query("SELECT DISTINCT startPlace FROM trips WHERE startPlace != '' UNION SELECT DISTINCT endPlace FROM trips WHERE endPlace != ''")
    fun observePlaces(): Flow<List<String>>
    @Query("SELECT DISTINCT purpose FROM trips WHERE purpose != '' ORDER BY updatedAt DESC")
    fun observePurposes(): Flow<List<String>>
    @Query("DELETE FROM trips") suspend fun deleteAll()
}

@Dao
interface TrackPointDao {
    @Query("SELECT * FROM track_points WHERE tripId = :tripId ORDER BY timeMs, id") suspend fun forTrip(tripId: Long): List<TrackPoint>
    @Query("SELECT * FROM track_points WHERE tripId = :tripId ORDER BY timeMs, id") fun observeForTrip(tripId: Long): Flow<List<TrackPoint>>
    @Query("SELECT * FROM track_points") suspend fun all(): List<TrackPoint>
    @Insert suspend fun insert(p: TrackPoint): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertAll(list: List<TrackPoint>)
    @Query("DELETE FROM track_points WHERE tripId = :tripId") suspend fun deleteForTrip(tripId: Long)
    @Query("DELETE FROM track_points") suspend fun deleteAll()
}

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses WHERE deletedAt IS NULL ORDER BY date DESC, id DESC")
    fun observeActive(): Flow<List<Expense>>
    @Query("SELECT * FROM expenses WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observeTrash(): Flow<List<Expense>>
    @Query("SELECT * FROM expenses WHERE deletedAt IS NULL AND tripId = :tripId ORDER BY date, id")
    fun observeForTrip(tripId: Long): Flow<List<Expense>>
    @Query("SELECT * FROM expenses WHERE deletedAt IS NULL AND tripId = :tripId") suspend fun forTrip(tripId: Long): List<Expense>
    @Query("SELECT * FROM expenses WHERE id = :id") suspend fun get(id: Long): Expense?
    @Query("SELECT * FROM expenses") suspend fun all(): List<Expense>
    @Insert suspend fun insert(e: Expense): Long
    @Update suspend fun update(e: Expense)
    @Update suspend fun updateAll(list: List<Expense>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertAll(list: List<Expense>)
    @Query("UPDATE expenses SET deletedAt = :now WHERE id = :id") suspend fun softDelete(id: Long, now: Long)
    @Query("UPDATE expenses SET deletedAt = NULL WHERE id = :id") suspend fun restore(id: Long)
    @Query("DELETE FROM expenses WHERE id = :id") suspend fun hardDelete(id: Long)
    @Query("SELECT id FROM expenses WHERE deletedAt IS NOT NULL AND deletedAt < :before") suspend fun purgeable(before: Long): List<Long>
    @Query("SELECT DISTINCT supplier FROM expenses WHERE supplier != '' ORDER BY supplier")
    fun observeSuppliers(): Flow<List<String>>
    @Query("DELETE FROM expenses") suspend fun deleteAll()
}

@Dao
interface AttachmentDao {
    @Query("SELECT * FROM attachments WHERE ownerType = :type AND ownerId = :ownerId ORDER BY id")
    fun observeFor(type: OwnerType, ownerId: Long): Flow<List<Attachment>>
    @Query("SELECT * FROM attachments WHERE ownerType = :type AND ownerId = :ownerId ORDER BY id")
    suspend fun forOwner(type: OwnerType, ownerId: Long): List<Attachment>
    @Query("SELECT * FROM attachments") suspend fun all(): List<Attachment>
    @Query("SELECT * FROM attachments") fun observeAll(): Flow<List<Attachment>>
    @Insert suspend fun insert(a: Attachment): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertAll(list: List<Attachment>)
    @Query("DELETE FROM attachments WHERE id = :id") suspend fun delete(id: Long)
    @Query("DELETE FROM attachments WHERE ownerType = :type AND ownerId = :ownerId") suspend fun deleteFor(type: OwnerType, ownerId: Long)
    @Query("DELETE FROM attachments") suspend fun deleteAll()
}

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorites WHERE deletedAt IS NULL ORDER BY useCount DESC, name")
    fun observeActive(): Flow<List<FavoriteRoute>>
    @Query("SELECT * FROM favorites WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observeTrash(): Flow<List<FavoriteRoute>>
    @Query("SELECT * FROM favorites WHERE id = :id") suspend fun get(id: Long): FavoriteRoute?
    @Query("SELECT * FROM favorites") suspend fun all(): List<FavoriteRoute>
    @Insert suspend fun insert(f: FavoriteRoute): Long
    @Update suspend fun update(f: FavoriteRoute)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertAll(list: List<FavoriteRoute>)
    @Query("UPDATE favorites SET deletedAt = :now WHERE id = :id") suspend fun softDelete(id: Long, now: Long)
    @Query("UPDATE favorites SET deletedAt = NULL WHERE id = :id") suspend fun restore(id: Long)
    @Query("DELETE FROM favorites WHERE id = :id") suspend fun hardDelete(id: Long)
    @Query("DELETE FROM favorites WHERE deletedAt IS NOT NULL AND deletedAt < :before") suspend fun purge(before: Long)
    @Query("UPDATE favorites SET useCount = useCount + 1 WHERE id = :id") suspend fun incrementUse(id: Long)
    @Query("DELETE FROM favorites") suspend fun deleteAll()
}

@Dao
interface RateScaleDao {
    @Query("SELECT * FROM rate_scales WHERE deletedAt IS NULL ORDER BY year DESC, vehicleType, hpMin")
    fun observeActive(): Flow<List<RateScale>>
    @Query("SELECT * FROM rate_scales WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observeTrash(): Flow<List<RateScale>>
    @Query("SELECT * FROM rate_scales WHERE id = :id") suspend fun get(id: Long): RateScale?
    @Query("SELECT * FROM rate_scales WHERE deletedAt IS NULL AND year = :year") suspend fun forYear(year: Int): List<RateScale>
    @Query("SELECT * FROM rate_scales") suspend fun all(): List<RateScale>
    @Query("SELECT COUNT(*) FROM rate_scales") suspend fun count(): Int
    @Insert suspend fun insert(r: RateScale): Long
    @Insert suspend fun insertAll(list: List<RateScale>)
    @Update suspend fun update(r: RateScale)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertAll(list: List<RateScale>)
    @Query("UPDATE rate_scales SET deletedAt = :now WHERE id = :id") suspend fun softDelete(id: Long, now: Long)
    @Query("UPDATE rate_scales SET deletedAt = NULL WHERE id = :id") suspend fun restore(id: Long)
    @Query("DELETE FROM rate_scales WHERE id = :id") suspend fun hardDelete(id: Long)
    @Query("DELETE FROM rate_scales WHERE deletedAt IS NOT NULL AND deletedAt < :before") suspend fun purge(before: Long)
    @Query("DELETE FROM rate_scales") suspend fun deleteAll()
}
