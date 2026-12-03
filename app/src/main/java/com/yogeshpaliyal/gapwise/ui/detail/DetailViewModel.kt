package com.yogeshpaliyal.gapwise.ui.detail

import com.yogeshpaliyal.gapwise.ui.common.ValueAsk
import com.yogeshpaliyal.gapwise.ui.common.valueAsk
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.yogeshpaliyal.gapwise.app
import com.yogeshpaliyal.gapwise.data.EventEntity
import com.yogeshpaliyal.gapwise.data.LogEntity
import com.yogeshpaliyal.gapwise.data.LogResult
import com.yogeshpaliyal.gapwise.domain.RhythmCalculator
import com.yogeshpaliyal.gapwise.ui.home.EventUi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import com.yogeshpaliyal.gapwise.ui.common.RepeatPrompt
import com.yogeshpaliyal.gapwise.ui.common.repeatPrompt
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DetailViewModel(application: Application, handle: SavedStateHandle) : AndroidViewModel(application) {
    private val repo = application.app.repository
    val eventId: Long = checkNotNull(handle.get<Long>("id"))

    /** Null while loading, or after the event is deleted. */
    val state: StateFlow<EventUi?> = repo.observe(eventId)
        .map { it?.let { item -> EventUi(item, RhythmCalculator.compute(item)) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _logged = MutableSharedFlow<LogResult>(extraBufferCapacity = 4)
    val logged: SharedFlow<LogResult> = _logged

    /** Set when "Log now" is tapped within a minute of the last log; the screen asks first. */
    val confirm = MutableStateFlow<RepeatPrompt?>(null)

    fun logNow() = viewModelScope.launch {
        val prompt = repo.get(eventId)?.repeatPrompt()
        if (prompt != null) {
            confirm.value = prompt
            return@launch
        }
        repo.logNow(eventId)?.let { logged(it) }
    }

    fun confirmRepeat() = viewModelScope.launch {
        confirm.value = null
        repo.logNow(eventId)?.let { logged(it) }
    }

    /** Set after logging when the event tracks a number; the screen asks for it. */
    val valueAsk = MutableStateFlow<ValueAsk?>(null)

    private suspend fun logged(r: LogResult) {
        _logged.emit(r)
        if (r is LogResult.Added) valueAsk.value = repo.get(r.eventId)?.valueAsk(r.logId)
    }

    fun saveValue(v: Double?) = viewModelScope.launch {
        val ask = valueAsk.value ?: return@launch
        valueAsk.value = null
        if (v != null) repo.setLogValue(ask.logId, v)
    }

    fun cancelRepeat() {
        confirm.value = null
    }
    fun undo(r: LogResult) = viewModelScope.launch { repo.undo(r) }

    fun addLog(start: Long, end: Long?, note: String?, value: Double?) = viewModelScope.launch { repo.addLog(eventId, start, end, note, value) }
    fun updateLog(log: LogEntity) = viewModelScope.launch { repo.updateLog(log) }
    fun deleteLog(id: Long) = viewModelScope.launch { repo.deleteLog(id) }

    private fun edit(block: (EventEntity) -> EventEntity) = viewModelScope.launch {
        state.value?.event?.let { repo.updateEvent(block(it)) }
    }

    fun togglePin() = edit { it.copy(pinned = !it.pinned) }
    fun toggleHidden() = edit { it.copy(hidden = !it.hidden) }
    fun togglePaused() = edit { it.copy(paused = !it.paused) }

    fun delete(onDone: () -> Unit) = viewModelScope.launch {
        state.value?.event?.let { repo.deleteEvent(it) }
        onDone()
    }
}
