package com.fidelbyte.keyboard

/**
 * Light & dark modes + the Ethiopian collection.
 * Each theme: listOf(name, bgHex, keyBgHex, textHex, accentHex)  (same format as D.TH in FidelService.kt)
 */
object EthioThemes {
    val LIST: List<List<String>> = listOf(
        // Free light & dark modes
        listOf("Light Mode", "#FFFFFF", "#F1F3F4", "#202124", "#1A73E8"),
        listOf("Dark Mode", "#000000", "#1F1F1F", "#FFFFFF", "#8AB4F8"),
        // Ethiopian collection
        listOf("Axum Tsion", "#1A150F", "#2A2218", "#FFF1CC", "#D4A017"),
        listOf("Adwa Victory", "#0A2A14", "#124022", "#FFFBE0", "#FCDD09"),
        listOf("Fasiledes", "#E6DFD2", "#FAF6EE", "#2B2216", "#7A4A20"),
        listOf("Asseb Memories", "#231A14", "#34271E", "#F6E7D6", "#D08A55"),
        listOf("Tana Mystiques", "#D9E8EA", "#F4FAFB", "#0B2A30", "#0B6A74"),
        listOf("Lalibela Charms", "#2A130D", "#3E2017", "#FFE8DA", "#E8743B"),
        listOf("Gubba Surprises", "#1B0F2E", "#2C1A47", "#F8EBFF", "#F25CB2"),
        listOf("Jimma Beans", "#1B110B", "#2D1D12", "#F4E6D6", "#C9893B"),
        listOf("Addis Nights", "#080B1C", "#131A38", "#EAF0FF", "#FFC857"),
        listOf("Dire Shades", "#EEE2CF", "#FBF5EA", "#35261A", "#B5521A"),
        listOf("Harar Charms", "#F8EAF1", "#FFFFFF", "#3A0F2E", "#BE2459"),
        listOf("Bale Emerald", "#06201A", "#0C3429", "#DFFBEF", "#19D79B"),
        listOf("Karamara", "#1E2012", "#2E311B", "#F2F5D8", "#A8BD35"),
        listOf("Ertale Lava", "#150807", "#2B0F0A", "#FFEBE2", "#FF4D1A"),
        listOf("Sofumer Mysteries", "#120A20", "#20143A", "#EFE6FF", "#2DD4BF"),
        listOf("Hawassa Sunsets", "#2A0F1F", "#3F1A2E", "#FFE6D2", "#FF9F43"),
        listOf("Arba Minch Crystals", "#E0F2FA", "#FFFFFF", "#06293A", "#0A708A"),
        listOf("Adama", "#F5EFDA", "#FFFDF3", "#2A2410", "#8F6800"),
        listOf("Southern Golds", "#1B1305", "#2E2209", "#FFF2BF", "#FACC15"),
        listOf("Gambella", "#09191A", "#112E2F", "#E2F6F4", "#A3E635")
    )

    val MODES: Set<String> = setOf("Light Mode", "Dark Mode")

    val NAMES: Set<String> = LIST.map { it[0] }.toSet()

    /**
     * Classic themes that look the same as a newer one. They are hidden from the keyboard and the dashboard.
     * (Sky Cloud and Aqua Night stay because the keyboard uses them as its default light / dark look.)
     */
    val REMOVED: Set<String> = setOf(
        "Parchment", "Emerald Forest", "Axum Bronze", "Sunset Amber", "Obsidian Gold",
        "Carbon Steel", "Slate Minimal", "Midnight Teal", "Cyber Lime", "Glacier White"
    )
}
