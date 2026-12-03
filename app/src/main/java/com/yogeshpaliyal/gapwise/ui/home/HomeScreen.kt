package com.yogeshpaliyal.gapwise.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.activity.compose.BackHandler
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.saveable.rememberSaveable
import com.yogeshpaliyal.gapwise.ui.common.ValueDialog
import androidx.compose.material3.Surface
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import com.yogeshpaliyal.gapwise.L10n
import com.yogeshpaliyal.gapwise.R

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FabPosition
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yogeshpaliyal.gapwise.data.LogResult
import com.yogeshpaliyal.gapwise.ui.common.ConfirmRepeatDialog
import com.yogeshpaliyal.gapwise.ui.common.GapStatus
import com.yogeshpaliyal.gapwise.ui.common.StatusBadge
import com.yogeshpaliyal.gapwise.ui.common.status

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    onOpen: (Long) -> Unit,
    onAdd: () -> Unit,
    onSettings: () -> Unit,
    vm: HomeViewModel = viewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    var options by remember { mutableStateOf(false) }
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(Unit) {
        vm.logged.collect { (name, result) ->
            val msg = when (result) {
                is LogResult.Added -> L10n.s(R.string.snack_logged, name)
                is LogResult.Ended -> L10n.s(R.string.snack_ended, name)
            }
            snackbar.currentSnackbarData?.dismiss()
            val r = snackbar.showSnackbar(msg, actionLabel = L10n.s(R.string.undo), duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) vm.undo(result)
        }
    }

    val ask by vm.valueAsk.collectAsStateWithLifecycle()
    ask?.let { a -> ValueDialog(a, onDismiss = { vm.saveValue(null) }, onSave = { vm.saveValue(it) }) }

    val now = state.now
    val statuses = state.events.map { it.status(now) }
    val upNext = state.events
        .filter { val s = it.status(now); s == GapStatus.DUE || s == GapStatus.PAST }
        .minByOrNull { it.rhythm.nextExpectedAt ?: Long.MAX_VALUE }
        ?.takeIf { state.filters.query.isBlank() }
    val rest = state.events.filter { it !== upNext }

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(L10n.s(R.string.brand)) },
                subtitle = { Text(summary(statuses, state.totalCount)) },
                actions = {
                    if (state.totalCount > 0 && !searchOpen) {
                        IconButton(onClick = { searchOpen = true }) { Icon(Icons.Outlined.Search, L10n.s(R.string.search)) }
                    }
                },
                scrollBehavior = scroll,
            )
        },
        floatingActionButton = {
            HorizontalFloatingToolbar(
                expanded = true,
                floatingActionButton = {
                    FloatingToolbarDefaults.VibrantFloatingActionButton(onClick = onAdd) {
                        Icon(Icons.Filled.Add, L10n.s(R.string.new_event))
                    }
                },
                colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
            ) {
                IconButton(onClick = { options = true }) { Icon(Icons.Outlined.Tune, L10n.s(R.string.sort_and_layout)) }
                IconButton(onClick = onSettings) { Icon(Icons.Outlined.Settings, L10n.s(R.string.settings)) }
            }
        },
        floatingActionButtonPosition = FabPosition.Center,
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            // Tucked behind the search icon in the top bar until it's wanted.
            AnimatedVisibility(
                visible = searchOpen,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                SearchField(state.filters.query, vm::setQuery, onClose = { vm.setQuery(""); searchOpen = false })
            }
            BackHandler(enabled = searchOpen) { vm.setQuery(""); searchOpen = false }
            if (state.kinds.isNotEmpty()) {
                KindSelector(state.kinds, state.kindCounts, state.filters.kind, vm::setKind)
            }
            if (state.categories.size > 1) {
                CategoryToggles(state.categories, state.filters.category, vm::setCategory)
            }
            if (state.quick.isNotEmpty()) {
                QuickRow(state.quick, state.quickArePinned, onLog = vm::log, onOpen = { onOpen(it.event.id) })
            }
            when {
                state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator() }
                state.totalCount == 0 -> EmptyState(
                    L10n.s(R.string.empty_title),
                    L10n.s(R.string.empty_body),
                )
                state.events.isEmpty() -> EmptyState(L10n.s(R.string.no_match_title), L10n.s(R.string.no_match_body))
                else -> LazyVerticalGrid(
                    columns = if (state.filters.grid) GridCells.Adaptive(minSize = 164.dp) else GridCells.Fixed(1),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "update", span = { GridItemSpan(maxLineSpan) }) {
                        com.yogeshpaliyal.gapwise.update.UpdateBanner()
                    }
                    if (upNext != null) {
                        item(key = "upnext", span = { GridItemSpan(maxLineSpan) }) {
                            UpNextCard(
                                upNext, now,
                                onLog = { vm.log(upNext) },
                                onOpen = { onOpen(upNext.event.id) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                    items(rest, key = { it.event.id }) { ui ->
                        if (state.filters.grid) {
                            EventTile(ui, now, onLog = { vm.log(ui) }, onOpen = { onOpen(ui.event.id) }, modifier = Modifier.animateItem())
                        } else {
                            EventRow(ui, now, onLog = { vm.log(ui) }, onOpen = { onOpen(ui.event.id) }, modifier = Modifier.animateItem())
                        }
                    }
                    item(key = "hint", span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            L10n.s(R.string.home_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        )
                    }
                }
            }
        }
    }

    val confirm by vm.confirm.collectAsStateWithLifecycle()
    confirm?.let { p ->
        ConfirmRepeatDialog(prompt = p, onConfirm = { vm.confirmRepeat() }, onDismiss = vm::cancelRepeat)
    }

    if (options) {
        ModalBottomSheet(onDismissRequest = { options = false }) {
            ViewOptions(state, vm)
        }
    }
}

private fun summary(statuses: List<GapStatus>, total: Int): String {
    if (total == 0) return L10n.s(R.string.summary_empty)
    val due = statuses.count { it == GapStatus.DUE }
    val past = statuses.count { it == GapStatus.PAST }
    return when {
        due == 0 && past == 0 -> L10n.s(R.string.summary_quiet)
        past == 0 -> L10n.p(R.plurals.summary_due, due)
        due == 0 -> L10n.p(R.plurals.summary_past, past)
        else -> L10n.s(R.string.summary_both, L10n.p(R.plurals.summary_due, due), L10n.p(R.plurals.summary_past, past))
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CategoryToggles(
    categories: List<String>,
    selected: String?,
    onSelect: (String?) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item {
            FilterChip(selected = selected == null, onClick = { onSelect(null) }, label = { Text(L10n.s(R.string.filter_all)) })
        }
        items(categories) { c ->
            FilterChip(selected = selected == c, onClick = { onSelect(if (selected == c) null else c) }, label = { Text(c) })
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ViewOptions(state: HomeState, vm: HomeViewModel) {
    Column(
        Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp).navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(L10n.s(R.string.sort_by), style = MaterialTheme.typography.titleLarge)
        val modes = SortMode.entries
        Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
            modes.forEachIndexed { i, m ->
                ToggleButton(
                    checked = state.filters.sort == m,
                    onCheckedChange = { vm.setSort(m) },
                    shapes = when (i) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        modes.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    },
                    modifier = Modifier.weight(1f),
                ) { Text(m.shortLabel, maxLines = 1) }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(L10n.s(R.string.layout), style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
            ToggleButton(
                checked = state.filters.grid,
                onCheckedChange = { if (!state.filters.grid) vm.toggleGrid() },
                shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                modifier = Modifier.weight(1f),
            ) { Text(L10n.s(R.string.layout_cards)) }
            ToggleButton(
                checked = !state.filters.grid,
                onCheckedChange = { if (state.filters.grid) vm.toggleGrid() },
                shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                modifier = Modifier.weight(1f),
            ) { Text(L10n.s(R.string.layout_list)) }
        }
        if (state.hiddenCount > 0) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(L10n.s(R.string.show_hidden), style = MaterialTheme.typography.titleMedium)
                    Text(L10n.p(R.plurals.hidden_count, state.hiddenCount), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = state.filters.showHidden, onCheckedChange = { vm.toggleHidden() })
            }
        }
    }
}

@Composable
private fun EmptyState(title: String, body: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            StatusBadge("⏳", GapStatus.NEW, container = MaterialTheme.colorScheme.primaryContainer, size = 96.dp)
            Spacer(Modifier.height(20.dp))
            Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit, onClose: () -> Unit) {
    val focus = LocalFocusManager.current
    val requester = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { requester.requestFocus() } }
    TextField(
        value = query,
        onValueChange = onQuery,
        placeholder = { Text(L10n.s(R.string.search_hint)) },
        leadingIcon = { Icon(Icons.Outlined.Search, null) },
        trailingIcon = {
            IconButton(onClick = { focus.clearFocus(); onClose() }) {
                Icon(Icons.Filled.Close, L10n.s(R.string.close_search))
            }
        },
        singleLine = true,
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .focusRequester(requester),
    )
}

/**
 * All · Repeats · Milestones · Countdowns, for the kinds that have something in them: big pills
 * with an icon and a count, so they read as the main switch above the smaller category chips.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun KindSelector(kinds: List<Kind>, counts: Map<Kind, Int>, selected: Kind, onSelect: (Kind) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(kinds, key = { it.name }) { k ->
            val on = k == selected
            ToggleButton(
                checked = on,
                onCheckedChange = { onSelect(k) },
                colors = ToggleButtonDefaults.toggleButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    checkedContainerColor = MaterialTheme.colorScheme.primary,
                    checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                contentPadding = PaddingValues(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            ) {
                Icon(k.icon, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(k.label, maxLines = 1)
                Spacer(Modifier.width(8.dp))
                val n = counts[k] ?: 0
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(
                            if (on) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.22f)
                            else MaterialTheme.colorScheme.secondaryContainer,
                        )
                        .padding(horizontal = 7.dp, vertical = 1.dp),
                ) {
                    Text("$n", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

private val Kind.icon: ImageVector
    get() = when (this) {
        Kind.ALL -> Icons.Outlined.Apps
        Kind.REPEATS -> Icons.Outlined.Autorenew
        Kind.MILESTONES -> Icons.Outlined.Celebration
        Kind.COUNTDOWNS -> Icons.Outlined.HourglassTop
    }

/** Pinned repeats (or the latest logged) from every category, one tap to log. */
@Composable
private fun QuickRow(items: List<EventUi>, pinned: Boolean, onLog: (EventUi) -> Unit, onOpen: (EventUi) -> Unit) {
    val haptics = LocalHapticFeedback.current
    Column(Modifier.padding(top = 4.dp)) {
        Text(
            L10n.s(if (pinned) R.string.quick_pinned else R.string.quick_recent),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(items, key = { it.event.id }) { ui ->
                Surface(
                    shape = CircleShape,
                    color = tint(eventColor(ui.event.color), 0.22f),
                    modifier = Modifier
                        .clip(CircleShape)
                        .combinedClickable(
                            onClickLabel = L10n.s(R.string.a11y_log_event, ui.event.name),
                            onLongClickLabel = L10n.s(R.string.a11y_open_details),
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                                onLog(ui)
                            },
                            onLongClick = { onOpen(ui) },
                        ),
                ) {
                    Text(
                        "${ui.event.emoji}  ${ui.event.name}",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}
