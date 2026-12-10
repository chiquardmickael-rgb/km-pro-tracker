package fr.kmpro.tracker.data

import androidx.room.TypeConverter
import fr.kmpro.tracker.domain.CategoryKind
import fr.kmpro.tracker.domain.Energy
import fr.kmpro.tracker.domain.PaymentMethod
import fr.kmpro.tracker.domain.TripMode
import fr.kmpro.tracker.domain.TripStatus
import fr.kmpro.tracker.domain.VehicleType

/** Les énumérations sont stockées par leur nom (robuste aux réordonnancements). */
class Converters {
    @TypeConverter fun vtToStr(v: VehicleType): String = v.name
    @TypeConverter fun vtFromStr(v: String): VehicleType = runCatching { VehicleType.valueOf(v) }.getOrDefault(VehicleType.CAR)
    @TypeConverter fun enToStr(v: Energy): String = v.name
    @TypeConverter fun enFromStr(v: String): Energy = runCatching { Energy.valueOf(v) }.getOrDefault(Energy.PETROL)
    @TypeConverter fun tmToStr(v: TripMode): String = v.name
    @TypeConverter fun tmFromStr(v: String): TripMode = runCatching { TripMode.valueOf(v) }.getOrDefault(TripMode.MANUAL)
    @TypeConverter fun tsToStr(v: TripStatus): String = v.name
    @TypeConverter fun tsFromStr(v: String): TripStatus = runCatching { TripStatus.valueOf(v) }.getOrDefault(TripStatus.DRAFT)
    @TypeConverter fun pmToStr(v: PaymentMethod): String = v.name
    @TypeConverter fun pmFromStr(v: String): PaymentMethod = runCatching { PaymentMethod.valueOf(v) }.getOrDefault(PaymentMethod.PERSONAL)
    @TypeConverter fun ckToStr(v: CategoryKind): String = v.name
    @TypeConverter fun ckFromStr(v: String): CategoryKind = runCatching { CategoryKind.valueOf(v) }.getOrDefault(CategoryKind.TRIP)
    @TypeConverter fun otToStr(v: OwnerType): String = v.name
    @TypeConverter fun otFromStr(v: String): OwnerType = runCatching { OwnerType.valueOf(v) }.getOrDefault(OwnerType.EXPENSE)
}
