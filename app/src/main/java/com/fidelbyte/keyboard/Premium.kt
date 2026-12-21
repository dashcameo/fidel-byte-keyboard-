package com.fidelbyte.keyboard

import android.app.Activity
import android.content.Context
import android.content.pm.ApplicationInfo
import android.widget.Toast

/**
 * Premium status + (future) Google Play Billing hook.
 *
 * Right now there is NO real billing: a debug build unlocks premium locally so you can test
 * every screen; a release build says "not available yet". When Play Billing is added, only
 * purchase() and restore() below need to change.
 */
object Premium {
    const val MONTHLY = "monthly"
    const val YEARLY = "yearly"
    const val LIFETIME = "lifetime"

    // PLACEHOLDER display prices. Real, localized prices will come from Google Play later.
    val PRICES: Map<String, String> = mapOf(
        MONTHLY to "\$1.99",
        YEARLY to "\$14.99",
        LIFETIME to "\$29.99"
    )

    // Everything not listed here needs Premium.
    val FREE_THEMES = setOf(
        "Sky Cloud", "Aqua Night", "Parchment", "Mint Breeze", "Glacier White", "Slate Minimal",
        "Addis Nights", "Jimma Beans", "Adama"
    )
    val FREE_FONTS = setOf("am_system", "am_noto_sans", "en_inter", "en_system", "en_roboto")

    private fun prefs(c: Context) = c.getSharedPreferences("app", Context.MODE_PRIVATE)

    fun isPremium(c: Context): Boolean = prefs(c).getBoolean("premium", false)

    fun setPremium(c: Context, v: Boolean) {
        prefs(c).edit().putBoolean("premium", v).apply()
    }

    fun isDebuggable(c: Context): Boolean =
        (c.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    fun purchase(a: Activity, plan: String, onDone: () -> Unit) {
        if (isDebuggable(a)) {
            setPremium(a, true)
            Toast.makeText(a, Tx.t("unlocked_test"), Toast.LENGTH_SHORT).show()
            onDone()
        } else {
            Toast.makeText(a, Tx.t("billing_soon"), Toast.LENGTH_LONG).show()
        }
    }

    fun restore(a: Activity, onDone: () -> Unit) {
        if (isPremium(a)) onDone()
        else Toast.makeText(a, Tx.t("billing_soon"), Toast.LENGTH_LONG).show()
    }
}

object AppLinks {
    /** Put your hosted privacy-policy page here (Play Console needs one). Empty = show the in-app summary. */
    const val PRIVACY_URL = ""
}
