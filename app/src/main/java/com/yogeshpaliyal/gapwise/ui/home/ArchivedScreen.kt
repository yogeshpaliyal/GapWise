package com.yogeshpaliyal.gapwise.ui.home

import android.app.Application
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yogeshpaliyal.gapwise.L10n
import com.yogeshpaliyal.gapwise.R
import com.yogeshpaliyal.gapwise.app
import com.yogeshpaliyal.gapwise.domain.RhythmCalculator
import com.yogeshpaliyal.gapwise.domain.TimeText
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ArchivedViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = application.app.repository

    /** Archived items, alphabetically; null while loading. */
    val items: StateFlow<List<EventUi>?> = repo.observeAll()
        .map { all ->
            all.filter { it.event.hidden }
                .map { EventUi(it, RhythmCalculator.compute(it)) }
                .sortedBy { it.event.name.lowercase() }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun unarchive(ui: EventUi) = viewModelScope.launch { repo.updateEvent(ui.event.copy(hidden = false)) }
}

/** Archived items live here, off home. Tap one for its details; the icon puts it back on home. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArchivedScreen(onBack: () -> Unit, onOpen: (Long) -> Unit, vm: ArchivedViewModel = viewModel()) {
    val items by vm.items.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(L10n.s(R.string.archived_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, L10n.s(R.string.back)) } },
            )
        },
    ) { padding ->
        val list = items ?: return@Scaffold
        if (list.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding).padding(32.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(L10n.s(R.string.archived_empty_title), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                    Text(
                        L10n.s(R.string.archived_empty_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
            return@Scaffold
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 24.dp)) {
            items(list, key = { it.event.id }) { ui ->
                val line = if (ui.isMilestone) ui.item.milestoneAt?.let { TimeText.date(it) } else TimeText.elapsedInline(ui.item.lastActionAt)
                ListItem(
                    leadingContent = { Text(ui.event.emoji, style = MaterialTheme.typography.headlineSmall) },
                    headlineContent = { Text(ui.event.name) },
                    supportingContent = line?.let { { Text(it) } },
                    trailingContent = {
                        IconButton(onClick = { vm.unarchive(ui) }) {
                            Icon(Icons.Outlined.Unarchive, L10n.s(R.string.unhide))
                        }
                    },
                    modifier = Modifier.animateItem().clickable { onOpen(ui.event.id) },
                )
            }
        }
    }
}
