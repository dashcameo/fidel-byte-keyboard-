package com.fidelbyte.keyboard

/** English / አማርኛ text for the dashboard. Tx.am = true shows Amharic. */
object Tx {
    /** "en", "am", "ti" or "om" */
    var lang = "en"
    val CODES = listOf("en", "am", "ti", "om")
    val NAMES = listOf("English", "አማርኛ", "ትግርኛ", "Afaan Oromoo")

    var am: Boolean
        get() = lang == "am"
        set(v) { lang = if (v) "am" else "en" }

    fun name(): String = NAMES[CODES.indexOf(lang).coerceAtLeast(0)]

    fun pick(en: String, am: String, ti: String, om: String): String = when (lang) {
        "am" -> am
        "ti" -> ti
        "om" -> om
        else -> en
    }

    fun t(k: String): String {
        val v = M[k] ?: return k
        return when (lang) {
            "am" -> v.second
            "ti" -> MORE[k]?.first ?: v.first
            "om" -> MORE[k]?.second ?: v.first
            else -> v.first
        }
    }

    // key|Tigrinya|Afaan Oromoo. A key that is missing shows in English.
    private val MORE: Map<String, Pair<String, String>> by lazy {
        TABLE.trim().lines().associate {
            val p = it.trim().split("|")
            p[0] to Pair(p[1], p[2])
        }
    }

    private const val TABLE = """
nav_home|መበገሲ|Jalqaba
nav_test|ፈተነ|Yaalii
nav_fonts|ፊደላት|Qubeewwan
nav_themes|መልክዕ|Bifa
nav_settings|ቅጥዕታት|Qindaa'ina
hero_sub|ናይ ትግርኛ ኪቦርድኩም ንምድላው ድሉው እዩ።|Kiiboordiin Afaan Oromoo keessan qophaa'uuf jira.
hero_ready|ናይ ትግርኛ ኪቦርድኩም ድሉው እዩ።|Kiiboordiin Afaan Oromoo keessan qophaa'eera.
switch_kb|ኪቦርድ ቀይር|Kiiboordii jijjiiri
setup_title|ብ2 ደረጃታት ኣዳልዉ|Tarkaanfii 2n qopheessi
step1|FidelByte ኣንቅሑ|FidelByte dandeessisi
step1_sub|ኣብ ዝርዝር ኪቦርድ ኣብርህዎ|Tarree kiiboordii keessatti bani
step2|FidelByte ምረጹ|FidelByte fili
step2_sub|ንጡፍ ኪቦርድኩም ግበርዎ|Kiiboordii hojjetu godhi
open|ክፈት|Bani
ready|ኪቦርድ ነቒሑን ድሉውን እዩ።|Kiiboordiin dandeessifamee qophaa'eera.
your_kb|ኪቦርድኩም|Kiiboordii keessan
stat_theme|መልክዕ|Bifa
stat_words|ዝተማህሩ ቃላት|Jechoota baratame
stat_height|ቁመት መፍትሕ|Olka'iinsa furtuu
test_hint|ኣብዚ ጠዊቕኩም ምጽሓፍ ጀምሩ…|Asitti tuquun barreessuu jalqabi…
test_title|ኪቦርድ ምፍታን|Kiiboordii yaali
test_sub|ኪቦርድኩም ንምፍታን ኣብዚ ጽሓፉ።|Kiiboordii kee yaaluuf asitti barreessi.
test_tip|ኪቦርድ ኣይመጸን? ኪቦርድ ቀይር ጠዊቕኩም FidelByte ምረጹ።|Kiiboordiin hin mul'anne? Kiiboordii jijjiiri tuqiitii FidelByte fili.
clear|ኣጽሪ|Haqi
sec_input|ምእታው|GALCHA
sec_feedback|ግብረ መልሲ|DEEBII
caps|ባዕሉ ዓቢ ፊደል (እንግሊዝኛ)|Qubee guddaa ofumaan (Ingiliffa)
caps_sub|ምሉእ ሓሳብ ብዓቢ ፊደል ጀምሩ|Hima qubee guddaadhaan jalqabi
dsp|ክልተ ግዜ ክፍተት = ነጥቢ|Iddoo lama = tuqaa
dsp_sub|ክልተ ክፍተታት ። ወይ . የእትዉ|Iddoon lama ። ykn . galcha
vib|መፍትሕ ክጥወቕ ንዝረት|Yeroo tuqamu hollachiisi
vib_sub|ኣብ ነፍሲ ወከፍ መፍትሕ ንዝረት|Furtuu hunda irratti hollannaa
sound|ድምጺ መፍትሕ|Sagalee furtuu
sound_sub|ኣብ ነፍሲ ወከፍ ጠውቕ ድምጺ|Tuqaatii hundatti sagalee
key_height|ቁመት መፍትሕ|Olka'iinsa furtuu
key_height_sub|ነዋሕቲ መፍትሕ ንምጥዋቕ ይቐሉ|Furtuun dheeraan tuquuf salphaa dha
themes_title|መልክዕ|Bifa
themes_sub|ኪቦርድኩም ከመይ ከም ዝመስል ምረጹ|Kiiboordiin kee akkam akka fakkaatu fili
sec_ethio|ናይ ኢትዮጵያ እኩብ|WALITTI QABAA ITOOPHIYAA
sec_classic|ክላሲክ|KILAASIKII
themes_n|%d መልክዓት|Bifa %d
settings_title|ቅጥዕታት|Qindaa'ina
fonts_title|ፊደላት|Qubeewwan
fonts_sub|ኪቦርድኩም ከመይ ከም ዝጽሕፍ ምረጹ|Kiiboordiin kee akkam akka barreessu fili
sec_font_am|ናይ ኣምሓርኛ ፊደል|QUBEE AMAARIFFAA
sec_font_en|ናይ እንግሊዝኛ ፊደል|QUBEE INGILIFFAA
current_theme|ሕጂ ዘሎ መልክዕ|Bifa ammaa
input_folder|ምእታው|Galcha
input_folder_sub|ምጽሓፍ፣ መፍትሕን ግብረ መልሲን|Barreessuu, furtuu fi deebii
sec_modes|ብርሃንን ጸልማትን|IFAA FI DUKKANA
quick|ቅልጡፍ ተግባራት|Gocha ariifataa
tile_test_sub|ብቐጥታ ፈትኑ|Kallattiin yaali
sec_general|ሓፈሻዊ|WALIIGALA
sec_data|መዝገበ ቃላትን ዳታን|GALMEE JECHOOTAA FI DEETAA
sec_about|ብዛዕባ|WAA'EE
lang|ቋንቋ መተግበሪ|Afaan appii
dict_clear|ዝተማህሩ ቃላት ኣመሓድር|Jechoota baratame bulchi
words_n|%d ቃላት ተማሂሩ|Jechoota %d barateera
reset|ቅጥዕታት ኪቦርድ መልስ|Qindaa'ina deebisi
reset_sub|ናብ መጀመርታ|Gara jalqabaatti
sure|ርግጸኛ ዲኹም?|Mirkaneeffatteettaa?
yes|እወ|Eeyyee
cancel|ሰርዝ|Dhiisi
done|ተወዲኡ|Xumurameera
rate|ኣብ Play Store ደረጃ ሃቡና|Play Store irratti nu madaali
rate_sub|ርእይቶኹም ኣካፍሉ|Yaada kee qoodi
about|ብዛዕባና|Waa'ee keenya
close|ዕጸው|Cufi
version|ስሪት|Gosa
share|FidelByte ኣካፍሉ|FidelByte qoodi
share_text|FidelByte - ኪቦርድ ኣምሓርኛን እንግሊዝኛን|FidelByte - kiiboordii Amaariffaa fi Ingiliffaa
back|ተመለስ|Deebi'i
"""

    private val M: Map<String, Pair<String, String>> = mapOf(
        // navigation
        "nav_home" to Pair("Home", "መነሻ"),
        "nav_test" to Pair("Test", "ሙከራ"),
        "nav_fonts" to Pair("Fonts", "ፊደላት"),
        "nav_themes" to Pair("Themes", "ገጽታዎች"),
        "nav_settings" to Pair("Settings", "ቅንብሮች"),

        // home
        "hero_sub" to Pair("Your English keyboard, ready to set up.", "የእርስዎ የአማርኛ ኪቦርድ፣ ለማዘጋጀት ዝግጁ ነው።"),
        "hero_ready" to Pair("Your English keyboard is ready.", "የአማርኛ ኪቦርድዎ ዝግጁ ነው።"),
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
        "test_hint" to Pair("Tap here and start typing…", "እዚህ ይንኩና መተየብ ይጀምሩ…"),
        "go_premium" to Pair("Go Premium", "ፕሪሚየም ይሁኑ"),
        "go_premium_sub" to Pair("Unlock all themes and fonts", "ሁሉንም ገጽታዎችና የፊደል ዓይነቶች ይክፈቱ"),

        // test
        "test_title" to Pair("Test keyboard", "ኪቦርድ ሙከራ"),
        "test_sub" to Pair("Type here to try your keyboard live.", "ኪቦርድዎን በቀጥታ ለመሞከር እዚህ ይተይቡ።"),
        "test_tip" to Pair("Keyboard not showing? Tap Switch keyboard and choose FidelByte.", "ኪቦርዱ አልመጣም? ኪቦርድ ቀይር የሚለውን ነክተው ፊደልባይትን ይምረጡ።"),
        "clear" to Pair("Clear", "አጽዳ"),

        // settings: input + feedback
        "sec_input" to Pair("INPUT", "ግቤት"),
        "sec_feedback" to Pair("FEEDBACK", "ግብረ መልስ"),
        "sec_layout" to Pair("GE'EZ LAYOUT", "የፊደል አቀማመጥ"),
        "sec_fonts" to Pair("FONTS", "የፊደል ዓይነቶች"),
        "vib" to Pair("Vibrate on key press", "ቁልፍ ሲነካ ንዝረት"),
        "vib_sub" to Pair("Tactile pulse on each key", "በእያንዳንዱ ቁልፍ ላይ ንዝረት"),
        "sound" to Pair("Key press sound", "ቁልፍ ሲነካ ድምጽ"),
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
        "sec_ethio" to Pair("ETHIOPIAN COLLECTION", "የኢትዮጵያ ስብስብ"),
        "sec_classic" to Pair("CLASSIC", "ክላሲክ"),
        "themes_n" to Pair("%d themes", "%d ገጽታዎች"),

        // settings
        "settings_title" to Pair("Settings", "ቅንብሮች"),
        "fonts_title" to Pair("Fonts", "ፊደላት"),
        "fonts_sub" to Pair("Choose how your keyboard writes", "ኪቦርድዎ እንዴት እንዲጽፍ ይምረጡ"),
        "sec_font_am" to Pair("AMHARIC FONT", "የአማርኛ ፊደል ዓይነት"),
        "sec_font_en" to Pair("ENGLISH FONT", "የእንግሊዝኛ ፊደል ዓይነት"),
        "sample_am" to Pair("ሰላም ኢትዮጵያ", "ሰላም ኢትዮጵያ"),
        "sample_en" to Pair("FidelByte 123", "FidelByte 123"),
        "current_theme" to Pair("Current theme", "አሁን ያለው ገጽታ"),
        "input_folder" to Pair("Input", "ግቤት"),
        "input_folder_sub" to Pair("Typing, keys and feedback", "ትየባ፣ ቁልፎችና ግብረ መልስ"),
        "voice" to Pair("Voice input", "የድምጽ ግቤት"),
        "voice_key" to Pair("Voice input key", "የድምጽ ግቤት ቁልፍ"),
        "soon" to Pair("Coming soon", "በቅርብ ይመጣል"),
        "layout_title" to Pair("Ge'ez layout", "የፊደል አቀማመጥ"),
        "sec_modes" to Pair("LIGHT & DARK", "ብርሃንና ጨለማ"),
        "quick" to Pair("Quick actions", "ፈጣን ተግባራት"),
        "tile_test_sub" to Pair("Try it live", "በቀጥታ ይሞክሩ"),
        "sec_general" to Pair("GENERAL", "አጠቃላይ"),
        "sec_data" to Pair("DICTIONARY & DATA", "መዝገበ ቃላትና ውሂብ"),
        "sec_about" to Pair("ABOUT", "ስለ መተግበሪያው"),
        "lang" to Pair("App language", "የመተግበሪያ ቋንቋ"),
        "premium_row" to Pair("Premium", "ፕሪሚየም"),
        "premium_on" to Pair("Active — thank you!", "ንቁ ነው — እናመሰግናለን!"),
        "premium_off" to Pair("Unlock everything", "ሁሉንም ይክፈቱ"),
        "dict_clear" to Pair("Manage learned words", "የተማሩ ቃላትን አስተዳድር"),
        "words_n" to Pair("%d words learned", "%d ቃላት ተምሯል"),
        "reset" to Pair("Reset keyboard settings", "የኪቦርድ ቅንብሮችን መልስ"),
        "reset_sub" to Pair("Back to defaults", "ወደ መጀመሪያው ሁኔታ"),
        "sure" to Pair("Are you sure?", "እርግጠኛ ነዎት?"),
        "yes" to Pair("Yes", "አዎ"),
        "cancel" to Pair("Cancel", "ይቅር"),
        "done" to Pair("Done", "ተጠናቋል"),
        "rate" to Pair("Rate us on Play Store", "በPlay Store ደረጃ ይስጡን"),
        "rate_sub" to Pair("Tell others what you think", "ሃሳብዎን ለሌሎች ያካፍሉ"),
        "privacy" to Pair("Privacy Policy", "የግላዊነት ፖሊሲ"),
        "privacy_text" to Pair("FidelByte does not collect or share what you type. Words the keyboard learns are stored only on your device, and you can clear them any time in Settings. The app does not use the internet.", "ፊደልባይት የሚተይቡትን አይሰበስብም ወይም አያጋራም። ኪቦርዱ የሚማራቸው ቃላት በስልክዎ ላይ ብቻ ይቀመጣሉ፤ በማንኛውም ጊዜ ከቅንብሮች ማጽዳት ይችላሉ። መተግበሪያው ኢንተርኔት አይጠቀምም።"),
        "about" to Pair("About us", "ስለ እኛ"),
        "about_sub" to Pair("About FidelByte", "ስለ ፊደልባይት"),
        "about_text" to Pair("FidelByte is a fast, beautiful Amharic and English keyboard, made with love for Ethiopian typists.", "ፊደልባይት ለኢትዮጵያውያን ተየብተኞች በፍቅር የተሠራ ፈጣንና ውብ የአማርኛና የእንግሊዝኛ ኪቦርድ ነው።"),
        "close" to Pair("Close", "ዝጋ"),
        "version" to Pair("Version", "ስሪት"),
        "share" to Pair("Share FidelByte", "ፊደልባይትን ያጋሩ"),
        "share_text" to Pair("FidelByte - Amharic & English keyboard", "ፊደልባይት - የአማርኛና የእንግሊዝኛ ኪቦርድ"),
        "reset_prem_test" to Pair("Reset premium (test build)", "ፕሪሚየምን አስወግድ (የሙከራ ስሪት)"),

        // premium
        "prem_title" to Pair("FidelByte Premium", "ፊደልባይት ፕሪሚየም"),
        "prem_sub" to Pair("Unlock everything and support Amharic typing", "ሁሉንም ይክፈቱ፤ የአማርኛ ትየባን ይደግፉ"),
        "b1" to Pair("All %d keyboard themes", "ሁሉም %d የኪቦርድ ገጽታዎች"),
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
