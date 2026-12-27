package app.naizust.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.naizust.poems.PoemSummary
import app.naizust.poems.PoemsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class HomeViewModel(poems: PoemsRepository) : ViewModel() {
    /** null, пока список не прочитан: иначе на миг мелькнёт «пусто». */
    val poems: StateFlow<List<PoemSummary>?> =
        poems.list().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
