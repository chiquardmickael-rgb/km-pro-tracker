package fr.kmpro.tracker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.kmpro.tracker.KmProApp
import fr.kmpro.tracker.data.AppSettings
import fr.kmpro.tracker.data.Attachment
import fr.kmpro.tracker.data.Category
import fr.kmpro.tracker.data.Client
import fr.kmpro.tracker.data.Expense
import fr.kmpro.tracker.data.FavoriteRoute
import fr.kmpro.tracker.data.IkState
import fr.kmpro.tracker.data.RateScale
import fr.kmpro.tracker.data.Repository
import fr.kmpro.tracker.data.TrashItem
import fr.kmpro.tracker.data.Trip
import fr.kmpro.tracker.data.Vehicle
import fr.kmpro.tracker.domain.CategoryKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(val repo: Repository) : ViewModel() {
    private fun <T> Flow<T>.state(initial: T): StateFlow<T> = stateIn(viewModelScope, SharingStarted.Eagerly, initial)

    val settings: StateFlow<AppSettings> = repo.settings.flow.state(AppSettings(seeded = true))
    val trips: StateFlow<List<Trip>> = repo.trips.state(emptyList())
    val expenses: StateFlow<List<Expense>> = repo.expenses.state(emptyList())
    val vehicles: StateFlow<List<Vehicle>> = repo.vehicles.state(emptyList())
    val clients: StateFlow<List<Client>> = repo.clients.state(emptyList())
    val categories: StateFlow<List<Category>> = repo.categories.state(emptyList())
    val tripCategories: StateFlow<List<Category>> = repo.categories.map { l -> l.filter { it.kind == CategoryKind.TRIP } }.state(emptyList())
    val expenseCategories: StateFlow<List<Category>> = repo.categories.map { l -> l.filter { it.kind == CategoryKind.EXPENSE } }.state(emptyList())
    val scales: StateFlow<List<RateScale>> = repo.scales.state(emptyList())
    val favorites: StateFlow<List<FavoriteRoute>> = repo.favorites.state(emptyList())
    val attachments: StateFlow<List<Attachment>> = repo.attachments.state(emptyList())
    val trash: StateFlow<List<TrashItem>> = repo.trash.state(emptyList())
    val places: StateFlow<List<String>> = repo.places.state(emptyList())
    val purposes: StateFlow<List<String>> = repo.purposes.state(emptyList())
    val suppliers: StateFlow<List<String>> = repo.suppliers.state(emptyList())
    val ik: StateFlow<IkState> = repo.ik.state(IkState())

    fun launch(block: suspend Repository.() -> Unit) {
        viewModelScope.launch { runCatching { repo.block() } }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { repo.settings.update(transform) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { MainViewModel(KmProApp.instance.container.repository) }
        }
    }
}
