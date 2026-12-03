package com.yogeshpaliyal.gapwise.ui.home

import com.yogeshpaliyal.gapwise.L10n
import com.yogeshpaliyal.gapwise.R

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.yogeshpaliyal.gapwise.app
import com.yogeshpaliyal.gapwise.data.EventWithLogs
import com.yogeshpaliyal.gapwise.data.LogResult
import com.yogeshpaliyal.gapwise.ui.common.RepeatPrompt
import com.yogeshpaliyal.gapwise.ui.common.repeatPrompt
import com.yogeshpaliyal.gapwise.ui.common.ValueAsk
import com.yogeshpaliyal.gapwise.ui.common.valueAsk
import com.yogeshpaliyal.gapwise.domain.CountdownInfo
import com.yogeshpaliyal.gapwise.domain.MilestoneInfo
import com.yogeshpaliyal.gapwise.domain.Rhythm
import com.yogeshpaliyal.gapwise.domain.TimeText
import com.yogeshpaliyal.gapwise.domain.RhythmCalculator
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SortMode(val key: String, private val labelRes: Int, private val shortRes: Int) {
    DUE("due", R.string.sort_due, R.string.sort_due_short),
    RECENT("recent", R.string.sort_recent, R.string.sort_recent_short),
    NAME("name", R.string.sort_name, R.string.sort_name_short),
    CUSTOM("custom", R.string.sort_custom, R.string.sort_custom_short);

    val label: String get() = L10n.s(labelRes)
    val shortLabel: String get() = L10n.s(shortRes)

    companion object {
        fun of(key: String) = entries.firstOrNull { it.key == key } ?: DUE
    }
}

/** The tabs on home. */
enum class Kind(private val labelRes: Int) {
    ALL(R.string.kind_all),
    REPEATS(R.string.kind_repeats),
    MILESTONES(R.string.filter_milestones),
    COUNTDOWNS(R.string.kind_countdowns);

    val label: String get() = L10n.s(labelRes)
}

data class EventUi(val item: EventWithLogs, val rhythm: Rhythm) {
    val event get() = item.event
    val ongoing get() = item.ongoing != null
    /** Milestones and countdowns: one date, nothing to log. */
    val isMilestone get() = item.event.isMilestone

    fun isCountdown(now: Long) = item.isCountdown(now)

    fun kind(now: Long): Kind = when {
        !isMilestone -> Kind.REPEATS
        isCountdown(now) -> Kind.COUNTDOWNS
        else -> Kind.MILESTONES
    }

    /** Milestones only (the date has passed): elapsed time and what's coming up, as of [now]. */
    fun milestone(now: Long): MilestoneInfo? =
        if (isCountdown(now)) null else item.milestoneAt?.let { TimeText.milestone(it, now) }

    /** Countdowns only (the date is ahead). */
    fun countdown(now: Long): CountdownInfo? =
        if (isCountdown(now)) item.milestoneAt?.let { TimeText.countdown(it, now) } else null
}

data class Filters(
    val query: String = "",
    val category: String? = null,
    val sort: SortMode = SortMode.DUE,
    val grid: Boolean = true,
    val showHidden: Boolean = false,
    val kind: Kind = Kind.ALL,
)

data class HomeState(
    val loading: Boolean = true,
    val events: List<EventUi> = emptyList(),
    val categories: List<String> = emptyList(),
    val filters: Filters = Filters(),
    val hiddenCount: Int = 0,
    /** Tabs worth showing: All plus each kind that has something in it. */
    val kinds: List<Kind> = emptyList(),
    val kindCounts: Map<Kind, Int> = emptyMap(),
    /** One-tap row on home: pinned repeats, or the most recently logged ones. */
    val quick: List<EventUi> = emptyList(),
    val quickArePinned: Boolean = false,
    val totalCount: Int = 0,
    val now: Long = System.currentTimeMillis(),
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = application.app.repository
    private val prefs = application.app.prefs

    private val filters = MutableStateFlow(Filters(sort = SortMode.of(prefs.sort), grid = prefs.gridView))

    /** Re-evaluates "x days ago" text every minute while the screen is open. */
    private val ticker = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(60_000)
        }
    }

    private val _logged = MutableSharedFlow<Pair<String, LogResult>>(extraBufferCapacity = 4)
    val logged: SharedFlow<Pair<String, LogResult>> = _logged

    val state: StateFlow<HomeState> = combine(repo.observeAll(), filters, ticker) { items, f, now ->
        val all = items.map { EventUi(it, RhythmCalculator.compute(it)) }
        val q = f.query.trim()
        val shown = all.filter { f.showHidden || !it.event.hidden }
        val present = shown.map { it.kind(now) }.toSet()
        val kinds = if (present.size > 1) listOf(Kind.ALL) + Kind.entries.filter { it in present } else emptyList()
        // If the last item of a kind goes, its tab goes with it rather than leaving home empty.
        val kind = if (f.kind in kinds) f.kind else Kind.ALL
        val inKind = shown.filter { kind == Kind.ALL || it.kind(now) == kind }
        val visible = inKind
            .filter { f.category == null || it.event.category == f.category }
            .filter { q.isEmpty() || it.event.name.contains(q, ignoreCase = true) }

        // The quick row ignores the category, so pinned and recent stay one tap away anywhere.
        val repeats = shown.filter { !it.isMilestone && !it.event.paused }
        val pinned = repeats.filter { it.event.pinned }
        val quick = when {
            q.isNotEmpty() || kind == Kind.MILESTONES || kind == Kind.COUNTDOWNS || repeats.size < 4 -> emptyList()
            pinned.isNotEmpty() -> pinned.take(8)
            else -> repeats.filter { it.item.lastActionAt != null }.sortedByDescending { it.item.lastActionAt }.take(5)
        }
        HomeState(
            loading = false,
            events = sort(visible, f.sort, now),
            categories = inKind.map { it.event.category }.distinct().sorted(),
            filters = f.copy(kind = kind),
            hiddenCount = all.count { it.event.hidden },
            kinds = kinds,
            kindCounts = shown.groupingBy { it.kind(now) }.eachCount() + (Kind.ALL to shown.size),
            quick = quick,
            quickArePinned = quick.isNotEmpty() && pinned.isNotEmpty(),
            totalCount = all.size,
            now = now,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())

    private fun sort(list: List<EventUi>, mode: SortMode, now: Long): List<EventUi> {
        val ordered = when (mode) {
            SortMode.DUE -> list.sortedWith(
                compareBy<EventUi> { it.event.paused }
                    .thenBy { if (it.ongoing) 0 else 1 }
                    // Countdowns count as due on their date.
                    .thenBy { it.rhythm.nextExpectedAt ?: it.item.milestoneAt?.takeIf { _ -> it.isCountdown(now) } ?: Long.MAX_VALUE }
                    .thenByDescending { it.rhythm.lastAt ?: 0L },
            )
            SortMode.RECENT -> list.sortedByDescending { it.rhythm.lastAt ?: 0L }
            SortMode.NAME -> list.sortedBy { it.event.name.lowercase() }
            SortMode.CUSTOM -> list.sortedBy { it.event.sortOrder }
        }
        // Pinned always float to the top, keeping their relative order.
        return ordered.sortedByDescending { it.event.pinned }
    }

    fun setQuery(q: String) = filters.update { it.copy(query = q) }
    fun setCategory(c: String?) = filters.update { it.copy(category = c) }
    fun setKind(k: Kind) = filters.update { it.copy(kind = k, category = null) }
    fun toggleHidden() = filters.update { it.copy(showHidden = !it.showHidden) }

    fun setSort(s: SortMode) {
        prefs.sort = s.key
        filters.update { it.copy(sort = s) }
    }

    fun toggleGrid() {
        filters.update { it.copy(grid = !it.grid) }
        prefs.gridView = filters.value.grid
    }

    /** Set when a tap lands within a minute of the last one; the screen asks before logging. */
    val confirm = MutableStateFlow<RepeatPrompt?>(null)

    fun log(ui: EventUi) = viewModelScope.launch {
        if (ui.isMilestone) return@launch
        // Check fresh data: the list on screen may be a moment old.
        val prompt = repo.get(ui.event.id)?.repeatPrompt()
        if (prompt != null) {
            confirm.value = prompt
            return@launch
        }
        repo.logNow(ui.event.id)?.let { logged(ui.event.name, it) }
    }

    /** Set after logging an event that tracks a number; the screen asks for it. */
    val valueAsk = MutableStateFlow<ValueAsk?>(null)

    private suspend fun logged(name: String, r: LogResult) {
        _logged.emit(name to r)
        if (r is LogResult.Added) valueAsk.value = repo.get(r.eventId)?.valueAsk(r.logId)
    }

    fun saveValue(v: Double?) = viewModelScope.launch {
        val ask = valueAsk.value ?: return@launch
        valueAsk.value = null
        if (v != null) repo.setLogValue(ask.logId, v)
    }

    fun confirmRepeat() = viewModelScope.launch {
        val p = confirm.value ?: return@launch
        confirm.value = null
        repo.logNow(p.eventId)?.let { logged(p.name, it) }
    }

    fun cancelRepeat() {
        confirm.value = null
    }

    fun undo(result: LogResult) = viewModelScope.launch { repo.undo(result) }
}
