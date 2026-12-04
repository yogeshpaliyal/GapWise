package com.yogeshpaliyal.gapwise.ui.edit

import com.yogeshpaliyal.gapwise.L10n
import com.yogeshpaliyal.gapwise.R

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yogeshpaliyal.gapwise.app
import com.yogeshpaliyal.gapwise.data.Categories
import com.yogeshpaliyal.gapwise.data.EventEntity
import com.yogeshpaliyal.gapwise.data.Palette
import com.yogeshpaliyal.gapwise.domain.TimeText
import com.yogeshpaliyal.gapwise.ui.common.PastDatePickerDialog
import com.yogeshpaliyal.gapwise.ui.common.FutureDatePickerDialog
import com.yogeshpaliyal.gapwise.data.VALUE_AMOUNT
import com.yogeshpaliyal.gapwise.data.VALUE_READING
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.layout.width
import com.yogeshpaliyal.gapwise.ui.common.PickerTile
import com.yogeshpaliyal.gapwise.ui.common.TimePickerDialog
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Schedule
import com.yogeshpaliyal.gapwise.ui.home.eventColor
import kotlinx.coroutines.launch

class EditViewModel(application: Application, handle: SavedStateHandle) : AndroidViewModel(application) {
    private val repo = application.app.repository
    val eventId: Long = handle.get<Long>("id") ?: 0L
    val isNew get() = eventId == 0L

    var name by mutableStateOf("")
    var emoji by mutableStateOf("✨")
    var color by mutableStateOf(Palette.colors.first())
    var category by mutableStateOf(Categories.HOME)
    var multiDay by mutableStateOf(false)
    var nudges by mutableStateOf(true)
    /** A fixed date to count from, instead of something you repeat. */
    var milestone by mutableStateOf(false)
    /** With [milestone]: the date is ahead, so it counts down. */
    var countdown by mutableStateOf(false)
    var milestoneAt by mutableStateOf<Long?>(null)
    private var originalMilestoneAt: Long? = null

    /** Repeats only: "every N units", set by hand. Blank means learn it. */
    var everyOn by mutableStateOf(false)
    var everyN by mutableStateOf("")
    var everyUnit by mutableStateOf(IntervalUnit.MONTHS)
    val targetDays: Int? get() = if (everyOn) everyN.toIntOrNull()?.takeIf { it > 0 }?.let { it * everyUnit.days } else null

    /** Repeats only: a number with each log. Null for none. */
    var valueMode by mutableStateOf<String?>(null)
    var valueUnit by mutableStateOf("")

    fun setKind(m: Boolean, c: Boolean) {
        if (m != milestone || c != countdown) milestoneAt = null
        milestone = m
        countdown = c
    }
    var firstLogAt by mutableStateOf<Long?>(null)
    /** For events with a start and an end: when the last one ended. Null means it's still going. */
    var firstEndAt by mutableStateOf<Long?>(null)
    var categories by mutableStateOf(Categories.defaults)
        private set

    private var original: EventEntity? = null

    /** Adds a typed category to the chips (reusing one that differs only in case) and selects it. */
    fun useCategory(typed: String) {
        val name = typed.trim().replace(Regex("\\s+"), " ")
        if (name.isEmpty()) return
        val existing = categories.firstOrNull { it.equals(name, ignoreCase = true) }
        if (existing == null) categories = categories + name
        category = existing ?: name
    }

    init {
        viewModelScope.launch {
            val all = repo.getAll()
            categories = (Categories.defaults + all.map { it.event.category }).distinct()
            if (isNew) {
                color = Palette.forIndex(all.size)
            } else {
                repo.get(eventId)?.let { item ->
                    val e = item.event
                    original = e
                    name = e.name; emoji = e.emoji; color = e.color; category = e.category
                    multiDay = e.isMultiDay; nudges = e.nudgesEnabled
                    milestone = e.isMilestone
                    countdown = item.isCountdown()
                    milestoneAt = item.milestoneAt
                    originalMilestoneAt = item.milestoneAt
                    e.targetDays?.let { d ->
                        everyOn = true
                        everyUnit = IntervalUnit.entries.last { d % it.days == 0 }
                        everyN = (d / everyUnit.days).toString()
                    }
                    valueMode = e.valueMode
                    valueUnit = e.valueUnit.orEmpty()
                }
            }
        }
    }

    /** A milestone or countdown can't be saved without its date, nor a set interval without its number. */
    val canSave: Boolean get() = name.isNotBlank() &&
        (!milestone || milestoneAt != null) &&
        // A countdown has to be ahead: today only works with a time later today.
        (!milestone || !countdown || !isNew || (milestoneAt ?: 0L) > System.currentTimeMillis()) &&
        (milestone || !everyOn || targetDays != null)

    fun save(onDone: () -> Unit) = viewModelScope.launch {
        val trimmed = name.trim()
        if (!canSave) return@launch
        val base = original
        val multi = multiDay && !milestone
        if (base == null) {
            com.yogeshpaliyal.gapwise.analytics.Analytics.event(
                "item_added",
                "kind" to when { !milestone -> "repeats"; countdown -> "countdown"; else -> "milestone" },
                "multi_day" to multi,
                "set_interval" to (!milestone && targetDays != null),
                "number" to (if (milestone) null else valueMode),
            )
            repo.createEvent(
                EventEntity(
                    name = trimmed, emoji = emoji.trim(), color = color, category = category,
                    isMultiDay = multi, nudgesEnabled = nudges, isMilestone = milestone,
                    targetDays = if (milestone) null else targetDays,
                    valueMode = if (milestone) null else valueMode,
                    valueUnit = if (milestone) null else valueUnit.trim().ifEmpty { null },
                ),
                firstLogAt = if (milestone) milestoneAt else firstLogAt,
                firstEndAt = if (multi) firstEndAt else null,
            )
        } else {
            repo.updateEvent(
                base.copy(
                    name = trimmed, emoji = emoji.trim(), color = color, category = category,
                    isMultiDay = multi, nudgesEnabled = nudges,
                    targetDays = if (base.isMilestone) null else targetDays,
                    valueMode = if (base.isMilestone) null else valueMode,
                    valueUnit = if (base.isMilestone) null else valueUnit.trim().ifEmpty { null },
                ),
            )
            val at = milestoneAt
            if (base.isMilestone && at != null && at != originalMilestoneAt) repo.setMilestoneDate(base.id, at)
        }
        onDone()
    }
}

enum class IntervalUnit(val days: Int, private val labelRes: Int) {
    DAYS(1, R.string.unit_days), WEEKS(7, R.string.unit_weeks), MONTHS(30, R.string.unit_months);

    val label: String get() = L10n.s(labelRes)
}

private val countdownEmojis = listOf("✈️", "🎉", "💍", "🎂", "🏖️", "🎓", "👶", "🛂", "🎄", "🏁")

private val milestoneEmojis = listOf("💍", "🎂", "💼", "🏠", "🚭", "🐾", "👶", "🎓", "❤️", "🌱")

private val quickEmojis = listOf(
    "✨", "💇", "🦷", "🪴", "📞", "🛏️", "🚗", "🏍️", "🛢️", "🧽", "💊", "🩺",
    "🪥", "🧺", "🏃", "📚", "💳", "🏡", "🐶", "🎂", "🧘", "☕", "🎮", "✈️",
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EditScreen(onDone: () -> Unit, vm: EditViewModel = viewModel()) {
    var picker by remember { mutableStateOf<String?>(null) }
    var newCategory by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (vm.isNew) L10n.s(R.string.new_event) else L10n.s(R.string.edit_event)) },
                navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.Filled.Close, L10n.s(R.string.cancel)) } },
                actions = {
                    TextButton(onClick = { vm.save(onDone) }, enabled = vm.canSave) { Text(if (vm.isNew) L10n.s(R.string.add) else L10n.s(R.string.save)) }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = vm.emoji,
                    onValueChange = { vm.emoji = it.take(8) },
                    label = { Text(L10n.s(R.string.icon)) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.headlineSmall.copy(textAlign = TextAlign.Center),
                    modifier = Modifier.size(width = 84.dp, height = 72.dp),
                )
                OutlinedTextField(
                    value = vm.name,
                    onValueChange = { vm.name = it },
                    label = { Text(L10n.s(R.string.name_label)) },
                    placeholder = { Text(L10n.s(R.string.name_hint)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }

            if (vm.isNew) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
                    ToggleButton(
                        checked = !vm.milestone,
                        onCheckedChange = { vm.setKind(m = false, c = false) },
                        shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                        modifier = Modifier.weight(1f),
                    ) { Text(L10n.s(R.string.kind_repeats), maxLines = 1) }
                    ToggleButton(
                        checked = vm.milestone && !vm.countdown,
                        onCheckedChange = { vm.setKind(m = true, c = false) },
                        shapes = ButtonGroupDefaults.connectedMiddleButtonShapes(),
                        modifier = Modifier.weight(1f),
                    ) { Text(L10n.s(R.string.kind_milestone), maxLines = 1) }
                    ToggleButton(
                        checked = vm.milestone && vm.countdown,
                        onCheckedChange = { vm.setKind(m = true, c = true) },
                        shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                        modifier = Modifier.weight(1f),
                    ) { Text(L10n.s(R.string.kind_countdown), maxLines = 1) }
                }
                Text(
                    when {
                        vm.countdown -> L10n.s(R.string.kind_countdown_hint)
                        vm.milestone -> L10n.s(R.string.kind_milestone_hint)
                        else -> L10n.s(R.string.kind_repeats_hint)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val first = when {
                    vm.countdown -> countdownEmojis
                    vm.milestone -> milestoneEmojis
                    else -> emptyList()
                }
                (first + quickEmojis.filterNot { it in first }).take(24).forEach { e ->
                    Box(
                        Modifier.size(40.dp).clip(CircleShape)
                            .background(if (vm.emoji == e) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                            .clickable { vm.emoji = e },
                        contentAlignment = Alignment.Center,
                    ) { Text(e, fontSize = 20.sp) }
                }
            }

            Label(L10n.s(R.string.color))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Palette.colors.forEach { c ->
                    Box(
                        Modifier.size(36.dp).clip(CircleShape).background(eventColor(c))
                            .border(
                                width = if (vm.color == c) 3.dp else 0.dp,
                                color = MaterialTheme.colorScheme.onSurface,
                                shape = CircleShape,
                            )
                            .clickable { vm.color = c },
                    )
                }
            }

            Label(L10n.s(R.string.category))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                vm.categories.forEach { c ->
                    ToggleButton(checked = vm.category == c, onCheckedChange = { vm.category = c }) { Text(c) }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = newCategory,
                    onValueChange = { newCategory = it },
                    label = { Text(L10n.s(R.string.new_category)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { vm.useCategory(newCategory); newCategory = "" }),
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    onClick = { vm.useCategory(newCategory); newCategory = "" },
                    enabled = newCategory.isNotBlank(),
                ) { Text(L10n.s(R.string.use)) }
            }

            if (vm.milestone) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Label(if (vm.countdown) L10n.s(R.string.cd_date_label) else L10n.s(R.string.ms_date_label))
                    val at = vm.milestoneAt
                    if (at == null) {
                        OutlinedButton(onClick = { picker = "milestoneDate" }) {
                            Icon(Icons.Outlined.CalendarMonth, null, Modifier.padding(end = 8.dp))
                            Text(L10n.s(R.string.pick_date))
                        }
                    } else if (vm.countdown) {
                        // Optional time: without one it's the whole day.
                        val dateOnly = TimeText.isDateOnly(at)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            PickerTile(Icons.Outlined.CalendarMonth, L10n.s(R.string.date), TimeText.date(at), { picker = "milestoneDate" }, Modifier.weight(1f))
                            PickerTile(
                                Icons.Outlined.Schedule, L10n.s(R.string.time),
                                if (dateOnly) L10n.s(R.string.cd_any_time) else TimeText.time(at),
                                { picker = "countdownTime" }, Modifier.weight(1f),
                            )
                        }
                        if (!dateOnly) {
                            TextButton(onClick = { vm.milestoneAt = TimeText.startOfDay(at) }) { Text(L10n.s(R.string.cd_remove_time)) }
                        }
                        if (vm.isNew && at <= System.currentTimeMillis()) {
                            Text(L10n.s(R.string.cd_pick_later), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    } else {
                        PickerTile(Icons.Outlined.CalendarMonth, L10n.s(R.string.date), TimeText.date(at), { picker = "milestoneDate" }, Modifier.fillMaxWidth())
                    }
                    Text(
                        if (vm.countdown) L10n.s(R.string.cd_date_hint) else L10n.s(R.string.ms_date_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ToggleRow(
                    if (vm.countdown) L10n.s(R.string.cd_reminders_toggle) else L10n.s(R.string.ms_reminders_toggle),
                    if (vm.countdown) L10n.s(R.string.cd_reminders_toggle_hint) else L10n.s(R.string.ms_reminders_toggle_hint),
                    vm.nudges,
                ) { vm.nudges = it }
            } else {
            IntervalSection(vm)
            ValueSection(vm)
            ToggleRow(
                L10n.s(R.string.multi_day),
                L10n.s(R.string.multi_day_hint),
                vm.multiDay,
            ) { vm.multiDay = it }
            ToggleRow(
                L10n.s(R.string.nudges_toggle),
                L10n.s(R.string.nudges_toggle_hint),
                vm.nudges,
            ) { vm.nudges = it }
            }

            if (vm.isNew && !vm.milestone) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Label(if (vm.multiDay) L10n.s(R.string.last_time) else L10n.s(R.string.last_time_you))
                    val startAt = vm.firstLogAt
                    if (startAt == null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { vm.firstLogAt = System.currentTimeMillis() }) { Text(L10n.s(R.string.just_now)) }
                            OutlinedButton(onClick = { picker = "startDate" }) { Text(L10n.s(R.string.pick_date)) }
                        }
                        Text(
                            L10n.s(R.string.last_time_optional),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        DateTimeRow(if (vm.multiDay) L10n.s(R.string.started) else L10n.s(R.string.date), startAt, { picker = "startDate" }, { picker = "startTime" })
                        if (vm.multiDay) {
                            ToggleRow(
                                L10n.s(R.string.still_going),
                                if (vm.firstEndAt == null) L10n.s(R.string.still_going_off) else L10n.s(R.string.still_going_on),
                                vm.firstEndAt == null,
                            ) { going -> vm.firstEndAt = if (going) null else maxOf(startAt, System.currentTimeMillis()) }
                            vm.firstEndAt?.let { endAt ->
                                DateTimeRow(L10n.s(R.string.ended), endAt, { picker = "endDate" }, { picker = "endTime" })
                            }
                        }
                        TextButton(onClick = { vm.firstLogAt = null; vm.firstEndAt = null }) { Text(L10n.s(R.string.clear)) }
                    }
                }
            }

            Button(
                onClick = { vm.save(onDone) },
                enabled = vm.canSave,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(bottom = 24.dp),
            ) { Text(if (vm.isNew) L10n.s(R.string.add_event) else L10n.s(R.string.save_changes), style = MaterialTheme.typography.titleMedium) }
        }
    }

    val now = System.currentTimeMillis()
    // Start defaults to now; the end is kept on or after the start, and never in the future.
    fun setStart(at: Long) {
        vm.firstLogAt = at.coerceAtMost(now)
        vm.firstEndAt = vm.firstEndAt?.coerceAtLeast(vm.firstLogAt!!)
    }
    fun setEnd(at: Long) {
        vm.firstEndAt = at.coerceAtMost(now).coerceAtLeast(vm.firstLogAt ?: at)
    }
    when (picker) {
        "startDate" -> PastDatePickerDialog(vm.firstLogAt ?: now, { picker = null }) { setStart(it) }
        "startTime" -> TimePickerDialog(vm.firstLogAt ?: now, { picker = null }) { setStart(it) }
        "endDate" -> PastDatePickerDialog(vm.firstEndAt ?: now, { picker = null }) { setEnd(it) }
        "countdownTime" -> vm.milestoneAt?.let { at ->
            // From "any time", start at 9 in the morning.
            val initial = if (TimeText.isDateOnly(at)) at + 9 * 3_600_000L else at
            TimePickerDialog(initial, { picker = null }) { vm.milestoneAt = it }
        }
        "endTime" -> TimePickerDialog(vm.firstEndAt ?: now, { picker = null }) { setEnd(it) }
        "milestoneDate" -> if (vm.countdown) {
            // No time yet: midnight, which means "the whole day".
            FutureDatePickerDialog(vm.milestoneAt ?: TimeText.startOfDay(now + 7 * 86_400_000L), { picker = null }) { vm.milestoneAt = it }
        } else {
            PastDatePickerDialog(vm.milestoneAt ?: now, { picker = null }) { vm.milestoneAt = it.coerceAtMost(now) }
        }
    }
}

@Composable
private fun Label(text: String) = Text(text, style = MaterialTheme.typography.titleLarge)

@Composable
private fun DateTimeRow(label: String, at: Long, onDate: () -> Unit, onTime: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        PickerTile(Icons.Outlined.CalendarMonth, label, TimeText.date(at), onDate, Modifier.weight(1f))
        PickerTile(Icons.Outlined.Schedule, L10n.s(R.string.time), TimeText.time(at), onTime, Modifier.weight(1f))
    }
}

@Composable
private fun ToggleRow(title: String, body: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { onChange(!checked) }) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** "Repeats every 3 months": set by hand, or left for GapWise to learn. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun IntervalSection(vm: EditViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ToggleRow(
            L10n.s(R.string.every_toggle),
            L10n.s(if (vm.everyOn) R.string.every_toggle_on else R.string.every_toggle_off),
            vm.everyOn,
        ) { vm.everyOn = it }
        if (vm.everyOn) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = vm.everyN,
                    onValueChange = { t -> vm.everyN = t.filter { it.isDigit() }.take(4) },
                    label = { Text(L10n.s(R.string.every_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    modifier = Modifier.width(110.dp),
                )
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
                    IntervalUnit.entries.forEachIndexed { i, u ->
                        ToggleButton(
                            checked = vm.everyUnit == u,
                            onCheckedChange = { vm.everyUnit = u },
                            shapes = when (i) {
                                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                IntervalUnit.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                            },
                            modifier = Modifier.weight(1f),
                        ) { Text(u.label, maxLines = 1) }
                    }
                }
            }
        }
    }
}

/** An amount (₹ per haircut) or a reading (odometer km) noted with each log. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ValueSection(vm: EditViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Label(L10n.s(R.string.value_label))
        val modes = listOf(null, VALUE_AMOUNT, VALUE_READING)
        val labels = listOf(L10n.s(R.string.value_none), L10n.s(R.string.value_amount), L10n.s(R.string.value_reading))
        Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
            modes.forEachIndexed { i, m ->
                ToggleButton(
                    checked = vm.valueMode == m,
                    onCheckedChange = { vm.valueMode = m },
                    shapes = when (i) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        modes.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    },
                    modifier = Modifier.weight(1f),
                ) { Text(labels[i], maxLines = 1) }
            }
        }
        Text(
            L10n.s(
                when (vm.valueMode) {
                    VALUE_AMOUNT -> R.string.value_amount_hint
                    VALUE_READING -> R.string.value_reading_hint
                    else -> R.string.value_none_hint
                },
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (vm.valueMode != null) {
            OutlinedTextField(
                value = vm.valueUnit,
                onValueChange = { vm.valueUnit = it.take(8) },
                label = { Text(L10n.s(R.string.value_unit)) },
                placeholder = { Text(if (vm.valueMode == VALUE_READING) "km" else "₹") },
                singleLine = true,
                modifier = Modifier.width(160.dp),
            )
        }
    }
}
