package app.untitledlauncher.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.untitledlauncher.R
import app.untitledlauncher.data.LauncherSettings
import app.untitledlauncher.data.commandWords
import app.untitledlauncher.search.AnswerKind
import app.untitledlauncher.search.CommandAction
import app.untitledlauncher.search.CommandGroup
import app.untitledlauncher.search.CommandWords
import app.untitledlauncher.search.Content
import app.untitledlauncher.search.Result
import app.untitledlauncher.ui.search.panelLabel
import app.untitledlauncher.ui.search.glyph
import io.github.untitledapps.kit.components.SectionHeader
import io.github.untitledapps.kit.components.rememberHaptics
import io.github.untitledapps.kit.settings.DisabledWhen
import io.github.untitledapps.kit.settings.HelpTitle
import io.github.untitledapps.kit.settings.SettingsPage
import io.github.untitledapps.kit.settings.SwitchRow

/**
 * Search's commands: every action with its words, each a chip to tap on or off, and a "+" for the
 * user's own. An action with all its words off isn't offered any more.
 */
@Composable
internal fun CommandsPage(settings: LauncherSettings, set: ((LauncherSettings) -> LauncherSettings) -> Unit, onBack: () -> Unit) {
    val on = settings.searchCommands
    // Without Untitled Notes, search leaves its words alone: nothing to set here. They're kept for its return.
    val context = LocalContext.current
    var notes by remember { mutableStateOf(Content.notesPackage(context) != null) }
    LifecycleResumeEffect(Unit) {
        notes = Content.notesPackage(context) != null
        onPauseOrDispose { }
    }
    SettingsPage(stringResource(R.string.search_commands), onBack) {
        item(key = "help") { InfoBox(PageIcons.Commands, stringResource(R.string.commands_help), Modifier.padding(top = 8.dp, bottom = 16.dp)) }
        item(key = "on") {
            CardRow(0, 1) { SwitchRow(stringResource(R.string.search_commands), checked = on) { v -> set { it.copy(searchCommands = v) } } }
        }
        for (group in CommandGroup.entries) if (group != CommandGroup.Notes || notes) {
            item(key = group.name) { SectionHeader(stringResource(group.title())) }
            val actions = CommandAction.entries.filter { it.group == group }
            itemsIndexed(actions, key = { _, a -> a.name }) { i, a ->
                CardRow(i, actions.size) { DisabledWhen(!on) { CommandRow(a, settings, set) } }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CommandRow(a: CommandAction, settings: LauncherSettings, set: ((LauncherSettings) -> LauncherSettings) -> Unit) {
    val words = settings.commandWords()
    val live = io.github.untitledapps.kit.settings.LocalSettingsEnabled.current
    val haptic = rememberHaptics()
    val res = LocalResources.current
    val title = stringResource(a.title())
    // A word another action answers to: said here, nothing changes.
    var taken by remember { mutableStateOf<CommandAction?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    val own = words.own(a)
    val chips = (if (a.bare) listOf("") else emptyList()) + a.words
    fun turn(word: String) {
        haptic(HapticFeedbackType.SegmentTick)
        val turnOn = !words.isOn(a, word)
        taken = if (turnOn) words.takenBy(word, but = a) else null
        if (taken == null) set { it.turned(a, word, turnOn) }
    }
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 8.dp).testTag("command_${a.name}")) {
        val used = (chips + own).any { words.isOn(a, it) }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.alpha(if (used) 1f else 0.5f)) {
            RoundIcon(a.icon())
            Spacer(Modifier.width(14.dp))
            HelpTitle(title, a.help()?.let { stringResource(it) })
        }
        FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (w in chips) {
                FilterChip(words.isOn(a, w), { turn(w) }, { Text(w.ifEmpty { stringResource(R.string.command_no_word) }) }, enabled = live, shape = CircleShape)
            }
            for (w in own) FilterChip(
                words.isOn(a, w), { turn(w) }, { Text(w) }, enabled = live, shape = CircleShape,
                trailingIcon = {
                    Icon(
                        Icons.Rounded.Close, stringResource(R.string.command_remove, w),
                        Modifier.size(24.dp).clip(CircleShape).clickable(enabled = live, role = Role.Button) { haptic(HapticFeedbackType.Confirm); set { it.without(a, w) } }.padding(3.dp),
                    )
                },
            )
            AssistChip({ taken = null; adding = true }, { Icon(Icons.Rounded.Add, res.getString(R.string.command_add, title), Modifier.size(18.dp)) }, enabled = live, shape = CircleShape)
        }
        taken?.let { Text(stringResource(R.string.command_taken, stringResource(it.title())), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
    }
    if (adding) AddWordDialog(words, a, { adding = false }) { w -> set { it.with(a, w) }; adding = false }
}

@Composable
private fun AddWordDialog(words: CommandWords, a: CommandAction, onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var word by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val taken = words.takenBy(word)
    val ok = CommandWords.fold(word).any { it.isLetterOrDigit() } && taken == null
    val add = { if (ok) onAdd(word.trim()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.command_add_title)) },
        text = {
            OutlinedTextField(
                word, { word = it }, Modifier.fillMaxWidth().focusRequester(focus),
                label = { Text(stringResource(R.string.command_word)) }, singleLine = true,
                isError = taken != null,
                supportingText = taken?.let { t -> { Text(stringResource(R.string.command_taken, stringResource(t.title()))) } },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { add() }),
            )
        },
        confirmButton = { TextButton(onClick = add, enabled = ok) { Text(stringResource(R.string.home_add)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(io.github.untitledapps.kit.R.string.kit_cancel)) } },
    )
}

internal fun LauncherSettings.turned(a: CommandAction, word: String, on: Boolean): LauncherSettings =
    CommandWords.id(a, word).let { copy(commandsOff = if (on) commandsOff - it else commandsOff + it) }

/** [word] now said for [a]; one it already has, turned off, is turned on again. */
internal fun LauncherSettings.with(a: CommandAction, word: String): LauncherSettings {
    val own = commandsAdded[a.name].orEmpty()
    val there = (a.words + own).firstOrNull { CommandWords.fold(it) == CommandWords.fold(word) }
    return if (there != null) turned(a, there, true) else copy(commandsAdded = commandsAdded + (a.name to own + word))
}

internal fun LauncherSettings.without(a: CommandAction, word: String): LauncherSettings {
    val left = commandsAdded[a.name].orEmpty() - word
    return turned(a, word, true).copy(commandsAdded = if (left.isEmpty()) commandsAdded - a.name else commandsAdded + (a.name to left))
}

@StringRes
private fun CommandGroup.title() = when (this) {
    CommandGroup.Phone -> R.string.commands_phone
    CommandGroup.Time -> R.string.commands_time
    CommandGroup.People -> R.string.commands_people
    CommandGroup.Notes -> R.string.source_notes
}

@StringRes
private fun CommandAction.title(): Int = panel?.let(::panelLabel) ?: when (this) {
    CommandAction.Timer -> R.string.command_timer
    CommandAction.Alarm -> R.string.command_alarm
    CommandAction.Event -> R.string.command_event
    CommandAction.Call -> R.string.command_call
    CommandAction.Message -> R.string.command_message
    CommandAction.Directions -> R.string.command_directions
    CommandAction.Note -> R.string.command_note
    CommandAction.Task -> R.string.command_task
    CommandAction.Grocery -> R.string.command_grocery
    else -> R.string.answer_torch
}

/** An example, for what takes more than its word. */
@StringRes
private fun CommandAction.help(): Int? = when (this) {
    CommandAction.Timer -> R.string.command_timer_help
    CommandAction.Alarm -> R.string.command_alarm_help
    CommandAction.Event -> R.string.command_event_help
    CommandAction.Call -> R.string.command_call_help
    CommandAction.Message -> R.string.command_message_help
    CommandAction.Directions -> R.string.command_directions_help
    CommandAction.Task -> R.string.command_task_help
    CommandAction.Grocery -> R.string.command_grocery_help
    else -> null
}

/** As in the results. */
private fun CommandAction.icon(): ImageVector = glyph(
    Result.Answer(
        when (this) {
            CommandAction.Torch -> AnswerKind.Flashlight
            CommandAction.Timer -> AnswerKind.Timer
            CommandAction.Alarm -> AnswerKind.Alarm
            CommandAction.Event -> AnswerKind.Event
            CommandAction.Call -> AnswerKind.Call
            CommandAction.Message -> AnswerKind.Message
            CommandAction.Directions -> AnswerKind.Directions
            CommandAction.Note -> AnswerKind.Note
            CommandAction.Task -> AnswerKind.Task
            CommandAction.Grocery -> AnswerKind.Grocery
            else -> AnswerKind.Panel
        },
        panel.orEmpty(),
    ),
)
