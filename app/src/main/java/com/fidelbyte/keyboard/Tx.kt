package com.fidelbyte.keyboard

/** English / አማርኛ text for the dashboard. Tx.am = true shows Amharic. */
object Tx {
    var am = false

    fun t(k: String): String {
        val v = M[k] ?: return k
        return if (am) v.second else v.first
    }

    private val M: Map<String, Pair<String, String>> = mapOf(
        // navigation
        "nav_home" to Pair("Home", "መነሻ"),
        "nav_input" to Pair("Input", "ግቤት"),
        "nav_themes" to Pair("Themes", "ገጽታዎች"),
        "nav_settings" to Pair("Settings", "ቅንብሮች"),

        // home
        "hero_sub" to Pair("Your Amharic keyboard, ready to set up.", "የእርስዎ የአማርኛ ኪቦርድ፣ ለማዘጋጀት ዝግጁ ነው።"),
        "hero_ready" to Pair("Your Amharic keyboard is ready.", "የአማርኛ ኪቦርድዎ ዝግጁ ነው።"),
        "switch_kb" to Pair("Switch keyboard", "ኪቦርድ ቀይር"),
        "setup_title" to Pair("Set up in 2 steps", "በ2 ደረጃዎች ያዘጋጁ"),
        "step1" to Pair("Enable FidelByte", "ፊደልባይትን ያንቁ"),
        "step1_sub" to Pair("Turn it on in your keyboard list", "በኪቦርድ ዝርዝር ውስጥ ያብሩት"),
        "step2" to Pair("Choose FidelByte", "ፊደልባይትን ይምረጡ"),
        "step2_sub" to Pair("Make it your active keyboard", "ንቁ ኪቦርድዎ ያድርጉት"),
        "open" to Pair("Open", "ክፈት"),
        "ready" to Pair("Keyboard is enabled and ready.", "ኪቦርዱ ተነቅቷል፤ ዝግጁ ነው።"),
        "your_kb" to Pair("Your keyboard", "የእርስዎ ኪቦርድ"),
        "stat_theme" to Pair("Theme", "ገጽታ"),
        "stat_words" to Pair("Words learned", "የተማሩ ቃላት"),
        "stat_height" to Pair("Key height", "የቁልፍ ቁመት"),
        "test_title" to Pair("Try it live", "በቀጥታ ይሞክሩ"),
        "test_hint" to Pair("Tap here and start typing…", "እዚህ ይንኩና መተየብ ይጀምሩ…"),
        "clear" to Pair("Clear", "አጽዳ"),
        "go_premium" to Pair("Go Premium", "ፕሪሚየም ይሁኑ"),
        "go_premium_sub" to Pair("Unlock all themes and fonts", "ሁሉንም ገጽታዎችና የፊደል ዓይነቶች ይክፈቱ"),

        // input
        "input_title" to Pair("Input", "ግቤት"),
        "sec_feedback" to Pair("FEEDBACK", "ግብረ መልስ"),
        "sec_typing" to Pair("TYPING", "ትየባ"),
        "sec_layout" to Pair("GE'EZ LAYOUT", "የፊደል አቀማመጥ"),
        "sec_fonts" to Pair("FONTS", "የፊደል ዓይነቶች"),
        "vib" to Pair("Vibration", "ንዝረት"),
        "vib_sub" to Pair("Tactile pulse on each key", "በእያንዳንዱ ቁልፍ ላይ ንዝረት"),
        "sound" to Pair("Key sound", "የቁልፍ ድምጽ"),
        "sound_sub" to Pair("Click on every tap", "በእያንዳንዱ ንክኪ ድምጽ"),
        "caps" to Pair("Auto-capitalize (English)", "ራስ-ሰር ትልቅ ፊደል (እንግሊዝኛ)"),
        "caps_sub" to Pair("Start sentences with a capital", "ዓረፍተ ነገሮችን በትልቅ ፊደል ይጀምሩ"),
        "dsp" to Pair("Double-space period", "ሁለቴ ክፍተት = ነጥብ"),
        "dsp_sub" to Pair("Two spaces insert ። or .", "ሁለት ክፍተቶች ። ወይም . ያስገባሉ"),
        "key_height" to Pair("Key height", "የቁልፍ ቁመት"),
        "key_height_sub" to Pair("Taller keys are easier to tap", "ረጅም ቁልፎች ለመንካት ቀላል ናቸው"),
        "mode_sadis" to Pair("ሳድስ", "ሳድስ"),
        "mode_sadis_sub" to Pair("Keys show ል", "ቁልፎች ል ያሳያሉ"),
        "mode_base" to Pair("ሀለመ", "ሀለመ"),
        "mode_base_sub" to Pair("Keys show ለ", "ቁልፎች ለ ያሳያሉ"),
        "font_am" to Pair("Amharic font", "የአማርኛ ፊደል ዓይነት"),
        "font_en" to Pair("English font", "የእንግሊዝኛ ፊደል ዓይነት"),

        // themes
        "themes_title" to Pair("Themes", "ገጽታዎች"),
        "themes_sub" to Pair("Pick how your keyboard looks", "ኪቦርድዎ እንዴት እንዲታይ ይምረጡ"),

        // settings
        "settings_title" to Pair("Settings", "ቅንብሮች"),
        "sec_general" to Pair("GENERAL", "አጠቃላይ"),
        "sec_data" to Pair("DICTIONARY & DATA", "መዝገበ ቃላትና ውሂብ"),
        "sec_about" to Pair("ABOUT", "ስለ መተግበሪያው"),
        "lang" to Pair("App language", "የመተግበሪያ ቋንቋ"),
        "premium_row" to Pair("Premium", "ፕሪሚየም"),
        "premium_on" to Pair("Active — thank you!", "ንቁ ነው — እናመሰግናለን!"),
        "premium_off" to Pair("Unlock everything", "ሁሉንም ይክፈቱ"),
        "dict_clear" to Pair("Clear learned words", "የተማሩ ቃላትን አጽዳ"),
        "words_n" to Pair("%d words learned", "%d ቃላት ተምሯል"),
        "reset" to Pair("Reset keyboard settings", "የኪቦርድ ቅንብሮችን መልስ"),
        "reset_sub" to Pair("Back to defaults", "ወደ መጀመሪያው ሁኔታ"),
        "sure" to Pair("Are you sure?", "እርግጠኛ ነዎት?"),
        "yes" to Pair("Yes", "አዎ"),
        "cancel" to Pair("Cancel", "ይቅር"),
        "done" to Pair("Done", "ተጠናቋል"),
        "version" to Pair("Version", "ስሪት"),
        "share" to Pair("Share FidelByte", "ፊደልባይትን ያጋሩ"),
        "share_text" to Pair("FidelByte - Amharic & English keyboard", "ፊደልባይት - የአማርኛና የእንግሊዝኛ ኪቦርድ"),
        "reset_prem_test" to Pair("Reset premium (test build)", "ፕሪሚየምን አስወግድ (የሙከራ ስሪት)"),

        // premium
        "prem_title" to Pair("FidelByte Premium", "ፊደልባይት ፕሪሚየም"),
        "prem_sub" to Pair("Unlock everything and support Amharic typing", "ሁሉንም ይክፈቱ፤ የአማርኛ ትየባን ይደግፉ"),
        "b1" to Pair("All 20 keyboard themes", "ሁሉም 20 የኪቦርድ ገጽታዎች"),
        "b2" to Pair("All Amharic & English fonts", "ሁሉም የአማርኛና የእንግሊዝኛ ፊደል ዓይነቶች"),
        "b3" to Pair("New premium features first", "አዳዲስ የፕሪሚየም ባህሪያትን ቀድመው ያግኙ"),
        "b4" to Pair("Support the developer", "ገንቢውን ይደግፉ"),
        "plan_monthly" to Pair("Monthly", "ወርሃዊ"),
        "plan_yearly" to Pair("Yearly", "ዓመታዊ"),
        "plan_lifetime" to Pair("Lifetime", "የዕድሜ ልክ"),
        "per_month" to Pair("per month", "በወር"),
        "per_year" to Pair("per year", "በዓመት"),
        "one_time" to Pair("one-time payment", "አንድ ጊዜ ክፍያ"),
        "best" to Pair("BEST VALUE", "ምርጥ ዋጋ"),
        "cont" to Pair("Continue", "ቀጥል"),
        "restore" to Pair("Restore purchases", "ግዢዎችን መልስ"),
        "fine" to Pair("Subscriptions renew automatically until cancelled in Google Play.", "ምዝገባዎች በGoogle Play እስኪሰረዙ ድረስ በራስ-ሰር ይታደሳሉ።"),
        "you_prem" to Pair("You're Premium", "ፕሪሚየም ነዎት"),
        "thanks" to Pair("Thank you for supporting FidelByte!", "ፊደልባይትን ስለደገፉ እናመሰግናለን!"),
        "back" to Pair("Back", "ተመለስ"),
        "billing_soon" to Pair("Purchases aren't available in this version yet.", "በዚህ ስሪት ግዢ ገና አይገኝም።"),
        "unlocked_test" to Pair("Premium unlocked (test build)", "ፕሪሚየም ተከፍቷል (የሙከራ ስሪት)")
    )
}
