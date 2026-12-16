package com.fidelbyte.keyboard

import android.content.Context
import android.content.SharedPreferences

class FidelPrefs(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("fidelbyte_prefs", Context.MODE_PRIVATE)

    var themeId: String
        get() = prefs.getString("theme_id", "oled_blue") ?: "oled_blue"
        set(value) = prefs.edit().putString("theme_id", value).apply()

    var fontId: String
        get() = prefs.getString("font_id", "noto_sans") ?: "noto_sans"
        set(value) = prefs.edit().putString("font_id", value).apply()

    // 5 = ሳድስ (6th order default), 0 = ሀለመ / ግዕዝ (1st order)
    var baseOrderMode: Int
        get() = prefs.getInt("base_order_mode", 5)
        set(value) = prefs.edit().putInt("base_order_mode", value).apply()

    // Haptics & Feedback
    var keySound: Boolean
        get() = prefs.getBoolean("key_sound", true)
        set(value) = prefs.edit().putBoolean("key_sound", value).apply()

    var vibration: Boolean
        get() = prefs.getBoolean("vibration", true)
        set(value) = prefs.edit().putBoolean("vibration", value).apply()

    var keyPreview: Boolean
        get() = prefs.getBoolean("key_preview", true)
        set(value) = prefs.edit().putBoolean("key_preview", value).apply()

    var keyBorders: Boolean
        get() = prefs.getBoolean("key_borders", true)
        set(value) = prefs.edit().putBoolean("key_borders", value).apply()

    // Smart Input & Action Key
    var autoCaps: Boolean
        get() = prefs.getBoolean("auto_caps", true)
        set(value) = prefs.edit().putBoolean("auto_caps", value).apply()

    var doubleSpacePeriod: Boolean
        get() = prefs.getBoolean("double_space_period", true)
        set(value) = prefs.edit().putBoolean("double_space_period", value).apply()

    var smartUrlGo: Boolean
        get() = prefs.getBoolean("smart_url_go", true)
        set(value) = prefs.edit().putBoolean("smart_url_go", value).apply()

    var guardSendKey: Boolean
        get() = prefs.getBoolean("guard_send_key", false)
        set(value) = prefs.edit().putBoolean("guard_send_key", value).apply()

    var recentEmojis: List<String>
        get() {
            val raw = prefs.getString("recent_emojis", "😀,😂,🥰,🙏,🔥,❤️,🇪🇹,☕,👍,🎉,✨,💯") ?: ""
            return raw.split(",").filter { it.isNotBlank() }
        }
        set(value) = prefs.edit().putString("recent_emojis", value.take(24).joinToString(",")).apply()

    fun addRecentEmoji(emoji: String) {
        val updated = listOf(emoji) + recentEmojis.filter { it != emoji }
        recentEmojis = updated
    }

    var learnedWords: Set<String>
        get() = prefs.getStringSet("learned_words", emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet("learned_words", value).apply()

    fun learnWord(word: String) {
        val clean = word.trim()
        if (clean.length >= 2) {
            learnedWords = learnedWords + clean
        }
    }

    fun clearLearnedDictionary() {
        prefs.edit().remove("learned_words").apply()
    }

    fun resetToFactoryDefaults() {
        prefs.edit().clear().apply()
    }
}
