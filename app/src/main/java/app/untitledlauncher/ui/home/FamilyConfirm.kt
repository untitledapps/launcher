package app.untitledlauncher.ui.home

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Timer
import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddTask
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.untitledlauncher.R
import app.untitledlauncher.search.AnswerKind
import app.untitledlauncher.system.Captured
import io.github.untitledapps.kit.components.glow
import io.github.untitledapps.kit.components.glowColors
import io.github.untitledapps.kit.components.rememberHaptics
import io.github.untitledapps.kit.sound.KitSound
import io.github.untitledapps.kit.sound.Sounds
import java.util.Date
import kotlinx.coroutines.launch

/** How long the confirmation stays: time to read it and take it back. */
internal const val CONFIRM_MILLIS = 3500L
/** A command's own (the flashlight, a timer, an alarm): two words, nothing to take back. */
private const val CONFIRM_SHORT_MILLIS = 2000L
/** Room around the card for its glow: fading, it's drawn as a picture, cut at its edge. */
private val GlowRoom = 24.dp

/** The card's air under it, over the navigation bar. */
internal val CONFIRM_BOTTOM = 45.dp

private fun stay(kind: AnswerKind) = when (kind) {
    AnswerKind.Flashlight, AnswerKind.Timer, AnswerKind.Alarm -> CONFIRM_SHORT_MILLIS
    else -> CONFIRM_MILLIS
}

/**
 * What another app of the family just took, confirmed on home: "Task added · Call Paul ·
 * tomorrow 18:00". It rises with a little bounce, with Notes' sound and a tap felt, the
 * family's glow turning round it as long as it's there; a tap opens it in Notes. It goes by
 * itself, card and glow fading together.
 */
@Composable
internal fun FamilyConfirm(captured: Captured?, onGone: () -> Unit, modifier: Modifier = Modifier, onUndo: (Captured) -> Unit = {}) {
    val last = remember { arrayOfNulls<Captured>(1) }
    if (captured != null) last[0] = captured
    val haptic = rememberHaptics()
    val glow = remember { Animatable(0f) }
    val access = androidx.compose.ui.platform.LocalAccessibilityManager.current
    // By when it landed: the same capture changed (Undo refused) isn't confirmed again.
    LaunchedEffect(captured?.at) {
        if (captured == null) return@LaunchedEffect
        haptic(HapticFeedbackType.Confirm)
        Sounds.play(KitSound.TaskDone)
        glow.snapTo(0f)
        launch { glow.animateTo(1f, tween(250)) }
        // Longer for who asked Android for time to act (TalkBack, say).
        kotlinx.coroutines.delay(stay(captured.kind).let { access?.calculateRecommendedTimeoutMillis(it, containsText = true, containsControls = captured.undoable) ?: it })
        onGone()
    }
    AnimatedVisibility(
        captured != null,
        modifier.windowInsetsPadding(WindowInsets.navigationBars).padding(bottom = CONFIRM_BOTTOM - GlowRoom),
        enter = slideInVertically(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow)) { it } +
            scaleIn(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow), initialScale = 0.7f) + fadeIn(),
        exit = fadeOut(tween(500)),
    ) {
        val c = last[0] ?: return@AnimatedVisibility
        val context = LocalContext.current
        val colors = glowColors()
        val ink = Color(0xFFF7F4FA)
        val scheme = MaterialTheme.colorScheme
        // Turning until the card is gone, its fade included.
        val spin by rememberInfiniteTransition(label = "confirm").animateFloat(0f, 360f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "spin")
        Row(
            Modifier
                .padding(GlowRoom)
                .testTag("family_confirm")
                .widthIn(max = 320.dp)
                .heightIn(min = 56.dp)
                .semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite }
                .glow(colors, { glow.value }, { spin })
                .clip(CircleShape)
                .background(DarkCard)
                .clickable { c.open?.let { runCatching { context.startActivity(it.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } }; onGone() }
                .padding(start = 8.dp, end = if (c.undoable && !c.undoFailed) 8.dp else 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(scheme.lightAccent()),
                contentAlignment = Alignment.Center,
            ) {
                val icon = when (c.kind) {
                    AnswerKind.Grocery -> Icons.Rounded.ShoppingCart
                    AnswerKind.Timer -> Icons.Rounded.Timer
                    AnswerKind.Alarm -> Icons.Rounded.Alarm
                    AnswerKind.Flashlight -> if (c.lit) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff
                    else -> Icons.Rounded.AddTask
                }
                Icon(icon, null, Modifier.size(22.dp), tint = Color(0xFF1B1B1F))
            }
            Spacer(Modifier.width(12.dp))
            // A command done from search says what it did, in the same card.
            val title = stringResource(when (c.kind) {
                AnswerKind.Grocery -> R.string.grocery_added
                AnswerKind.Timer -> R.string.timer_started
                AnswerKind.Alarm -> R.string.alarm_set
                AnswerKind.Flashlight -> if (c.lit) R.string.torch_on else R.string.torch_off
                else -> R.string.task_added
            })
            val more = if (c.undoFailed) stringResource(R.string.confirm_undo_failed)
            else listOfNotNull(c.title.ifEmpty { null }, c.store, c.reminderAt?.let { reminderText(it) }).joinToString(" · ")
            PillLines(title, more, ink, Modifier.weight(1f, fill = false))
            // Taken back in Notes (its contract says it can), once.
            if (c.undoable && !c.undoFailed) {
                Spacer(Modifier.width(10.dp))
                Box(
                    Modifier.height(40.dp).clip(CircleShape).background(Color.White).clickable { haptic(HapticFeedbackType.Reject); onUndo(c) }.padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) { androidx.compose.material3.Text(stringResource(R.string.undo), style = MaterialTheme.typography.labelLarge, color = Color(0xFF1B1B1F)) }
            }
        }
    }
}

/** "today 18:00", "tomorrow 18:00", else the day: "Fri 18:00". */
@Composable
private fun reminderText(at: Long): String {
    val time = DateFormat.getTimeFormat(LocalContext.current).format(Date(at))
    return when {
        DateUtils.isToday(at) -> stringResource(R.string.confirm_today_at, time)
        DateUtils.isToday(at - DateUtils.DAY_IN_MILLIS) -> stringResource(R.string.confirm_tomorrow_at, time)
        else -> "${DateFormat.format("EEE", at)} $time"
    }
}
