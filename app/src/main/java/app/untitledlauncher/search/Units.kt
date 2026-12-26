package app.untitledlauncher.search

/**
 * Unit conversions in the search field: "5 km to mi", "70 f in c", "3 cups", "180 lb".
 * Without a target, the usual counterpart (metric ↔ imperial). Offline, exact factors.
 */
object Units {
    enum class Kind { Length, Mass, Temperature, Volume, Speed, Area, Data }

    /** [factor]: how many of the kind's base unit one of these makes (temperatures convert apart). */
    class Unit(val kind: Kind, val symbol: String, val factor: Double, vararg val aliases: String)

    data class Conversion(val amount: Double, val from: Unit, val result: Double, val to: Unit)

    private val all = listOf(
        Unit(Kind.Length, "mm", 0.001, "mm", "millimeter", "millimeters", "millimetre", "millimetres", "millimètre", "millimètres"),
        Unit(Kind.Length, "cm", 0.01, "cm", "centimeter", "centimeters", "centimetre", "centimetres", "centimètre", "centimètres"),
        Unit(Kind.Length, "m", 1.0, "m", "meter", "meters", "metre", "metres", "mètre", "mètres"),
        Unit(Kind.Length, "km", 1000.0, "km", "kilometer", "kilometers", "kilometre", "kilometres", "kilomètre", "kilomètres"),
        Unit(Kind.Length, "in", 0.0254, "in", "inch", "inches", "\"", "pouce", "pouces"),
        Unit(Kind.Length, "ft", 0.3048, "ft", "foot", "feet", "'", "pied", "pieds"),
        Unit(Kind.Length, "yd", 0.9144, "yd", "yard", "yards"),
        Unit(Kind.Length, "mi", 1609.344, "mi", "mile", "miles"),
        Unit(Kind.Mass, "mg", 1e-6, "mg", "milligram", "milligrams", "milligramme", "milligrammes"),
        Unit(Kind.Mass, "g", 0.001, "g", "gram", "grams", "gramme", "grammes"),
        Unit(Kind.Mass, "kg", 1.0, "kg", "kilo", "kilos", "kilogram", "kilograms", "kilogramme", "kilogrammes"),
        Unit(Kind.Mass, "t", 1000.0, "t", "tonne", "tonnes", "ton", "tons"),
        Unit(Kind.Mass, "oz", 0.028349523125, "oz", "ounce", "ounces", "once", "onces"),
        Unit(Kind.Mass, "lb", 0.45359237, "lb", "lbs", "pound", "pounds", "livre", "livres"),
        Unit(Kind.Mass, "st", 6.35029318, "st", "stone", "stones"),
        Unit(Kind.Temperature, "°C", 0.0, "c", "°c", "celsius", "degc"),
        Unit(Kind.Temperature, "°F", 0.0, "f", "°f", "fahrenheit", "degf"),
        Unit(Kind.Temperature, "K", 0.0, "k", "kelvin", "kelvins"),
        Unit(Kind.Volume, "ml", 0.001, "ml", "milliliter", "milliliters", "millilitre", "millilitres"),
        Unit(Kind.Volume, "cl", 0.01, "cl", "centiliter", "centilitre", "centilitres"),
        Unit(Kind.Volume, "dl", 0.1, "dl", "deciliter", "décilitre", "decilitre"),
        Unit(Kind.Volume, "l", 1.0, "l", "liter", "liters", "litre", "litres"),
        Unit(Kind.Volume, "gal", 3.785411784, "gal", "gallon", "gallons"),
        Unit(Kind.Volume, "qt", 0.946352946, "qt", "quart", "quarts"),
        Unit(Kind.Volume, "pt", 0.473176473, "pt", "pint", "pints"),
        Unit(Kind.Volume, "cup", 0.2365882365, "cup", "cups", "tasse", "tasses"),
        Unit(Kind.Volume, "fl oz", 0.0295735295625, "fl oz", "floz", "fluid ounce", "fluid ounces"),
        Unit(Kind.Volume, "tbsp", 0.01478676478125, "tbsp", "tablespoon", "tablespoons", "cas", "c. à s."),
        Unit(Kind.Volume, "tsp", 0.00492892159375, "tsp", "teaspoon", "teaspoons", "cac", "c. à c."),
        Unit(Kind.Speed, "km/h", 1 / 3.6, "km/h", "kmh", "kph", "kmph"),
        Unit(Kind.Speed, "mph", 0.44704, "mph", "mi/h"),
        Unit(Kind.Speed, "m/s", 1.0, "m/s", "mps"),
        Unit(Kind.Speed, "kn", 0.514444, "kn", "knot", "knots", "noeud", "noeuds", "nœud", "nœuds"),
        Unit(Kind.Area, "m²", 1.0, "m2", "m²", "sqm"),
        Unit(Kind.Area, "km²", 1e6, "km2", "km²"),
        Unit(Kind.Area, "ha", 1e4, "ha", "hectare", "hectares"),
        Unit(Kind.Area, "ac", 4046.8564224, "ac", "acre", "acres"),
        Unit(Kind.Area, "ft²", 0.09290304, "ft2", "ft²", "sqft"),
        Unit(Kind.Area, "mi²", 2589988.110336, "mi2", "mi²"),
        Unit(Kind.Data, "KB", 1e3, "kb", "kilobyte", "kilobytes", "ko"),
        Unit(Kind.Data, "MB", 1e6, "mb", "megabyte", "megabytes", "mo"),
        Unit(Kind.Data, "GB", 1e9, "gb", "gigabyte", "gigabytes", "go"),
        Unit(Kind.Data, "TB", 1e12, "tb", "terabyte", "terabytes"),
        Unit(Kind.Data, "KiB", 1024.0, "kib"),
        Unit(Kind.Data, "MiB", 1048576.0, "mib"),
        Unit(Kind.Data, "GiB", 1073741824.0, "gib"),
        Unit(Kind.Data, "TiB", 1099511627776.0, "tib"),
    )
    private val byAlias = HashMap<String, Unit>().apply { for (u in all) for (a in u.aliases) put(a, u) }

    /** The usual counterpart when no target is typed. */
    private val counterpart = mapOf(
        "mm" to "in", "cm" to "in", "m" to "ft", "km" to "mi", "in" to "cm", "ft" to "m", "yd" to "m", "mi" to "km",
        "mg" to "oz", "g" to "oz", "kg" to "lb", "t" to "lb", "oz" to "g", "lb" to "kg", "st" to "kg",
        "°C" to "°F", "°F" to "°C", "K" to "°C",
        "ml" to "fl oz", "cl" to "fl oz", "dl" to "cup", "l" to "gal", "gal" to "l", "qt" to "l", "pt" to "ml",
        "cup" to "ml", "fl oz" to "ml", "tbsp" to "ml", "tsp" to "ml",
        "km/h" to "mph", "mph" to "km/h", "m/s" to "km/h", "kn" to "km/h",
        "m²" to "ft²", "km²" to "mi²", "ha" to "ac", "ac" to "ha", "ft²" to "m²", "mi²" to "km²",
        "KB" to "KiB", "MB" to "MiB", "GB" to "GiB", "TB" to "TiB", "KiB" to "KB", "MiB" to "MB", "GiB" to "GB", "TiB" to "TB",
    )
    private val bySymbol = all.associateBy { it.symbol }

    private val pattern = Regex("""^(-?\d+(?:[.,]\d+)?)\s*(.+?)(?:\s+(?:to|in|en|vers|as|->|=)\s+(.+))?$""")

    fun convert(input: String): Conversion? {
        val m = pattern.matchEntire(input.trim().lowercase()) ?: return null
        val amount = m.groupValues[1].replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() } ?: return null
        val from = byAlias[m.groupValues[2].trim()] ?: return null
        val target = m.groupValues[3].trim()
        val to = if (target.isEmpty()) bySymbol[counterpart[from.symbol]] ?: return null else byAlias[target] ?: return null
        if (to.kind != from.kind || to === from) return null
        // A bare letter alone ("5 m", "3 t", "2 l") is too often something else; ask for a target.
        if (target.isEmpty() && m.groupValues[2].trim().length == 1 && from.kind != Kind.Temperature) return null
        val result = if (from.kind == Kind.Temperature) temperature(amount, from.symbol, to.symbol) else amount * from.factor / to.factor
        if (!result.isFinite()) return null
        return Conversion(amount, from, result, to)
    }

    private fun temperature(v: Double, from: String, to: String): Double {
        val c = when (from) { "°F" -> (v - 32) * 5 / 9; "K" -> v - 273.15; else -> v }
        return when (to) { "°F" -> c * 9 / 5 + 32; "K" -> c + 273.15; else -> c }
    }

    /** "3.10686 mi": up to 6 significant digits, and the unit. */
    fun format(v: Double, unit: Unit): String {
        val n = if (v == 0.0) "0" else java.math.BigDecimal(v).round(java.math.MathContext(6)).stripTrailingZeros().toPlainString()
        return "$n ${unit.symbol}"
    }
}
