package com.rafyvitto.phoneplus.data

import android.content.Context
import android.telephony.PhoneNumberUtils
import android.telephony.TelephonyManager
import com.google.i18n.phonenumbers.PhoneNumberUtil
import com.google.i18n.phonenumbers.geocoding.PhoneNumberOfflineGeocoder
import java.util.Locale

/** Formatting, normalization and offline geocoding of phone numbers (libphonenumber). */
object PhoneNumbers {

    @Volatile
    private var cachedIso: String? = null

    fun countryIso(context: Context): String {
        cachedIso?.let { return it }
        val tm = context.getSystemService(TelephonyManager::class.java)
        val iso = listOfNotNull(tm?.networkCountryIso, tm?.simCountryIso, Locale.getDefault().country)
            .firstOrNull { it.isNotBlank() }
            ?.uppercase(Locale.ROOT)
            ?: "US"
        cachedIso = iso
        return iso
    }

    fun format(context: Context, number: String?): String {
        if (number.isNullOrBlank()) return ""
        return PhoneNumberUtils.formatNumber(number, countryIso(context)) ?: number
    }

    /** E.164 if possible, otherwise digits only; used as a grouping/lookup key. */
    fun normalize(context: Context, number: String?): String {
        if (number.isNullOrBlank()) return ""
        return PhoneNumberUtils.formatNumberToE164(number, countryIso(context))
            ?: PhoneNumberUtils.normalizeNumber(number)
    }

    fun same(a: String?, b: String?): Boolean {
        if (a.isNullOrBlank() || b.isNullOrBlank()) return false
        val na = PhoneNumberUtils.normalizeNumber(a)
        val nb = PhoneNumberUtils.normalizeNumber(b)
        if (na == nb) return true
        val tail = minOf(9, na.length, nb.length)
        return tail >= 7 && na.takeLast(tail) == nb.takeLast(tail)
    }

    /** Offline city / country description such as "Chandigarh, India". */
    fun geocode(context: Context, number: String?): String? {
        if (number.isNullOrBlank()) return null
        return runCatching {
            val util = PhoneNumberUtil.getInstance()
            val parsed = util.parse(number, countryIso(context))
            val locale = Locale.getDefault()
            val desc = PhoneNumberOfflineGeocoder.getInstance().getDescriptionForNumber(parsed, locale)
            val region = util.getRegionCodeForNumber(parsed)
            val country = region?.let { Locale.Builder().setRegion(it).build().getDisplayCountry(locale) }
            when {
                desc.isNullOrBlank() -> country
                country != null && !desc.equals(country, ignoreCase = true) && !desc.contains(country) -> "$desc, $country"
                else -> desc
            }
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    /** T9 key for a name: "John" -> "5646". */
    fun toT9(text: String): String = buildString {
        for (ch in text.lowercase(Locale.ROOT)) {
            append(
                when (ch) {
                    in 'a'..'c' -> '2'
                    in 'd'..'f' -> '3'
                    in 'g'..'i' -> '4'
                    in 'j'..'l' -> '5'
                    in 'm'..'o' -> '6'
                    in 'p'..'s' -> '7'
                    in 't'..'v' -> '8'
                    in 'w'..'z' -> '9'
                    in '0'..'9' -> ch
                    ' ' -> ' '
                    else -> continue
                },
            )
        }
    }

    fun digitsOnly(text: String): String = text.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
}
