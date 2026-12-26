package app.untitledlauncher.ui.home

import androidx.compose.ui.unit.sp
import android.content.Intent
import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import io.github.untitledapps.kit.components.CheckCircle
import io.github.untitledapps.kit.components.ProgressPill
import io.github.untitledapps.kit.components.StrikeText
import io.github.untitledapps.kit.theme.colors
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.untitledlauncher.R
import app.untitledlauncher.data.LauncherSettings
import app.untitledlauncher.system.BoardItem
import app.untitledlauncher.system.NotesBoards
import app.untitledlauncher.system.checkSound
import app.untitledlauncher.system.keepChecked
import app.untitledlauncher.system.settled
import app.untitledlauncher.ui.components.AppIcon
import app.untitledlauncher.ui.components.rememberIconLook
import io.github.untitledapps.contract.NotesContract
import io.github.untitledapps.kit.sound.Sounds
import java.util.Date
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * Untitled Notes, open on the pill: taller than the other cards, a tab for each of its sections
 * (tasks, groceries, notes), picked by hand, nothing switching by itself. A check is written to
 * Notes at once, with an Undo; the add button opens Notes' own new screen for the tab shown.
 */

/** The card's height open: tall enough for a list, never more than the screen leaves (small screen, big font). */
@Composable
internal fun notesOpenHeight(): Dp {
    val screen = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
    return notesOpenHeight(screen)
}

/** For a screen [screen] tall: [NotesOpenHeight] at most, room kept above it for the clock; never less than the other cards. */
internal fun notesOpenHeight(screen: Dp): Dp = minOf(NotesOpenHeight, screen - NotesRoomAbove).coerceAtLeast(OpenHeight)

/** Its head, its tabs and about four tasks. */
internal val NotesOpenHeight = 372.dp
private val NotesRoomAbove = 260.dp

private enum class NotesTab { Tasks, Groceries, Notes }

private val Ink: Color @Composable @androidx.compose.runtime.ReadOnlyComposable get() = CardInk

/** What was just checked, and how to take it back. */
private class Undo(val item: BoardItem, val text: String)

@Composable
internal fun NotesAppOpen(
    c: StackCard.NotesApp,
    settings: LauncherSettings?,
    /** Writes a check to Notes: true once Notes took it. */
    write: ((BoardItem, Boolean) -> Deferred<Boolean>)? = null,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val b = c.board
    val scope = rememberCoroutineScope()
    val tabs = remember(b.tasksOn, b.groceriesOn, b.notesOn) {
        buildList { if (b.tasksOn) add(NotesTab.Tasks); if (b.groceriesOn) add(NotesTab.Groceries); if (b.notesOn) add(NotesTab.Notes) }
    }
    // Opens on what's waiting: the tasks, else the groceries, else the notes. Then it's the person's pick.
    var tab by rememberSaveable {
        mutableStateOf(
            when {
                b.tasksOn && b.tasks.isNotEmpty() -> NotesTab.Tasks
                b.groceriesOn && b.groceries.isNotEmpty() -> NotesTab.Groceries
                b.notesOn && b.notes.isNotEmpty() -> NotesTab.Notes
                else -> tabs.firstOrNull() ?: NotesTab.Notes
            },
        )
    }
    if (tab !in tabs && tabs.isNotEmpty()) tab = tabs.first()
    // Checked here, until the card folds: still shown (crossed out) where they were. Taken back,
    // shown as to do until Notes lists it again.
    val checked = remember { mutableStateMapOf<String, BoardItem>() }
    LaunchedEffect(b) { for (k in settled(checked, b.tasks + b.groceries)) checked.remove(k) }
    var undo by remember { mutableStateOf<Undo?>(null) }
    LaunchedEffect(undo) { if (undo != null) { delay(NotesContract.UNDO_WINDOW_MS); undo = null } }
    val doneText = stringResource(R.string.notes_card_done)
    val cartText = stringResource(R.string.notes_card_in_cart)
    val celebrate = LocalCelebrate.current
    fun mark(item: BoardItem, done: Boolean, from: Offset? = null) {
        // As in Notes: a task done throws confetti in its color.
        if (done && item.type == NotesContract.TYPE_TASK && from != null) celebrate(from, accentOf(item.color))
        if (b.sounds) Sounds.play(checkSound(item, done, b.groceries.filter { checked[it.key]?.done != true }))
        val before = checked[item.key]
        checked[item.key] = item.copy(done = done)
        undo = if (!done || item.repeats) null
        else Undo(item, (if (item.type == NotesContract.TYPE_GROCERY) cartText else doneText).format(item.title))
        // Written even if the card folds right after; refused by Notes, the line goes back as it was.
        val written = write?.invoke(item, done) ?: NotesBoards.write(context, b.pkg, item, done)
        scope.launch {
            if (written.await() || checked[item.key]?.done != done) return@launch
            if (before == null) checked.remove(item.key) else checked[item.key] = before
            undo = null
        }
    }
    fun open(item: BoardItem) = runCatching { context.startActivity(NotesContract.openIntent(item.type, item.id, b.pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    fun openApp() = runCatching { context.packageManager.getLaunchIntentForPackage(b.pkg)?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
    val type = when (tab) { NotesTab.Tasks -> NotesContract.TYPE_TASK; NotesTab.Groceries -> NotesContract.TYPE_GROCERY; NotesTab.Notes -> NotesContract.TYPE_NOTE }

    Box(
        Modifier
            .testTag("notes_app_open")
            .fillMaxWidth()
            .height(notesOpenHeight())
            .cardGround(RoundedCornerShape(30.dp), CardGround)
            .clickable(onClick = onClose),
    ) {
        Column(Modifier.fillMaxSize().padding(top = 16.dp, start = 16.dp, end = 16.dp)) {
            // The head, as on the other cards: the app's icon (opens it), its name, what's left; the main action on the right.
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                // Cut as the other cards' heads, not to home's icon shape: the box does it, the logo fills it.
                val look = settings?.let { rememberIconLook(it, 44.dp).headLook() }
                val openLabel = stringResource(R.string.notes_card_open)
                Box(
                    Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).clickable(onClickLabel = openLabel) { openApp() }.semantics { contentDescription = openLabel },
                    contentAlignment = Alignment.Center,
                ) {
                    val icon = c.icon
                    if (icon != null && look != null) AppIcon(icon, look, 44.dp, badge = false)
                    else Box(Modifier.size(44.dp).background(cardDot(MaterialTheme.colorScheme)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Checklist, null, Modifier.size(24.dp), tint = inkOn(cardDot(MaterialTheme.colorScheme)))
                    }
                }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(stringResource(R.string.notes_card_title), style = MaterialTheme.typography.titleMedium, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val left = buildList {
                        if (b.tasksOn && b.tasksLeft > 0) add(pluralStringResource(R.plurals.notes_card_tasks_count, b.tasksLeft, b.tasksLeft))
                        if (b.groceriesOn && b.groceriesLeft > 0) add(pluralStringResource(R.plurals.notes_card_groceries_count, b.groceriesLeft, b.groceriesLeft))
                    }.joinToString(" · ").ifEmpty { stringResource(R.string.notes_card_nothing) }
                    Text(left, style = MaterialTheme.typography.bodySmall, color = Ink.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                val addLabel = stringResource(when (tab) { NotesTab.Tasks -> R.string.notes_card_new_task; NotesTab.Groceries -> R.string.notes_card_new_grocery; NotesTab.Notes -> R.string.notes_card_new_note })
                Row(
                    Modifier.testTag("notes_add").height(40.dp).clip(CircleShape).background(Ink)
                        .clickable(onClickLabel = addLabel) { runCatching { context.startActivity(NotesContract.newIntent(type, b.pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
                        .semantics { contentDescription = addLabel }
                        .padding(start = 12.dp, end = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(20.dp), tint = CardGround)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        stringResource(when (tab) { NotesTab.Tasks -> R.string.notes_card_add_task; NotesTab.Groceries -> R.string.notes_card_add_grocery; NotesTab.Notes -> R.string.notes_card_add_note }),
                        style = MaterialTheme.typography.labelLarge, color = CardGround,
                    )
                }
            }
            // The sections, picked by hand. Only one on: no tabs.
            if (tabs.size > 1) Row(
                Modifier.padding(top = 12.dp).fillMaxWidth().clip(CircleShape).background(Ink.copy(alpha = 0.08f)).padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                for (t in tabs) {
                    val on = t == tab
                    val count = when (t) { NotesTab.Tasks -> b.tasksLeft; NotesTab.Groceries -> b.groceriesLeft; NotesTab.Notes -> b.notes.size }
                    Row(
                        Modifier.testTag("notes_tab_${t.name.lowercase()}").weight(1f).heightIn(min = 40.dp).clip(CircleShape)
                            .background(if (on) Ink else Color.Transparent)
                            .selectable(on, role = Role.Tab) { tab = t }.padding(horizontal = 6.dp),
                        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(when (t) { NotesTab.Tasks -> R.string.notes_card_tasks; NotesTab.Groceries -> R.string.notes_card_groceries; NotesTab.Notes -> R.string.notes_card_notes }),
                            style = MaterialTheme.typography.labelLarge, color = if (on) CardGround else Ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = MaterialTheme.typography.labelLarge.fontSize),
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (count > 0 && t != NotesTab.Notes) Text(
                            "  $count", style = MaterialTheme.typography.labelMedium, color = (if (on) CardGround else Ink).copy(alpha = 0.7f), maxLines = 1,
                        )
                    }
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp)) {
                when (tab) {
                    NotesTab.Tasks -> TaskList(b.tasks, checked, ::mark, ::open)
                    NotesTab.Groceries -> GroceryList(b.groceries, checked) { g, done -> mark(g, done) }
                    NotesTab.Notes -> NoteList(b.notes, ::open)
                }
            }
        }
        // Just checked: taken back here, for a while.
        AnimatedVisibility(
            undo != null, Modifier.align(Alignment.BottomCenter).padding(10.dp),
            enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut(),
        ) {
            val u = remember { arrayOfNulls<Undo>(1) }
            undo?.let { u[0] = it }
            val shown = u[0] ?: return@AnimatedVisibility
            Row(
                Modifier.testTag("notes_undo").fillMaxWidth().height(48.dp).clip(CircleShape).background(Ink).padding(start = 18.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(shown.text, style = MaterialTheme.typography.bodyMedium, color = CardGround, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Box(
                    Modifier.heightIn(min = 40.dp).clip(CircleShape).clickable { mark(shown.item, false) }.padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(stringResource(R.string.notes_card_undo), style = MaterialTheme.typography.labelLarge, color = CardGround) }
            }
        }
    }
}

/** The app's own logo to the edges, whatever home's icons are cut to or packed as. */
internal fun app.untitledlauncher.system.IconLook.headLook() = copy(shape = app.untitledlauncher.data.IconShape.Square, pack = null)

/** The lines shown, those just checked kept at their place. */
@Composable
private fun rememberKept(fresh: List<BoardItem>, checked: Map<String, BoardItem>, type: String): List<BoardItem> {
    val shown = remember { arrayOf(emptyList<String>()) }
    val list = remember(fresh, checked.toMap()) { keepChecked(fresh, checked, shown[0], type) }
    // A line gone keeps its place: taken back, it returns there, not at the end.
    SideEffect { shown[0] = shown[0] + (list.map { it.key } - shown[0].toSet()) }
    return list
}

@Composable
private fun TaskList(tasks: List<BoardItem>, checked: Map<String, BoardItem>, mark: (BoardItem, Boolean, Offset?) -> Unit, open: (BoardItem) -> Unit) {
    val list = rememberKept(tasks, checked, NotesContract.TYPE_TASK)
    if (list.isEmpty()) { Empty(R.string.notes_card_empty_tasks); return }
    val context = LocalContext.current
    val fmt = DateFormat.getTimeFormat(context)
    val now by rememberMinuteClock()
    val scroll = rememberLazyListState()
    LazyColumn(Modifier.fillMaxSize().fadeEnds(scroll), scroll, contentPadding = PaddingValues(bottom = 64.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items(list, key = { it.key }) { t ->
            val late = !t.done && t.reminderAt != null && t.reminderAt <= now
            val sub = listOfNotNull(
                t.reminderAt?.let { at -> if (late) stringResource(R.string.notes_card_late, whenText(at, now, fmt)) else whenText(at, now, fmt) },
                t.takeIf { it.stepsTotal > 0 }?.let { "${it.stepsDone}/${it.stepsTotal}" },
                t.detail?.lineSequence()?.firstOrNull(),
            ).joinToString(" · ")
            val fade by animateFloatAsState(if (t.done) 0.55f else 1f, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "taskDone")
            val box = remember { arrayOf(Offset.Zero) }
            Row(
                Modifier.testTag("notes_task").animateItem().fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Ink.copy(alpha = 0.06f))
                    .clickable { open(t) }.padding(end = 12.dp).graphicsLayer { alpha = fade },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Notes' own box: ticks the task there.
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    val accent = accentOf(t.color)
                    CheckCircle(
                        t.done, if (late) MaterialTheme.colorScheme.error else if (accent.isNone) MaterialTheme.colorScheme.primary else accent.colors().strong,
                        { mark(t, !t.done, box[0]) },
                        Modifier.onGloballyPositioned { box[0] = it.boundsInRoot().center }, label = t.title,
                    )
                }
                Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                    StrikeText(t.title, t.done, MaterialTheme.typography.bodyLarge, color = Ink, lineColor = Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (sub.isNotEmpty()) Text(
                        sub, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = if (late) MaterialTheme.colorScheme.error else Ink.copy(alpha = 0.7f),
                    )
                }
            }
        }
    }
}

/** A reminder's time: today, the time alone; later, its day too. */
@Composable
internal fun whenText(at: Long, now: Long, fmt: java.text.DateFormat): String =
    if (android.text.format.DateUtils.isToday(at)) fmt.format(Date(at)) else "${dayName(at, now)} · ${fmt.format(Date(at))}"

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroceryList(groceries: List<BoardItem>, checked: Map<String, BoardItem>, mark: (BoardItem, Boolean) -> Unit) {
    val list = rememberKept(groceries, checked, NotesContract.TYPE_GROCERY)
    if (list.isEmpty()) { Empty(R.string.notes_card_empty_groceries); return }
    // By store, in Notes' order of stores.
    val stores = remember(list) { list.groupBy { it.listName.orEmpty() }.toList() }
    val scroll = rememberLazyListState()
    LazyColumn(Modifier.fillMaxSize().fadeEnds(scroll), scroll, contentPadding = PaddingValues(bottom = 64.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items(stores, key = { it.first }) { (store, items) ->
            Column(Modifier.animateItem()) {
                // The store's pill fills as its items go in the cart, and bounces once they all are.
                if (store.isNotEmpty()) ProgressPill(
                    store, accentOf(items.firstNotNullOfOrNull { it.color }), items.count { it.done }, items.size,
                    doneLabel = stringResource(R.string.notes_card_store_done), modifier = Modifier.padding(bottom = 6.dp).testTag("notes_store"),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (g in items) {
                        val ring = g.color?.let { Color(it) } ?: Ink.copy(alpha = 0.4f)
                        Row(
                            Modifier.testTag("notes_grocery").heightIn(min = 44.dp).clip(CircleShape)
                                .background(if (g.done) Color.Transparent else Ink.copy(alpha = 0.08f))
                                .border(1.5.dp, if (g.done) Ink.copy(alpha = 0.2f) else ring, CircleShape)
                                .toggleable(g.done, role = Role.Checkbox) { mark(g, it) }
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (g.done) { Icon(Icons.Rounded.ShoppingCart, null, Modifier.size(16.dp), tint = Ink.copy(alpha = 0.6f)); Spacer(Modifier.width(6.dp)) }
                            StrikeText(g.title, g.done, MaterialTheme.typography.bodyMedium, color = Ink.copy(alpha = if (g.done) 0.6f else 1f), lineColor = Ink.copy(alpha = 0.6f), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                            g.detail?.let { Text("  $it", style = MaterialTheme.typography.bodySmall, color = Ink.copy(alpha = 0.6f), maxLines = 1) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteList(notes: List<BoardItem>, open: (BoardItem) -> Unit) {
    if (notes.isEmpty()) { Empty(R.string.notes_card_empty_notes); return }
    val scroll = rememberLazyListState()
    LazyColumn(Modifier.fillMaxSize().fadeEnds(scroll), scroll, contentPadding = PaddingValues(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items(notes, key = { it.key }) { n ->
            Row(
                Modifier.testTag("notes_note").fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Ink.copy(alpha = 0.06f))
                    .clickable { open(n) }.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.width(5.dp).height(34.dp).clip(CircleShape).background(n.color?.let { Color(it) } ?: Ink.copy(alpha = 0.3f)))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(n.title.ifBlank { "…" }, style = MaterialTheme.typography.bodyLarge, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    n.detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Ink.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
                if (n.favorite) Icon(Icons.Rounded.Star, stringResource(R.string.notes_card_favorite), Modifier.padding(start = 8.dp).size(18.dp), tint = Ink.copy(alpha = 0.7f))
            }
        }
    }
}

@Composable
private fun Empty(text: Int) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(stringResource(text), style = MaterialTheme.typography.bodyMedium, color = Ink.copy(alpha = 0.7f))
    }
}
