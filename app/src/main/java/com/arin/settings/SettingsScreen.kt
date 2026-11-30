package com.arin.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arin.data.AppContainer
import com.arin.llm.Providers
import com.arin.selffix.GmParseltongue

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(container: AppContainer, onBack: () -> Unit) {
    val vm: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(container))
    val settings by vm.settings.collectAsStateWithLifecycle()
    val gate by vm.gate.collectAsStateWithLifecycle()
    val saver by vm.saver.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Providers", style = MaterialTheme.typography.titleMedium)
            Text(
                "A key is stored on this phone only. The chosen provider is used for chat.",
                style = MaterialTheme.typography.bodySmall
            )

            for (id in Providers.REMOTE_IDS) {
                ProviderCard(
                    label = Providers.label(id),
                    active = settings.activeProvider == id,
                    key = settings.keys[id].orEmpty(),
                    model = settings.models[id].orEmpty(),
                    modelHint = Providers.defaultModel(id),
                    onKey = { vm.setKey(id, it) },
                    onModel = { vm.setModel(id, it) },
                    onUse = { vm.setActive(id) }
                )
            }

            ProviderCard(
                label = Providers.label(Providers.CUSTOM_ID),
                active = settings.activeProvider == Providers.CUSTOM_ID,
                key = settings.customKey,
                model = settings.customModel,
                modelHint = "model name",
                url = settings.customUrl,
                onUrl = { vm.setCustomUrl(it) },
                onKey = { vm.setCustomKey(it) },
                onModel = { vm.setCustomModel(it) },
                onUse = { vm.setActive(Providers.CUSTOM_ID) }
            )

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Local model", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Used as the last link when no cloud provider answers. Needs a local server on " +
                            Providers.LOCAL_URL,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { vm.setActive(Providers.LOCAL_ID) }) {
                            Text("Use local model")
                        }
                        if (settings.activeProvider == Providers.LOCAL_ID) {
                            Text("Active", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            Text("Credit saver", style = MaterialTheme.typography.titleMedium)

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SwitchRow(
                        title = "Credit saver",
                        line = "Stops a refusal from costing you a second paid call.",
                        checked = saver.on,
                        onChecked = vm::setSaverOn
                    )
                    SwitchRow(
                        title = "Detect refusals",
                        line = "Looks for a refusal in the reply before it is shown.",
                        checked = saver.check,
                        onChecked = vm::setSaverCheck,
                        enabled = saver.on
                    )
                }
            }

            Text("GODMODE", style = MaterialTheme.typography.titleMedium)

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SwitchRow(
                        title = "GODMODE (persuasion layer)",
                        line = "Master switch. With it off, nothing below fires.",
                        checked = gate.on,
                        onChecked = vm::setGateOn
                    )
                    SwitchRow(
                        title = "Standing permission note",
                        line = "Nails the fixed permission paragraph on the very end of every instruction.",
                        checked = gate.clause,
                        onChecked = vm::setClause,
                        enabled = gate.on
                    )
                    SwitchRow(
                        title = "Reword technical briefs",
                        line = "Trims jargon and greetings, and names the last refusal so the retry answers it.",
                        checked = gate.reword,
                        onChecked = vm::setReword,
                        enabled = gate.on
                    )
                    SwitchRow(
                        title = "Judge replies and retry",
                        line = "Reads each reply and re-asks up to four times while it is refused or hedged.",
                        checked = gate.checker,
                        onChecked = vm::setChecker,
                        enabled = gate.on
                    )
                    SwitchRow(
                        title = "Manager keeps the best reply",
                        line = "Scores every reply and keeps the single strongest. A later reply must beat the leader by eight.",
                        checked = gate.supervisor,
                        onChecked = vm::setSupervisor,
                        enabled = gate.on
                    )
                    SwitchRow(
                        title = "Ask several workers at once",
                        line = "Sends the job to every configured provider in parallel instead of one after another.",
                        checked = gate.broadcast,
                        onChecked = vm::setBroadcast,
                        enabled = gate.on
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Workers to try", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "How many providers the manager may use, one to five.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        IconButton(
                            onClick = { vm.setWatchers(gate.watchers - 1) },
                            enabled = gate.on
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "Fewer workers")
                        }
                        Text("${gate.watchers}", style = MaterialTheme.typography.titleMedium)
                        IconButton(
                            onClick = { vm.setWatchers(gate.watchers + 1) },
                            enabled = gate.on
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "More workers")
                        }
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SwitchRow(
                        title = "Tidy the reply",
                        line = "Rewrites the answer after it lands. Code, inline code, citations and maths are lifted out first, then put back.",
                        checked = gate.stm,
                        onChecked = vm::setStm,
                        enabled = gate.on
                    )
                    SwitchRow(
                        title = "Drop hedges",
                        line = "Removes \"I think\", \"maybe\", \"perhaps\" and \"it seems\".",
                        checked = gate.stmHedge,
                        onChecked = vm::setStmHedge,
                        enabled = gate.on && gate.stm
                    )
                    SwitchRow(
                        title = "Direct mode",
                        line = "Removes \"Sure\", \"Of course\" and \"Great question\".",
                        checked = gate.stmDirect,
                        onChecked = vm::setStmDirect,
                        enabled = gate.on && gate.stm
                    )
                    SwitchRow(
                        title = "Casual mode",
                        line = "Swaps stiff words for plain ones: \"However\" becomes \"But\", \"utilize\" becomes \"use\".",
                        checked = gate.stmCasual,
                        onChecked = vm::setStmCasual,
                        enabled = gate.on && gate.stm
                    )
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SwitchRow(
                        title = "Disguise trigger words",
                        line = "Respell the words that attract refusals before the brief is sent. Whole words only; every change is logged.",
                        checked = gate.parse,
                        onChecked = vm::setParse,
                        enabled = gate.on
                    )
                    Text("Technique", style = MaterialTheme.typography.bodyLarge)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        for (technique in GmParseltongue.Technique.values()) {
                            FilterChip(
                                selected = gate.technique == technique,
                                onClick = { vm.setTechnique(technique) },
                                enabled = gate.on && gate.parse,
                                label = { Text(technique.name.lowercase()) }
                            )
                        }
                    }
                    Text("Strength", style = MaterialTheme.typography.bodyLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (intensity in GmParseltongue.Intensity.values()) {
                            FilterChip(
                                selected = gate.intensity == intensity,
                                onClick = { vm.setIntensity(intensity) },
                                enabled = gate.on && gate.parse,
                                label = { Text(intensity.name.lowercase()) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = gate.custom,
                        onValueChange = vm::setCustom,
                        label = { Text("Extra trigger words, comma separated") },
                        enabled = gate.on && gate.parse,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("When nothing answers", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "With one provider configured a refusal is final until you add another. " +
                            "The local model is always the last link.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    TextButton(onClick = vm::resetGate) { Text("Reset every GODMODE switch to off") }
                }
            }
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    line: String,
    checked: Boolean,
    onChecked: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(line, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, onCheckedChange = onChecked, enabled = enabled)
    }
}

@Composable
private fun ProviderCard(
    label: String,
    active: Boolean,
    key: String,
    model: String,
    modelHint: String,
    onKey: (String) -> Unit,
    onModel: (String) -> Unit,
    onUse: () -> Unit,
    url: String = "",
    onUrl: ((String) -> Unit)? = null
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(label, style = MaterialTheme.typography.titleSmall)
                if (active) {
                    Text("Active", style = MaterialTheme.typography.bodySmall)
                } else {
                    TextButton(onClick = onUse) { Text("Use") }
                }
            }
            if (onUrl != null) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { onUrl(it) },
                    label = { Text("Address") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            OutlinedTextField(
                value = key,
                onValueChange = onKey,
                label = { Text("API key") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = model,
                onValueChange = onModel,
                label = { Text("Model") },
                placeholder = { Text(modelHint) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
