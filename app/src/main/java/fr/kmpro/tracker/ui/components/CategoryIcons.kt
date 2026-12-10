package fr.kmpro.tracker.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CarRental
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DinnerDining
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EvStation
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.FreeBreakfast
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.LocalCarWash
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalParking
import androidx.compose.material.icons.filled.LocalPostOffice
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocalTaxi
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Toll
import androidx.compose.material.icons.filled.Train
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.filled.PedalBike
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.ui.graphics.vector.ImageVector
import fr.kmpro.tracker.domain.VehicleType

object CategoryIcons {
    val all: List<Pair<String, ImageVector>> = listOf(
        "client" to Icons.Filled.Handshake,
        "prospect" to Icons.Filled.TravelExplore,
        "construction" to Icons.Filled.Construction,
        "service" to Icons.Filled.Build,
        "delivery" to Icons.Filled.LocalShipping,
        "meeting" to Icons.Filled.Groups,
        "supplier" to Icons.Filled.Store,
        "school" to Icons.Filled.School,
        "event" to Icons.Filled.Event,
        "bank" to Icons.Filled.AccountBalance,
        "toll" to Icons.Filled.Toll,
        "parking" to Icons.Filled.LocalParking,
        "breakfast" to Icons.Filled.FreeBreakfast,
        "meal" to Icons.Filled.Restaurant,
        "dinner" to Icons.Filled.DinnerDining,
        "hotel" to Icons.Filled.Hotel,
        "fuel" to Icons.Filled.LocalGasStation,
        "ev" to Icons.Filled.EvStation,
        "train" to Icons.Filled.Train,
        "flight" to Icons.Filled.Flight,
        "taxi" to Icons.Filled.LocalTaxi,
        "bus" to Icons.Filled.DirectionsBus,
        "rental" to Icons.Filled.CarRental,
        "carpool" to Icons.Filled.People,
        "wash" to Icons.Filled.LocalCarWash,
        "repair" to Icons.Filled.Handyman,
        "supplies" to Icons.Filled.Inventory,
        "mail" to Icons.Filled.LocalPostOffice,
        "phone" to Icons.Filled.PhoneAndroid,
        "visa" to Icons.Filled.Description,
        "tip" to Icons.Filled.VolunteerActivism,
        "exchange" to Icons.Filled.CurrencyExchange,
        "car" to Icons.Filled.DirectionsCar,
        "other" to Icons.Filled.MoreHoriz,
    )
    private val map = all.toMap()
    fun get(name: String?): ImageVector = map[name] ?: Icons.Filled.MoreHoriz

    fun vehicle(type: VehicleType): ImageVector = when (type) {
        VehicleType.CAR -> Icons.Filled.DirectionsCar
        VehicleType.VAN -> Icons.Filled.LocalShipping
        VehicleType.MOTO, VehicleType.MOPED -> Icons.Filled.TwoWheeler
        VehicleType.BIKE -> Icons.Filled.PedalBike
    }
}
