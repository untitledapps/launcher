package app.untitledlauncher.ui.settings

import io.github.untitledapps.kit.settings.APACHE_LICENSE
import io.github.untitledapps.kit.settings.Library
import io.github.untitledapps.kit.settings.MIT_LICENSE

/** Open source libraries shipped in the app, for the licenses page. Update when adding a dependency. */
internal val launcherLibraries = listOf(
    Library("Jetpack Compose", "Google / AOSP", "Apache 2.0", APACHE_LICENSE),
    Library("Material 3 & Material Icons", "Google / AOSP", "Apache 2.0", APACHE_LICENSE),
    Library("AndroidX Activity, Lifecycle, Core", "Google / AOSP", "Apache 2.0", APACHE_LICENSE),
    Library("DataStore", "Google / AOSP", "Apache 2.0", APACHE_LICENSE),
    Library("ProfileInstaller", "Google / AOSP", "Apache 2.0", APACHE_LICENSE),
    Library("Material Color Utilities", "Google", "Apache 2.0", APACHE_LICENSE),
    Library("MaterialKolor", "Jordon de Hoog", "MIT", MIT_LICENSE),
    Library("Kotlin, Coroutines, Serialization", "JetBrains", "Apache 2.0", APACHE_LICENSE),
    Library("Tabler Icons", "Paweł Kuna", "MIT", MIT_LICENSE),
    Library("Google Sans Flex (clock font)", "The Google Sans Flex Project Authors", "SIL OFL 1.1", "https://openfontlicense.org"),
)
