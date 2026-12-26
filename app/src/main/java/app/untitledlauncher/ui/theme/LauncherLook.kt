package app.untitledlauncher.ui.theme

import app.untitledlauncher.data.LauncherSettings
import io.github.untitledapps.kit.theme.Look

/** The appearance settings, as the kit's theme takes them. */
fun LauncherSettings.look() = Look(themeMode, colorSource, seed, paletteStyle, contrast, pureBlack)

fun LauncherSettings.with(look: Look) = copy(
    themeMode = look.themeMode, colorSource = look.colorSource, seed = look.seed,
    paletteStyle = look.paletteStyle, contrast = look.contrast, pureBlack = look.pureBlack,
)
