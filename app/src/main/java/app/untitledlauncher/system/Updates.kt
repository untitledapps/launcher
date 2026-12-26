package app.untitledlauncher.system

import app.untitledlauncher.data.LauncherSettings
import io.github.untitledapps.kit.updates.AppUpdates
import io.github.untitledapps.kit.updates.UpdateChoices

/** New versions of the launcher, as every Untitled app hears of them. */
val LauncherUpdates = AppUpdates("https://github.com/untitledapps/launcher")

val LauncherSettings.updateChoices get() = UpdateChoices(checkUpdates, updatesAsked, updateReminderAt)

fun LauncherSettings.with(c: UpdateChoices) = copy(checkUpdates = c.checking, updatesAsked = c.asked, updateReminderAt = c.remindAt)
