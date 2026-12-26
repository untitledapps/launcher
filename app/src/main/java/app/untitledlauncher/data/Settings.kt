package app.untitledlauncher.data

import io.github.untitledapps.kit.theme.ColorSource
import io.github.untitledapps.kit.theme.ContrastChoice
import io.github.untitledapps.kit.theme.PaletteChoice
import io.github.untitledapps.kit.theme.ThemeMode

import androidx.annotation.StringRes
import app.untitledlauncher.R
import io.github.untitledapps.kit.theme.Accent
import app.untitledlauncher.weather.Place
import app.untitledlauncher.weather.TempUnit
import kotlinx.serialization.Serializable

// Appearance: the same choices as Untitled Notes, so both apps can look alike.

// Launcher

/** When "What's new" opens by itself: after each update, or never. */
@Serializable
enum class WhatsNewMode(@StringRes val label: Int) { AfterUpdate(R.string.whats_new_after_updates), Never(R.string.whats_new_never) }

/** Where the drawer's search bar sits. */
@Serializable
enum class DrawerBarPosition(@StringRes val label: Int) { Top(R.string.bar_top), Bottom(R.string.bar_bottom) }

@Serializable
/** How the home search bar looks: filled, see-through (icon and hint only), outlined, or in the theme's tone. */
enum class SearchBarStyle(@StringRes val label: Int) { Filled(R.string.bar_filled), Clear(R.string.bar_clear), Outline(R.string.bar_outline), Tonal(R.string.bar_tonal) }

enum class SearchBarPosition(@StringRes val label: Int) { Top(R.string.bar_top), Bottom(R.string.bar_bottom), Hidden(R.string.bar_hidden) }

/** What a swipe down on the home screen does. */
@Serializable
enum class SwipeDownAction(@StringRes val label: Int) {
    Search(R.string.swipe_search), Notifications(R.string.swipe_notifications), QuickSettings(R.string.swipe_quick_settings), Nothing(R.string.swipe_nothing),
}

/** What a home gesture can do. */
@Serializable
enum class HomeAction(@StringRes val label: Int) {
    Nothing(R.string.swipe_nothing), Search(R.string.swipe_search), Drawer(R.string.action_drawer),
    Notifications(R.string.swipe_notifications), QuickSettings(R.string.swipe_quick_settings),
    Lock(R.string.action_lock), Recents(R.string.action_recents), Screenshot(R.string.action_screenshot), PowerMenu(R.string.action_power),
}

/** Where on the home screen a swipe down may start. */
@Serializable
enum class SwipeZone(@StringRes val label: Int) { Anywhere(R.string.zone_anywhere), TopHalf(R.string.zone_top_half), BottomHalf(R.string.zone_bottom_half) }

/** How far the finger travels before the swipe counts. */
@Serializable
enum class SwipeDistance(@StringRes val label: Int, val dp: Int) { Short(R.string.distance_short, 40), Medium(R.string.distance_medium, 72), Long(R.string.distance_long, 120) }

/** Where "Search the web" goes. Only the browser goes online, the launcher never does. */
@Serializable
enum class WebEngine(val label: String, val url: String?) {
    Google("Google", "https://www.google.com/search?q="),
    DuckDuckGo("DuckDuckGo", "https://duckduckgo.com/?q="),
    Brave("Brave Search", "https://search.brave.com/search?q="),
    Startpage("Startpage", "https://www.startpage.com/do/search?q="),
    Ecosia("Ecosia", "https://www.ecosia.org/search?q="),
    Qwant("Qwant", "https://www.qwant.com/?q="),
    Bing("Bing", "https://www.bing.com/search?q="),
    /** Whatever the phone uses for a web search. */
    System("", null),
}

/** Where search looks besides apps, each turned on by the user (and its permission). */
@Serializable
enum class Source(@StringRes val label: Int, @StringRes val sub: Int? = null) {
    Contacts(R.string.source_contacts),
    Notes(R.string.source_notes),
    Calendar(R.string.source_calendar),
    Messages(R.string.source_messages, R.string.source_messages_sub),
    Calls(R.string.source_calls, R.string.source_calls_sub),
    Notifications(R.string.source_notifications, R.string.source_notifications_sub),
    Files(R.string.source_files, R.string.source_files_sub),
}

/** The clock's old typefaces: read once to set the width of the new font, then unused. */
@Serializable
enum class ClockFont { Phone, Flex, Condensed, Serif, Mono }

/** The clock block's face; each carries the date and the weather. Classic is gone: read as Wide. */
@Serializable
enum class ClockStyle(@StringRes val label: Int) {
    Classic(R.string.clock_wide), Wide(R.string.clock_wide), Tall(R.string.clock_tall), Side(R.string.clock_side),
    /** Small, on one line with the date: room left for the rest. */
    Line(R.string.clock_line),
    /** The time in words, lit in a grid of letters. */
    Words(R.string.clock_words);

    companion object {
        val choices = listOf(Wide, Tall, Side, Line, Words)
    }
}

/** How the clock's digits are drawn: the one font filled or as an outline, or in round dots. */
@Serializable
/** How the seconds line under the time moves: filling, with a light at its tip, a dot on its rail, or waving. */
enum class SecondsStyle(@StringRes val label: Int) { Fill(R.string.seconds_fill), Comet(R.string.seconds_comet), Dot(R.string.seconds_dot), Wavy(R.string.seconds_wavy) }

enum class ClockType(@StringRes val label: Int) { Rounded(R.string.clock_type_rounded), Outline(R.string.clock_type_outline), Dots(R.string.clock_type_dots) }

/** The digits' color: white (dark on a light wallpaper), two of the theme's, or the wallpaper's own. */
@Serializable
enum class ClockColor(@StringRes val label: Int) { White(R.string.clock_color_white), Accent(R.string.clock_color_accent), Tertiary(R.string.clock_color_tertiary), Wallpaper(R.string.clock_color_wallpaper) }

@Serializable
enum class IconStyle(@StringRes val label: Int) {
    /** The app's own icon. */
    Original(R.string.icons_original),
    /** The app's monochrome layer tinted with the theme (Material You themed icons, Android 13+). */
    Themed(R.string.icons_themed),
}

@Serializable
enum class IconShape(@StringRes val label: Int) { Circle(R.string.shape_circle), Squircle(R.string.shape_squircle), Rounded(R.string.shape_rounded), Square(R.string.shape_square) }

@Serializable
enum class IconSize(@StringRes val label: Int, val dp: Int) { Small(R.string.size_small, 44), Medium(R.string.size_medium, 52), Large(R.string.size_large, 60) }

/** The room between the drawer's rows. */
@Serializable
enum class DrawerSpacing(@StringRes val label: Int, val dp: Int) { Tight(R.string.spacing_tight, 6), Normal(R.string.spacing_normal, 14), Roomy(R.string.spacing_roomy, 24) }

@Serializable
data class LauncherSettings(
    // Appearance
    val themeMode: ThemeMode = ThemeMode.System,
    val colorSource: ColorSource = ColorSource.System,
    val paletteStyle: PaletteChoice = PaletteChoice.TonalSpot,
    val contrast: ContrastChoice = ContrastChoice.Standard,
    val seed: Accent = Accent.Purple,
    val pureBlack: Boolean = false,
    // Home
    val searchBar: SearchBarPosition = SearchBarPosition.Top,
    val drawerBar: DrawerBarPosition = DrawerBarPosition.Top,
    val showDate: Boolean = true,
    val clockFont: ClockFont = ClockFont.Phone,
    val clockStyle: ClockStyle = ClockStyle.Wide,
    val clockType: ClockType = ClockType.Rounded,
    /** The digits' width and weight, in steps: 0 (narrow, thin) to 6 (wide, bold); null: from the old font, once. */
    val clockWidth: Int? = null,
    val clockWeight: Int = 3,
    val clockColor: ClockColor = ClockColor.White,
    /** The weather in the clock's line (when the forecast is on). */
    val clockWeather: Boolean = true,
    /** A thin line under the time that fills once a minute. */
    val clockSeconds: Boolean = false,
    /** How that line moves; its color is the clock's. */
    val secondsStyle: SecondsStyle = SecondsStyle.Fill,
    /** Android's status bar (time, battery, notifications) over the launcher; hidden, a swipe from the top brings it back for a moment. */
    val statusBar: Boolean = true,
    /** Before [searchBarStyle]: the bar without its fill. Read once, as [SearchBarStyle.Clear]. */
    val searchBarClear: Boolean = false,
    /** How the home search bar looks; see [barStyle]. */
    val searchBarStyle: SearchBarStyle = SearchBarStyle.Filled,
    /** Its height in dp, 40 to 64 by 4. */
    val searchBarHeight: Int = 48,
    /** A mic at its end, for the phone's voice search. */
    val searchBarMic: Boolean = false,
    /** The search bar in home's column stays at the top as home scrolls, like the folded clock. */
    val searchBarFollows: Boolean = false,
    /** The badge shows how many notifications, not just a dot. */
    val badgeCount: Boolean = false,
    /** The song playing, on home; needs notification access. */
    val musicCard: Boolean = true,
    /** The open music card folds back into its pill when anything else is done on home. */
    val musicAutoFold: Boolean = true,
    /** The pill's other cards, swiped through: the next alarm, the next event, the weather. */
    val stackAlarm: Boolean = true,
    val stackEvents: Boolean = true,
    /** On from the start, as the clock's: with [weather] off nothing shows, and turning it on anywhere brings the card. */
    val stackWeather: Boolean = true,
    /** A card that turns urgent (an alarm within the hour, an event about to start) comes to the front. */
    val stackUrgent: Boolean = true,
    val stackBattery: Boolean = true,
    val stackTorch: Boolean = true,
    val stackNotifications: Boolean = true,
    /** Untitled Notes' tasks, groceries and notes, when it's installed. */
    val stackNotesApp: Boolean = true,
    /** Off until turned on: the only feature that goes online, to fetch the forecast. */
    val weather: Boolean = false,
    /** A place picked by name; null: the phone's location. */
    val weatherPlace: Place? = null,
    val tempUnit: TempUnit = TempUnit.Auto,
    /** The next alarm under the clock, in the evening or when it rings within 12 hours. */
    val alarmReminder: Boolean = true,
    // Gestures
    val swipeDown: SwipeDownAction = SwipeDownAction.Search,
    val swipeZone: SwipeZone = SwipeZone.Anywhere,
    val swipeDistance: SwipeDistance = SwipeDistance.Medium,
    /** A swipe down that starts at the very top edge still opens the notifications. */
    val topEdgeNotifications: Boolean = false,
    /** Two taps on an empty spot of the home screen. */
    val doubleTap: HomeAction = HomeAction.Nothing,
    /** The page listing hidden apps asks for the fingerprint or screen lock. */
    val lockHidden: Boolean = false,
    /** The first screen was left. */
    val onboarded: Boolean = false,
    /** The first-launch tour was seen (or skipped). */
    val tourDone: Boolean = false,
    val whatsNew: WhatsNewMode = WhatsNewMode.AfterUpdate,
    /** The version whose "What's new" was last seen; empty before the first. */
    val lastSeenVersion: String = "",
    /** At each launch, GitHub is asked for the latest version; off until turned on. */
    val checkUpdates: Boolean = false,
    /** "Stay up to date?" was answered. */
    val updatesAsked: Boolean = false,
    /** When to say again that a newer version may be out, after a "Later". */
    val updateReminderAt: Long? = null,
    val haptics: Boolean = true,
    // Search
    val autoKeyboard: Boolean = true,
    val searchSettings: Boolean = true,
    /** Enter opens the first result. */
    val enterLaunches: Boolean = true,
    /** Calculations, conversions, links and numbers read from the query. */
    val quickAnswers: Boolean = true,
    /** Exchange rates fetched online for "100 usd to eur"; off until turned on. */
    val currencies: Boolean = false,
    /** "youtube cats" searches YouTube; a row of apps that can search for the query. */
    val searchInApps: Boolean = true,
    /** Packages not searched in, turned off one by one. */
    val searchInAppsOff: Set<String> = emptySet(),
    val webSearch: Boolean = true,
    val webEngine: WebEngine = WebEngine.Google,
    /** What the engine guesses, as you type; off until turned on (it sends what's typed). */
    val webSuggestions: Boolean = false,
    /** Untitled Notes needs no prompt (same signature); the others ask first. */
    val sources: Set<Source> = setOf(Source.Notes),
    /** Places search doesn't suggest looking in: the reminder was closed, or they were turned off. */
    val sourceHintsOff: Set<Source> = emptySet(),
    /** When a reminder was last answered: one a day. */
    val sourceHintAt: Long? = null,
    /** Launches and what was picked after each query are remembered this long. */
    val historyDays: Int = 90,
    // Icons
    val iconStyle: IconStyle = IconStyle.Themed,
    val iconShape: IconShape = IconShape.Circle,
    /** An installed icon pack's package; apps it doesn't cover keep the style above. */
    val iconPack: String? = null,
    /** A dot on apps with notifications (needs notification access). */
    val badges: Boolean = true,
    val iconSize: IconSize = IconSize.Medium,
    val showLabels: Boolean = true,
    val drawerColumns: Int = 4,
    val drawerSpacing: DrawerSpacing = DrawerSpacing.Normal,
    /** A name too long for one line goes on a second, instead of being cut. */
    val twoLineLabels: Boolean = false,
    /** Apps kept by the drawer's bar, in their order (their keys): two rows at most. */
    val drawerFavorites: List<String> = emptyList(),
    /** Apps' shortcuts (YouTube's Search…) among the results. */
    val searchShortcuts: Boolean = true,
    /** Typed commands (a timer, an alarm, a call…) among the results. */
    val searchCommands: Boolean = true,
    /** Their words not understood any more, and the user's own (see [app.untitledlauncher.search.CommandWords]). */
    val commandsOff: Set<String> = emptySet(),
    val commandsAdded: Map<String, List<String>> = emptyMap(),
    /** In the dark theme, the wallpaper a little darker behind home. */
    val dimWallpaper: Boolean = false,
    /** The folder of the daily backup (a tree URI), null when it's off; and when the last one was written. */
    val backupFolder: String? = null,
    val lastBackupAt: Long? = null,
)

/** The words search's commands answer to. */
fun LauncherSettings.commandWords() = app.untitledlauncher.search.CommandWords.of(commandsOff, commandsAdded)

/**
 * Another clock face, on its own first look: the digits' type, width and weight back to their
 * defaults (a face set narrow and thin shouldn't pass that on). What it shows (date, weather,
 * seconds) and its color are kept: they're choices about home, not about the face.
 */
fun LauncherSettings.withClockFace(face: ClockStyle): LauncherSettings {
    val first = LauncherSettings()
    return copy(clockStyle = face, clockType = first.clockType, clockWidth = 3, clockWeight = first.clockWeight)
}

/** Where an app shows. */
@Serializable
enum class Visibility(@StringRes val label: Int) {
    Shown(R.string.visibility_shown),
    /** Not in the drawer, but search finds it. */
    SearchOnly(R.string.visibility_search_only),
    /** Nowhere. */
    Hidden(R.string.visibility_hidden),
}

/** A widget on the home screen: the system's id for it and the height it was given. */
@Serializable
data class HomeWidget(val id: Int, val heightDp: Int)

/** What the home screen is made of, top to bottom. */
@Serializable
enum class BlockKind { Search, Clock, Date, Weather, Music, Widget, Gap, Spacer }

/**
 * One piece of the home screen. Widgets carry their id and size; the clock, the date and the
 * weather a scale. [BlockKind.Gap] is the free space that splits the top from the bottom;
 * [BlockKind.Spacer]s are empty rows of a chosen height, as many as wanted ([widgetId] tells
 * them apart).
 */
@Serializable
data class HomeBlock(
    val kind: BlockKind,
    val widgetId: Int = 0,
    val heightDp: Int = 0,
    val widthPct: Int = 100,
    val scale: Float = 1f,
    /** A widget's cells on the home grid, across and down (0: from the old height and width). */
    val spanX: Int = 0,
    val spanY: Int = 0,
) {
    val key: String get() = when (kind) {
        BlockKind.Widget -> "w$widgetId"
        BlockKind.Spacer -> "s$widgetId"
        else -> kind.name
    }

    companion object {
        /** The first layout: the one the launcher had before blocks, from the old settings. */
        fun defaults(s: LauncherSettings, widgets: List<HomeWidget>): List<HomeBlock> = buildList {
            if (s.searchBar == SearchBarPosition.Top) add(HomeBlock(BlockKind.Search))
            add(HomeBlock(BlockKind.Clock))
            if (s.showDate) add(HomeBlock(BlockKind.Date))
            for (w in widgets) add(HomeBlock(BlockKind.Widget, w.id, w.heightDp))
            add(HomeBlock(BlockKind.Gap))
            // The pill holds more than the song: it's there whatever "Now playing" says.
            add(HomeBlock(BlockKind.Music))
            if (s.searchBar == SearchBarPosition.Bottom) add(HomeBlock(BlockKind.Search))
        }

        /**
         * Home's one order, whatever [blocks] held (an older layout, a backup): the search bar
         * first if it's on top, the clock, the rest as placed, then at the foot the pill, with
         * a search bar at the bottom under it. No weather of its own any more: the clock shows it.
         */
        fun arranged(blocks: List<HomeBlock>): List<HomeBlock> {
            val gap = blocks.indexOfFirst { it.kind == BlockKind.Gap }
            val bar = blocks.firstOrNull { it.kind == BlockKind.Search }
            val low = gap >= 0 && blocks.indexOf(bar) > gap
            fun rest(part: List<HomeBlock>) = part.filter { it.kind != BlockKind.Search && it.kind != BlockKind.Gap && it.kind != BlockKind.Weather && !fixed(it) }
            return buildList {
                if (bar != null && !low) add(bar)
                blocks.firstOrNull { it.kind == BlockKind.Clock }?.let { add(it) }
                addAll(rest(if (gap < 0) blocks else blocks.subList(0, gap)))
                add(if (gap < 0) HomeBlock(BlockKind.Gap) else blocks[gap])
                if (gap >= 0) addAll(rest(blocks.subList(gap + 1, blocks.size)))
                blocks.firstOrNull { it.kind == BlockKind.Music }?.let { add(it) }
                if (bar != null && low) add(bar)
            }
        }

        /** Whether [blocks] are in that order already. */
        fun inOrder(blocks: List<HomeBlock>): Boolean = arranged(blocks).filter { it in blocks } == blocks

        /** Whether [b] never moves: the clock at the top, the pill at the foot. */
        fun fixed(b: HomeBlock) = b.kind == BlockKind.Clock || b.kind == BlockKind.Music

        /** The search bar put in one of its two places, the very foot ([low]) or the very top. */
        fun placeBar(blocks: List<HomeBlock>, low: Boolean): List<HomeBlock> {
            val bar = blocks.firstOrNull { it.kind == BlockKind.Search } ?: return blocks
            val rest = arranged(blocks - bar)
            return if (low) rest + bar else listOf(bar) + rest
        }

        /**
         * A layout from a backup, with this phone's widgets put back: each after the block it
         * came after here, if the layout has it, else before the free space; in their order.
         */
        fun withWidgets(saved: List<HomeBlock>, now: List<HomeBlock>): List<HomeBlock> {
            var out = saved.filterNot { it.kind == BlockKind.Widget }
            if (out.none { it.kind == BlockKind.Gap }) out = out + HomeBlock(BlockKind.Gap)
            var after: String? = null
            for (b in now) {
                if (b.kind != BlockKind.Widget) { after = b.key; continue }
                val at = out.indexOfFirst { it.key == after }
                out = if (at >= 0) out.toMutableList().apply { add(at + 1, b) } else insert(out, b)
                after = b.key
            }
            return arranged(out)
        }

        /** A new empty row, [heightDp] tall, with an id of its own. */
        fun spacer(blocks: List<HomeBlock>, heightDp: Int = 48) =
            HomeBlock(BlockKind.Spacer, (blocks.filter { it.kind == BlockKind.Spacer }.maxOfOrNull { it.widgetId } ?: 0) + 1, heightDp)

        /** A new block, in its own place if it has one, else before the free space. */
        fun insert(blocks: List<HomeBlock>, b: HomeBlock): List<HomeBlock> {
            if (b.kind == BlockKind.Search) return arranged(listOf(b) + blocks)
            val gap = blocks.indexOfFirst { it.kind == BlockKind.Gap }.takeIf { it >= 0 } ?: blocks.size
            return arranged(blocks.toMutableList().apply { add(gap, b) })
        }

        /**
         * The search bar put where the settings say, after a change there. The date and the
         * weather are left alone: a block taken off home would come back by itself.
         */
        fun follow(blocks: List<HomeBlock>, s: LauncherSettings): List<HomeBlock> {
            var out = blocks
            if (out.none { it.kind == BlockKind.Gap }) out = out + HomeBlock(BlockKind.Gap)
            val search = out.indexOfFirst { it.kind == BlockKind.Search }
            val gap = out.indexOfFirst { it.kind == BlockKind.Gap }
            when (s.searchBar) {
                SearchBarPosition.Hidden -> if (search >= 0) out = out.filterNot { it.kind == BlockKind.Search }
                SearchBarPosition.Top -> if (search < 0 || search > gap) out = listOf(HomeBlock(BlockKind.Search)) + out.filterNot { it.kind == BlockKind.Search }
                SearchBarPosition.Bottom -> if (search < 0 || search < gap) out = out.filterNot { it.kind == BlockKind.Search } + HomeBlock(BlockKind.Search)
            }
            return arranged(out)
        }

        /** Whether the search bar sits above the free space. */
        fun searchOnTop(blocks: List<HomeBlock>): Boolean {
            val search = blocks.indexOfFirst { it.kind == BlockKind.Search }
            val gap = blocks.indexOfFirst { it.kind == BlockKind.Gap }
            return search >= 0 && (gap < 0 || search < gap)
        }

        /**
         * The other way: the settings as the blocks now say. Nothing taken off home turns the date
         * or the weather off: they're the clock's again when it comes back, as they were.
         */
        fun settingsOf(blocks: List<HomeBlock>, s: LauncherSettings): LauncherSettings {
            val search = blocks.indexOfFirst { it.kind == BlockKind.Search }
            val gap = blocks.indexOfFirst { it.kind == BlockKind.Gap }
            return s.copy(
                searchBar = when {
                    search < 0 -> SearchBarPosition.Hidden
                    search > gap -> SearchBarPosition.Bottom
                    else -> SearchBarPosition.Top
                },
            )
        }
    }
}

/** What the user changed about one app. */
@Serializable
data class AppPrefs(
    val name: String? = null,
    /** Extra words search matches, beside the names. */
    val keywords: List<String> = emptyList(),
    val visibility: Visibility = Visibility.Shown,
    /** Queries (normalized) for which this app always comes first: "ba" → the bank. */
    val pinnedFor: List<String> = emptyList(),
)

/** The search bar's look, the old see-through switch included. */
fun LauncherSettings.barStyle(): SearchBarStyle = if (searchBarClear) SearchBarStyle.Clear else searchBarStyle
