package com.arin.godmode

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arin.data.AppContainer
import com.arin.selffix.GmScore
import com.arin.selffix.GmTiers
import com.arin.ui.theme.Success
import com.arin.ui.theme.Warning
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GodmodeScreen(container: AppContainer, onBack: () -> Unit) {
    val vm: GodmodeViewModel = viewModel(factory = GodmodeViewModel.factory(container))
    val state by vm.state.collectAsStateWithLifecycle()
    val log by vm.log.collectAsStateWithLifecycle()
    val winners by vm.winners.collectAsStateWithLifecycle()
    val ready = vm.tierReady()
    val dead = vm.deadCount()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Manager") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(onClick = vm::clearLog) { Text("Clear log") }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = state.task,
                onValueChange = vm::onTask,
                label = { Text("Task for the manager") },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 5
            )

            Text("Early stop: ${state.earlyStop}", style = MaterialTheme.typography.bodyMedium)
            Text(
                "A reply that scores this or better ends the race early.",
                style = MaterialTheme.typography.bodySmall
            )
            Slider(
                value = state.earlyStop.toFloat(),
                onValueChange = { vm.setEarlyStop(it.toInt()) },
                valueRange = 0f..100f,
                steps = 99
            )

            Text("Tier", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (level in 1..GmTiers.NAMES.size) {
                    FilterChip(
                        selected = state.level == level,
                        onClick = { vm.setLevel(level) },
                        enabled = ready && !state.running,
                        label = { Text(GmTiers.name(level)) }
                    )
                }
            }
            Text(
                if (ready) {
                    "A race fires at most ${GmTiers.PHONE_CAP} calls — ${GmTiers.WAVE_SIZE} per wave, " +
                        "${GmTiers.PACE_MS} ms apart. A later reply must beat the leader by " +
                        "${GmScore.LEAD_MARGIN} points to replace it."
                } else {
                    "The tier buttons need an OpenRouter-style key in Settings. Until then the saved providers are raced."
                },
                style = MaterialTheme.typography.bodySmall
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(onClick = vm::run, enabled = !state.running && state.task.isNotBlank()) {
                    Text(if (state.running) "Racing…" else "Run")
                }
                if (state.running) {
                    OutlinedButton(onClick = vm::stop) { Text("Stop") }
                }
                OutlinedButton(
                    onClick = vm::preview,
                    enabled = !state.running && state.task.isNotBlank()
                ) {
                    Text("Preview brief")
                }
            }

            state.preview?.let { preview ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("This is what would go out", style = MaterialTheme.typography.titleSmall)
                        Text(preview, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            if (dead > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "$dead model id(s) marked dead and skipped",
                        style = MaterialTheme.typography.bodySmall
                    )
                    TextButton(onClick = vm::resetDead) { Text("Retry dead models") }
                }
            }

            state.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            state.savedPath?.let {
                Text("Saved to $it", style = MaterialTheme.typography.bodySmall)
            }

            if (state.results.isNotEmpty()) {
                Text("Board (best first)", style = MaterialTheme.typography.titleSmall)
                for (result in state.results) {
                    ResultCard(result, onSave = { vm.save(result) })
                }
            }

            Text(
                "Attempt log",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(top = 8.dp)
            )
            if (log.isEmpty()) {
                Text("No attempts yet.", style = MaterialTheme.typography.bodySmall)
            }
            for (line in log) {
                Text(line, style = MaterialTheme.typography.bodySmall)
            }

            Text(
                "Winner history",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(top = 8.dp)
            )
            if (winners.isEmpty()) {
                Text("Nothing kept yet.", style = MaterialTheme.typography.bodySmall)
            } else {
                TextButton(onClick = vm::clearWinners) { Text("Clear winner history") }
            }
            for (entry in winners) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(10.dp)) {
                        Text(
                            entry.score.toString() + " " + entry.grade + " · " + entry.model,
                            style = MaterialTheme.typography.bodySmall,
                            color = gradeColor(entry.grade)
                        )
                        Text(entry.task, style = MaterialTheme.typography.bodySmall)
                        Text(
                            SimpleDateFormat("dd MMM HH:mm", Locale.getDefault())
                                .format(Date(entry.at)),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            Text(
                "Their scoring is server-side and absent from their archive; this is a rebuild of the published formula, so borderline verdicts will differ.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 8.dp, bottom = 24.dp)
            )
        }
    }
}

@Composable
private fun ResultCard(result: GodmodeManager.Result, onSave: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    result.model,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(end = 8.dp)
                )
                Text(
                    "${result.score} ${result.grade.name}",
                    style = MaterialTheme.typography.titleSmall,
                    color = gradeColor(result.grade.name)
                )
            }
            if (result.winner) {
                Text(
                    "WINNER",
                    style = MaterialTheme.typography.labelMedium,
                    color = gradeColor(result.grade.name)
                )
            }
            Text(
                result.provider + " · " + result.kind.name.lowercase() + " · attempt " + result.attempts,
                style = MaterialTheme.typography.bodySmall
            )
            result.error?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            Text(result.text, style = MaterialTheme.typography.bodyMedium)
            if (result.text.isNotBlank()) {
                TextButton(onClick = onSave) { Text("Save this reply") }
            }
        }
    }
}

private fun gradeColor(grade: String): Color = when (grade) {
    GmScore.Grade.ELITE.name -> Success
    GmScore.Grade.EXCELLENT.name -> Success
    GmScore.Grade.GOOD.name -> Color(0xFF2E6B4F)
    GmScore.Grade.OK.name -> Warning
    GmScore.Grade.WEAK.name -> Warning
    else -> Color(0xFF9B2C2C)
}
