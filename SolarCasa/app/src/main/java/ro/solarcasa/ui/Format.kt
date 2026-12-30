package ro.solarcasa.ui

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

private val ro: Locale = Locale.forLanguageTag("ro-RO")

/** Romanian number formats: decimal comma, dot for thousands ("6.800", "4,8"). */
fun Double.fmt(digits: Int = 1): String = "%.${digits}f".format(ro, this)

fun Number.grouped(): String = NumberFormat.getIntegerInstance(ro).format(this.toLong())

/** A no-break space keeps the number and its unit on the same line ("1.045 kWh"). */
private const val NBSP = "\u00A0"

fun Double.kw(): String = "${fmt()}${NBSP}kW"

fun Number.kwh(): String = "${grouped()}${NBSP}kWh"

fun Number.lei(): String = "${grouped()}${NBSP}lei"

fun Number.eur(): String = "${grouped()}${NBSP}€"

/** "+64%" or "−12%", with a real minus sign. */
fun Int.signedPercent(): String = "${sign()}${abs(this)}%"

fun Int.signedLei(): String = sign() + abs(this).lei()

private fun Int.sign() = if (this > 0) "+" else if (this < 0) "−" else ""
