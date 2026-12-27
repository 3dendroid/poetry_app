package app.naizust.ui.edit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.naizust.core.words
import app.naizust.poems.NewPoem
import app.naizust.poems.PoemsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class EditState(
    val title: String,
    val author: String,
    val text: String,
    val canSave: Boolean,
    val changed: Boolean,
)

private data class Fields(val title: String = "", val author: String = "", val text: String = "")

class EditViewModel(
    private val poems: PoemsRepository,
    private val id: Long?,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private var original = Fields()
    private val _state = MutableStateFlow<EditState?>(null)

    /** null, пока правимое стихотворение не прочитано. */
    val state: StateFlow<EditState?> = _state

    /** Номер сохранённого стихотворения: пора закрывать экран. */
    val savedId = MutableStateFlow<Long?>(null)
    private var saving = false

    init {
        if (id == null) {
            show(typed() ?: original)
        } else {
            viewModelScope.launch {
                poems.poem(id).first()?.let { original = Fields(it.title, it.author, it.text) }
                show(typed() ?: original)
            }
        }
    }

    fun onTitle(title: String) = change { it.copy(title = title) }
    fun onAuthor(author: String) = change { it.copy(author = author) }
    fun onText(text: String) = change { it.copy(text = text) }

    fun save() {
        val now = _state.value?.takeIf { it.canSave } ?: return
        if (saving) return
        saving = true
        viewModelScope.launch {
            savedId.value = if (id == null) {
                poems.add(NewPoem(null, now.title, now.author, null, now.text))
            } else {
                poems.edit(id, now.title, now.author, now.text)
                id
            }
        }
    }

    private fun change(edit: (Fields) -> Fields) {
        val now = _state.value ?: return
        val new = edit(Fields(now.title, now.author, now.text))
        saved[FIELDS] = arrayOf(new.title, new.author, new.text)
        show(new)
    }

    private fun typed() = saved.get<Array<String>>(FIELDS)?.let { (title, author, text) -> Fields(title, author, text) }

    private fun show(fields: Fields) {
        _state.value = EditState(
            fields.title,
            fields.author,
            fields.text,
            canSave = words(fields.text).isNotEmpty(),
            changed = fields != original,
        )
    }

    private companion object {
        const val FIELDS = "fields"
    }
}
