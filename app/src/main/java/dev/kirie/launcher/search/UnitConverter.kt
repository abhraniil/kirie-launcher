package dev.kirie.launcher.search

import java.util.Locale
/**
 * Converts "10 km to mi", "5 kg in lb", "72 f to c", "2 gb = mb" and the like.
 * A bare amount with a unit, "10 km" or "72 °F", converts to the usual unit on the other
 * side of the metric/imperial divide, as Google's answer box does.
 * Returns null when the query isn't a conversion between two known units of the same kind.
 */
object UnitConverter {

    data class Result(val value: Double, val from: String, val to: String, val input: Double)

    private enum class Kind { LENGTH, MASS, VOLUME, SPEED, DATA, TEMPERATURE, TIME, AREA }

    /** A unit: its kind, the factor to the kind's base unit, and the name shown. */
    private class Unit(val kind: Kind, val factor: Double, val label: String)

    private val units: Map<String, Unit> = buildMap {
        fun add(kind: Kind, factor: Double, label: String, vararg names: String) = names.forEach { put(it, Unit(kind, factor, label)) }
        // Length, base metre.
        add(Kind.LENGTH, 0.001, "mm", "mm", "millimeter", "millimeters", "millimetre", "millimetres")
        add(Kind.LENGTH, 0.01, "cm", "cm", "centimeter", "centimeters", "centimetre", "centimetres")
        add(Kind.LENGTH, 1.0, "m", "m", "meter", "meters", "metre", "metres")
        add(Kind.LENGTH, 1000.0, "km", "km", "kilometer", "kilometers", "kilometre", "kilometres")
        add(Kind.LENGTH, 0.0254, "in", "in", "inch", "inches")
        add(Kind.LENGTH, 0.3048, "ft", "ft", "foot", "feet")
        add(Kind.LENGTH, 0.9144, "yd", "yd", "yard", "yards")
        add(Kind.LENGTH, 1609.344, "mi", "mi", "mile", "miles")
        add(Kind.LENGTH, 1852.0, "nmi", "nmi", "nautical mile", "nautical miles")
        // Mass, base gram.
        add(Kind.MASS, 0.001, "mg", "mg", "milligram", "milligrams")
        add(Kind.MASS, 1.0, "g", "g", "gram", "grams")
        add(Kind.MASS, 1000.0, "kg", "kg", "kilo", "kilos", "kilogram", "kilograms")
        add(Kind.MASS, 1_000_000.0, "t", "tonne", "tonnes")
        add(Kind.MASS, 28.349523125, "oz", "oz", "ounce", "ounces")
        add(Kind.MASS, 453.59237, "lb", "lb", "lbs", "pound", "pounds")
        add(Kind.MASS, 6350.29318, "st", "st", "stone", "stones")
        // Volume, base millilitre.
        add(Kind.VOLUME, 1.0, "ml", "ml", "milliliter", "milliliters", "millilitre", "millilitres")
        add(Kind.VOLUME, 1000.0, "l", "l", "liter", "liters", "litre", "litres")
        add(Kind.VOLUME, 3785.411784, "gal", "gal", "gallon", "gallons")
        add(Kind.VOLUME, 946.352946, "qt", "qt", "quart", "quarts")
        add(Kind.VOLUME, 473.176473, "pt", "pt", "pint", "pints")
        add(Kind.VOLUME, 240.0, "cup", "cup", "cups")
        add(Kind.VOLUME, 29.5735295625, "fl oz", "floz", "fl oz", "fluid ounce", "fluid ounces")
        add(Kind.VOLUME, 14.78676478125, "tbsp", "tbsp", "tablespoon", "tablespoons")
        add(Kind.VOLUME, 4.92892159375, "tsp", "tsp", "teaspoon", "teaspoons")
        // Speed, base metre per second.
        add(Kind.SPEED, 1.0, "m/s", "m/s", "mps")
        add(Kind.SPEED, 1 / 3.6, "km/h", "km/h", "kmh", "kph")
        add(Kind.SPEED, 0.44704, "mph", "mph")
        add(Kind.SPEED, 0.514444, "kn", "kn", "knot", "knots")
        // Data, base byte (binary multiples, as phones show storage).
        add(Kind.DATA, 1.0, "B", "b", "byte", "bytes")
        add(Kind.DATA, 1024.0, "KB", "kb", "kilobyte", "kilobytes")
        add(Kind.DATA, 1024.0 * 1024, "MB", "mb", "megabyte", "megabytes")
        add(Kind.DATA, 1024.0 * 1024 * 1024, "GB", "gb", "gigabyte", "gigabytes")
        add(Kind.DATA, 1024.0 * 1024 * 1024 * 1024, "TB", "tb", "terabyte", "terabytes")
        // Time, base second.
        add(Kind.TIME, 1.0, "s", "s", "sec", "secs", "second", "seconds")
        add(Kind.TIME, 60.0, "min", "min", "mins", "minute", "minutes")
        add(Kind.TIME, 3600.0, "h", "h", "hr", "hrs", "hour", "hours")
        add(Kind.TIME, 86400.0, "d", "d", "day", "days")
        add(Kind.TIME, 604800.0, "wk", "wk", "week", "weeks")
        // Area, base square metre.
        add(Kind.AREA, 1.0, "m²", "m2", "sqm", "m²")
        add(Kind.AREA, 1_000_000.0, "km²", "km2", "sqkm", "km²")
        add(Kind.AREA, 0.09290304, "ft²", "ft2", "sqft", "ft²")
        add(Kind.AREA, 4046.8564224, "acre", "acre", "acres")
        add(Kind.AREA, 10_000.0, "ha", "ha", "hectare", "hectares")
        // Temperature: handled specially, factor unused.
        add(Kind.TEMPERATURE, 0.0, "°C", "c", "°c", "celsius", "centigrade")
        add(Kind.TEMPERATURE, 0.0, "°F", "f", "°f", "fahrenheit")
        add(Kind.TEMPERATURE, 0.0, "K", "k", "kelvin")
    }

    private val pattern = Regex("""^\s*(-?[\d.,]+)\s*([a-z°²/ ]+?)\s+(?:to|in|into|as|=)\s+([a-z°²/ ]+?)\s*$""", RegexOption.IGNORE_CASE)

    private val barePattern = Regex("""^\s*(-?[\d.,]+)\s*([a-z°²/ ]+?)\s*$""", RegexOption.IGNORE_CASE)

    /**
     * Where a bare "amount unit" goes. Only names of two or more letters (or a degree sign),
     * so "5 m" or "3 g" typed on the way to something else don't flash an answer.
     */
    private val counterpart: Map<String, String> = buildMap {
        fun pair(target: String, vararg names: String) = names.forEach { put(it, target) }
        pair("mi", "km", "kilometer", "kilometers", "kilometre", "kilometres")
        pair("km", "mi", "mile", "miles")
        pair("ft", "meter", "meters", "metre", "metres")
        pair("m", "ft", "foot", "feet", "yd", "yard", "yards")
        pair("in", "cm", "centimeter", "centimeters", "centimetre", "centimetres", "mm", "millimeter", "millimeters")
        pair("cm", "inch", "inches")
        pair("lb", "kg", "kilo", "kilos", "kilogram", "kilograms")
        pair("kg", "lb", "lbs", "pound", "pounds", "st", "stone", "stones")
        pair("oz", "gram", "grams")
        pair("g", "oz", "ounce", "ounces")
        pair("gal", "liter", "liters", "litre", "litres")
        pair("l", "gal", "gallon", "gallons", "qt", "quart", "quarts", "pt", "pint", "pints")
        pair("fl oz", "ml", "milliliter", "milliliters", "millilitre", "millilitres")
        pair("ml", "floz", "fl oz", "fluid ounce", "fluid ounces", "cup", "cups", "tbsp", "tsp")
        pair("mph", "km/h", "kmh", "kph")
        pair("km/h", "mph")
        pair("ft2", "m2", "sqm", "m²")
        pair("m2", "ft2", "sqft", "ft²")
        pair("acre", "ha", "hectare", "hectares")
        pair("ha", "acre", "acres")
        pair("f", "°c", "celsius")
        pair("c", "°f", "fahrenheit")
    }

    fun convert(query: String, locale: Locale = Locale.getDefault()): Result? {
        val lower = query.lowercase()
        val m = pattern.find(lower)
        if (m == null) {
            val bare = barePattern.find(lower) ?: return null
            val name = bare.groupValues[2].trim()
            val target = counterpart[name] ?: return null
            val amount = plainNumbers(bare.groupValues[1], locale).toDoubleOrNull() ?: return null
            return between(amount, units[name] ?: return null, units[target] ?: return null)
        }
        val amount = plainNumbers(m.groupValues[1], locale).toDoubleOrNull() ?: return null
        val from = units[m.groupValues[2].trim()] ?: return null
        val to = units[m.groupValues[3].trim()] ?: return null
        return between(amount, from, to)
    }

    private fun between(amount: Double, from: Unit, to: Unit): Result? {
        if (from.kind != to.kind || from === to) return null
        val value = if (from.kind == Kind.TEMPERATURE) temperature(amount, from.label, to.label) else amount * from.factor / to.factor
        // Hundreds of digits read as infinity, which can't be shown.
        if (!amount.isFinite() || !value.isFinite()) return null
        return Result(value, from.label, to.label, amount)
    }

    private fun temperature(v: Double, from: String, to: String): Double {
        val celsius = when (from) {
            "°F" -> (v - 32) * 5 / 9
            "K" -> v - 273.15
            else -> v
        }
        return when (to) {
            "°F" -> celsius * 9 / 5 + 32
            "K" -> celsius + 273.15
            else -> celsius
        }
    }
}
