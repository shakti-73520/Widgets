package com.example.model

import android.graphics.Color as AndroidColor

enum class WidgetCategory(
    val id: String,
    val title: String,
    val shortTitle: String,
    val subtitle: String,
    val defaultWidthDp: Int,
    val defaultHeightDp: Int,
    val variants: List<VariantMeta>
) {
    CLOCK(
        id = "clock",
        title = "Chronograph Clock",
        shortTitle = "Clock",
        subtitle = "Live timepieces in sculpted digital, analog dial, and dual-horizon editions",
        defaultWidthDp = 330,
        defaultHeightDp = 208,
        variants = listOf(
            VariantMeta(0, "Grand Digital", "Sculpted numerals with daylight phase & date plaque"),
            VariantMeta(1, "Atelier Analog", "Precision watch dial with 60-tick chapter ring & hands"),
            VariantMeta(2, "Dual Horizon", "Local chronometer paired with UTC & day progress arc")
        )
    ),
    BATTERY(
        id = "battery",
        title = "Power Cell",
        shortTitle = "Battery",
        subtitle = "Full-container live charge fill across every theme with split-contrast numerals",
        defaultWidthDp = 330,
        defaultHeightDp = 208,
        variants = listOf(
            VariantMeta(0, "Full Container", "Whole inner container fills live with split-contrast percentage"),
            VariantMeta(1, "Fill & Telemetry", "Full-container fill paired with live thermal & voltage stats"),
            VariantMeta(2, "Liquid Capsule", "Full-container tint with sculpted 3D golden battery capsule")
        )
    ),
    CALENDAR(
        id = "calendar",
        title = "Editorial Calendar",
        shortTitle = "Calendar",
        subtitle = "Month grid, tactile desk flip-folio, and year-elapsed dot matrix",
        defaultWidthDp = 310,
        defaultHeightDp = 240,
        variants = listOf(
            VariantMeta(0, "Editorial Month", "Full crisp calendar grid with accented today seal"),
            VariantMeta(1, "Flip Folio", "Split desk-calendar leaf with bold numeral & week stamp"),
            VariantMeta(2, "Year Matrix", "365-day progress visual bar & seasonal milestone counter")
        )
    ),
    TELEMETRY(
        id = "telemetry",
        title = "Device Telemetry",
        shortTitle = "Telemetry",
        subtitle = "Real-time RAM, internal storage, and uptime instrument gauges",
        defaultWidthDp = 310,
        defaultHeightDp = 165,
        variants = listOf(
            VariantMeta(0, "Twin Dials", "Dual precision rotary meters for RAM & internal storage"),
            VariantMeta(1, "Command Bars", "Horizontal instrument tracks with GB breakdown & uptime"),
            VariantMeta(2, "Cockpit Matrix", "High-density quad readout for RAM, storage, battery & uptime")
        )
    ),
    MANTRA(
        id = "mantra",
        title = "Atelier Mantra",
        shortTitle = "Mantra",
        subtitle = "Curated design & focus philosophy plaques with tap-to-cycle refresh",
        defaultWidthDp = 310,
        defaultHeightDp = 155,
        variants = listOf(
            VariantMeta(0, "Typographic Plaque", "Ornamental serif quote with author line & cycle seal"),
            VariantMeta(1, "Focus Stamp", "Bold editorial manifesto card with daily sequence stamp"),
            VariantMeta(2, "Zen Card", "Balanced meditative composition with filigree divider")
        )
    ),
    COCKPIT(
        id = "cockpit",
        title = "Master Cockpit",
        shortTitle = "Cockpit",
        subtitle = "All-in-one sculpted dashboard uniting live time, date, battery, and storage",
        defaultWidthDp = 320,
        defaultHeightDp = 210,
        variants = listOf(
            VariantMeta(0, "Master Dashboard", "Flagship multi-zone plaque with time, cell & storage"),
            VariantMeta(1, "Command Strip", "Sleek horizontal telemetry bar for top-of-home placement"),
            VariantMeta(2, "Bento Quad", "Four precision modular tiles inside one unified bezel")
        )
    ),
    COUNTDOWN(
        id = "countdown",
        title = "Event Countdown",
        shortTitle = "Countdown",
        subtitle = "Compact, adjustable countdown (Months, Weeks, Days, Live & all combinations) in your active theme",
        defaultWidthDp = 210,
        defaultHeightDp = 136,
        variants = listOf(
            VariantMeta(0, "Atelier Seal", "Sculpted hero plaque with event seal pill, chosen unit format & target date"),
            VariantMeta(1, "Chrono Tiles", "Precision modular cards for each unit (Months, Weeks, Days, Hours, Live)"),
            VariantMeta(2, "Horizon Bar", "Your chosen countdown format paired with a sculpted progress track")
        )
    ),
    RECENT_APPS(
        id = "recent_apps",
        title = "Live Recent Apps",
        shortTitle = "Recent Apps",
        subtitle = "Live 3–8 recently used apps (filters Smart Launcher & keyboard) with Icon Pack & custom icon support",
        defaultWidthDp = 336,
        defaultHeightDp = 72,
        variants = listOf(
            VariantMeta(0, "Dock Strip", "Clean sculpted icon row without chakra on Royal Helm"),
            VariantMeta(1, "Soft Wells", "Icons nested in recessed tonal cushions inside your theme"),
            VariantMeta(2, "Compact Shelf", "Ultra-tight edge-to-edge dock for maximum icon size"),
            VariantMeta(3, "1×4 Vertical", "Vertical strip rail that stacks recent app icons cleanly top-to-bottom")
        )
    ),
    SCREEN_TIME(
        id = "screen_time",
        title = "Daily Screen Time",
        shortTitle = "Screen Time",
        subtitle = "Live today's screen time, focus goal dial & top apps breakdown (excludes launcher & keyboard)",
        defaultWidthDp = 320,
        defaultHeightDp = 186,
        variants = listOf(
            VariantMeta(0, "Focus Dial", "Live total screen time dial paired with top 3 apps today"),
            VariantMeta(1, "Top Apps Bars", "Ranked horizontal usage bars with exact minutes per app"),
            VariantMeta(2, "Compact Meter", "Clean today's total screen time vs daily focus limit")
        )
    ),
    HABIT_COUNTER(
        id = "habit_counter",
        title = "Habit Tally",
        shortTitle = "Habit Tally",
        subtitle = "Interactive home screen + / − daily counter with auto-midnight reset & streak badge",
        defaultWidthDp = 225,
        defaultHeightDp = 136,
        variants = listOf(
            VariantMeta(0, "Tally Plaque", "Sculpted − / + controls with bold live count & streak seal"),
            VariantMeta(1, "Progress Ring", "Circular goal gauge flanked by tactile − and + buttons"),
            VariantMeta(2, "Milestone Bar", "Horizontal target track with instant − / + tap triggers")
        )
    ),
    QUICK_NOTE(
        id = "quick_note",
        title = "Sticky Note",
        shortTitle = "Sticky Note",
        subtitle = "Pin formulas, revision checklists, or daily priorities in your active theme — add multiple notes",
        defaultWidthDp = 310,
        defaultHeightDp = 185,
        variants = listOf(
            VariantMeta(0, "Parchment Note", "Editorial lined note card with bold sculpted header"),
            VariantMeta(1, "Focus Checklist", "Clean bulleted priority lines with accented check markers"),
            VariantMeta(2, "Pinned Memo", "Centered highlight plaque for a key formula or reminder")
        )
    );

    companion object {
        fun fromId(id: String?): WidgetCategory =
            entries.firstOrNull { it.id == id } ?: CLOCK
    }
}

enum class ThemeFamily(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String,
    val supportsColorPalette: Boolean
) {
    ROYAL_HELM(
        id = "royal_helm_family",
        title = "Royal Helm",
        subtitle = "Signature 3D glossy cobalt bezel, golden ship-wheel crown, crimson rivets & stitched cream parchment.",
        badge = "SIGNATURE 3D",
        supportsColorPalette = false
    ),
    CLOUD_PLUSH(
        id = "cloud_plush_family",
        title = "Cloud Plush",
        subtitle = "3D puffy quilted marshmallow cushion bezel, stitched pastel piping & satin-gold corner stars.",
        badge = "3D FLUFFY PLUSH",
        supportsColorPalette = false
    ),
    RETRO_CARTRIDGE(
        id = "retro_cartridge_family",
        title = "Retro Cartridge",
        subtitle = "Tactile 16-bit handheld matte shell, stepped pixel bevels, glowing emerald LED & backlit olive LCD.",
        badge = "16-BIT HANDHELD",
        supportsColorPalette = false
    ),
    VEDIC_BRASS(
        id = "vedic_brass_family",
        title = "Vedic Brass",
        subtitle = "Hand-carved warm teak sandalwood frame, hammered antique temple brass brackets & palm-leaf parchment.",
        badge = "TEMPLE HERITAGE",
        supportsColorPalette = false
    ),
    KYOTO_MATCHA(
        id = "kyoto_matcha_family",
        title = "Kyoto Matcha",
        subtitle = "Kiln-speckled glazed stoneware ceramic, brushed bamboo side rails, washi face & vermilion Hanko seal.",
        badge = "WABI-SABI CERAMIC",
        supportsColorPalette = false
    ),
    TACTILE_MECHANICAL(
        id = "tactile_mechanical_family",
        title = "Tactile Titanium",
        subtitle = "CNC-machined brushed gunmetal aluminum, 4 hex socket bolts, knurled amber roller & smoked OLED glass.",
        badge = "CNC ANODIZED",
        supportsColorPalette = false
    ),
    LIQUID_GLASS(
        id = "liquid_glass_family",
        title = "Liquid Crystal",
        subtitle = "Thick 3D beveled refractive acrylic slab, luminous specular prism rim & frosted aurora depth.",
        badge = "3D REFRACTIVE",
        supportsColorPalette = false
    ),
    ATELIER_CLASSIC(
        id = "atelier_classic_family",
        title = "Atelier Classic",
        subtitle = "Machined metallic bezel & architectural enamel faceplates. Tap inside to switch between 6 color finishes.",
        badge = "6 COLOR FINISHES",
        supportsColorPalette = true
    );

    fun themes(): List<WidgetTheme> = when (this) {
        ROYAL_HELM -> listOf(WidgetTheme.ROYAL_HELM)
        CLOUD_PLUSH -> listOf(WidgetTheme.CLOUD_PLUSH)
        RETRO_CARTRIDGE -> listOf(WidgetTheme.RETRO_CARTRIDGE)
        VEDIC_BRASS -> listOf(WidgetTheme.VEDIC_BRASS)
        KYOTO_MATCHA -> listOf(WidgetTheme.KYOTO_MATCHA)
        TACTILE_MECHANICAL -> listOf(WidgetTheme.TACTILE_MECHANICAL)
        LIQUID_GLASS -> listOf(WidgetTheme.LIQUID_GLASS)
        ATELIER_CLASSIC -> listOf(
            WidgetTheme.HOROLOGIUM,
            WidgetTheme.OBSIDIAN_CHRONO,
            WidgetTheme.KYOTO_CERAMIC,
            WidgetTheme.SOLSTICE_GLASS,
            WidgetTheme.BAUHAUS_BRAUN,
            WidgetTheme.BOTANICA_COPPER
        )
    }

    fun defaultTheme(): WidgetTheme = themes().first()
}

enum class CustomStaticWidget(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String,
    val defaultWidthDp: Int,
    val defaultHeightDp: Int
) {
    BHAGAVAD_GITA_6_5(
        id = "bhagavad_gita_6_5",
        title = "Bhagavad Gita 6.5",
        subtitle = "Royal Helm static handcrafted Sanskrit plaque — cobalt & gold relief artwork on stitched parchment.",
        badge = "ROYAL HELM",
        defaultWidthDp = 265,
        defaultHeightDp = 210
    ),
    SHLOKA_CLOUD_PLUSH(
        id = "shloka_cloud_plush_6_6",
        title = "Gita 6.6 • Cloud Plush",
        subtitle = "Quilted 3D pastel marshmallow pillow plaque with stitched piping & gold stars — Master of the Mind.",
        badge = "CLOUD PLUSH",
        defaultWidthDp = 265,
        defaultHeightDp = 205
    ),
    SHLOKA_RETRO_CARTRIDGE(
        id = "shloka_retro_cartridge_2_47",
        title = "Gita 2.47 • Retro Cartridge",
        subtitle = "16-bit handheld console cartridge plaque with glowing power LED & olive LCD — Karmanye Vadhikaraste.",
        badge = "16-BIT RETRO",
        defaultWidthDp = 265,
        defaultHeightDp = 205
    ),
    SHLOKA_VEDIC_BRASS(
        id = "shloka_vedic_brass_4_39",
        title = "Gita 4.39 • Vedic Brass",
        subtitle = "Hand-carved teak sandalwood & hammered temple brass shrine plaque — Shraddhavan Labhate Jnanam.",
        badge = "VEDIC BRASS",
        defaultWidthDp = 265,
        defaultHeightDp = 205
    ),
    SHLOKA_KYOTO_MATCHA(
        id = "shloka_kyoto_matcha_2_48",
        title = "Gita 2.48 • Kyoto Matcha",
        subtitle = "Glazed kiln-speckled ceramic & brushed bamboo scroll with vermilion Hanko seal — Yogasthah Kuru Karmani.",
        badge = "KYOTO MATCHA",
        defaultWidthDp = 265,
        defaultHeightDp = 205
    ),
    SHLOKA_TACTILE_MECHANICAL(
        id = "shloka_tactile_titanium_6_26",
        title = "Gita 6.26 • Tactile Titanium",
        subtitle = "CNC-machined gunmetal aluminum nameplate with hex bolts & knurled amber rail — Steady Mind Focus.",
        badge = "CNC TITANIUM",
        defaultWidthDp = 265,
        defaultHeightDp = 205
    ),
    SHLOKA_LIQUID_GLASS(
        id = "shloka_liquid_crystal_2_50",
        title = "Gita 2.50 • Liquid Crystal",
        subtitle = "Thick 3D beveled refractive frosted-crystal slab with prism aurora rim — Yogah Karmasu Kaushalam.",
        badge = "LIQUID CRYSTAL",
        defaultWidthDp = 265,
        defaultHeightDp = 205
    );

    companion object {
        fun fromId(id: String?): CustomStaticWidget =
            entries.firstOrNull { it.id == id } ?: BHAGAVAD_GITA_6_5
    }
}

data class VariantMeta(
    val index: Int,
    val name: String,
    val description: String
)

enum class WidgetTheme(
    val id: String,
    val title: String,
    val tagline: String,
    val isDark: Boolean,
    val bezelStart: Int,
    val bezelMid: Int,
    val bezelEnd: Int,
    val faceStart: Int,
    val faceEnd: Int,
    val innerBorder: Int,
    val primaryInk: Int,
    val secondaryInk: Int,
    val accentPrimary: Int,
    val accentSecondary: Int,
    val ornamentTint: Int,
    val highlightRim: Int,
    val shadowTint: Int
) {
    ROYAL_HELM(
        id = "royal_helm",
        title = "Royal Helm",
        tagline = "Cobalt Bezel, Gold Helm & Cream Parchment",
        isDark = false,
        bezelStart = AndroidColor.parseColor("#358BE6"),
        bezelMid = AndroidColor.parseColor("#1B5CB2"),
        bezelEnd = AndroidColor.parseColor("#0D3675"),
        faceStart = AndroidColor.parseColor("#FCF3DC"),
        faceEnd = AndroidColor.parseColor("#F3E1B9"),
        innerBorder = AndroidColor.parseColor("#B68852"),
        primaryInk = AndroidColor.parseColor("#5A2D12"),
        secondaryInk = AndroidColor.parseColor("#4D260F"),
        accentPrimary = AndroidColor.parseColor("#D43B2C"),
        accentSecondary = AndroidColor.parseColor("#E3A62E"),
        ornamentTint = AndroidColor.parseColor("#D29B34"),
        highlightRim = AndroidColor.parseColor("#FFF5D6"),
        shadowTint = AndroidColor.parseColor("#5C2A1004")
    ),
    CLOUD_PLUSH(
        id = "cloud_plush",
        title = "Cloud Plush",
        tagline = "Quilted Marshmallow Pillow & Satin Gold Stars",
        isDark = false,
        bezelStart = AndroidColor.parseColor("#FFF8FC"),
        bezelMid = AndroidColor.parseColor("#E7D5F6"),
        bezelEnd = AndroidColor.parseColor("#C7AEDF"),
        faceStart = AndroidColor.parseColor("#FFFDF7"),
        faceEnd = AndroidColor.parseColor("#FBEFF6"),
        innerBorder = AndroidColor.parseColor("#D3B1E4"),
        primaryInk = AndroidColor.parseColor("#492B59"),
        secondaryInk = AndroidColor.parseColor("#7D5D8F"),
        accentPrimary = AndroidColor.parseColor("#E86E9A"),
        accentSecondary = AndroidColor.parseColor("#E7A632"),
        ornamentTint = AndroidColor.parseColor("#DFA137"),
        highlightRim = AndroidColor.parseColor("#FFFFFFFF"),
        shadowTint = AndroidColor.parseColor("#4A5C3B75")
    ),
    RETRO_CARTRIDGE(
        id = "retro_cartridge",
        title = "Retro Cartridge",
        tagline = "Matte Handheld Plastic & Backlit Olive LCD",
        isDark = false,
        bezelStart = AndroidColor.parseColor("#CFC9B6"),
        bezelMid = AndroidColor.parseColor("#ABA490"),
        bezelEnd = AndroidColor.parseColor("#777161"),
        faceStart = AndroidColor.parseColor("#DCE6B2"),
        faceEnd = AndroidColor.parseColor("#C4D48E"),
        innerBorder = AndroidColor.parseColor("#566644"),
        primaryInk = AndroidColor.parseColor("#182B19"),
        secondaryInk = AndroidColor.parseColor("#3E5835"),
        accentPrimary = AndroidColor.parseColor("#D93832"),
        accentSecondary = AndroidColor.parseColor("#2A9E56"),
        ornamentTint = AndroidColor.parseColor("#4A633C"),
        highlightRim = AndroidColor.parseColor("#FFF5F0DF"),
        shadowTint = AndroidColor.parseColor("#6628251C")
    ),
    VEDIC_BRASS(
        id = "vedic_brass",
        title = "Vedic Brass",
        tagline = "Carved Teak Sandalwood & Hammered Temple Brass",
        isDark = false,
        bezelStart = AndroidColor.parseColor("#754423"),
        bezelMid = AndroidColor.parseColor("#502B13"),
        bezelEnd = AndroidColor.parseColor("#2E1608"),
        faceStart = AndroidColor.parseColor("#FCF3DD"),
        faceEnd = AndroidColor.parseColor("#EEDAB4"),
        innerBorder = AndroidColor.parseColor("#C29239"),
        primaryInk = AndroidColor.parseColor("#3A1A09"),
        secondaryInk = AndroidColor.parseColor("#7A4D22"),
        accentPrimary = AndroidColor.parseColor("#C6351C"),
        accentSecondary = AndroidColor.parseColor("#D89926"),
        ornamentTint = AndroidColor.parseColor("#C9922F"),
        highlightRim = AndroidColor.parseColor("#FFEAC478"),
        shadowTint = AndroidColor.parseColor("#70220D03")
    ),
    KYOTO_MATCHA(
        id = "kyoto_matcha",
        title = "Kyoto Matcha",
        tagline = "Speckled Stoneware Ceramic, Bamboo & Hanko Seal",
        isDark = false,
        bezelStart = AndroidColor.parseColor("#F1EBDD"),
        bezelMid = AndroidColor.parseColor("#DDD3BE"),
        bezelEnd = AndroidColor.parseColor("#BCAE94"),
        faceStart = AndroidColor.parseColor("#F3F6EA"),
        faceEnd = AndroidColor.parseColor("#E0E8D1"),
        innerBorder = AndroidColor.parseColor("#9BA889"),
        primaryInk = AndroidColor.parseColor("#1E2D23"),
        secondaryInk = AndroidColor.parseColor("#506856"),
        accentPrimary = AndroidColor.parseColor("#C93A27"),
        accentSecondary = AndroidColor.parseColor("#588146"),
        ornamentTint = AndroidColor.parseColor("#7A9367"),
        highlightRim = AndroidColor.parseColor("#FFFFFCF5"),
        shadowTint = AndroidColor.parseColor("#4D2B2418")
    ),
    TACTILE_MECHANICAL(
        id = "tactile_mechanical",
        title = "Tactile Titanium",
        tagline = "CNC Gunmetal Aluminum, Hex Bolts & Knurled Amber",
        isDark = true,
        bezelStart = AndroidColor.parseColor("#636B77"),
        bezelMid = AndroidColor.parseColor("#363D47"),
        bezelEnd = AndroidColor.parseColor("#1B1F26"),
        faceStart = AndroidColor.parseColor("#161B22"),
        faceEnd = AndroidColor.parseColor("#0B0E13"),
        innerBorder = AndroidColor.parseColor("#47505E"),
        primaryInk = AndroidColor.parseColor("#F3F6FA"),
        secondaryInk = AndroidColor.parseColor("#8D99AA"),
        accentPrimary = AndroidColor.parseColor("#FF8C1A"),
        accentSecondary = AndroidColor.parseColor("#35D488"),
        ornamentTint = AndroidColor.parseColor("#D4943A"),
        highlightRim = AndroidColor.parseColor("#AAAEBACC"),
        shadowTint = AndroidColor.parseColor("#AA000000")
    ),
    LIQUID_GLASS(
        id = "liquid_glass",
        title = "Liquid Crystal",
        tagline = "Beveled Refractive Glass & Prism Aurora Rim",
        isDark = true,
        bezelStart = AndroidColor.parseColor("#82EEFF"),
        bezelMid = AndroidColor.parseColor("#838AFF"),
        bezelEnd = AndroidColor.parseColor("#FF8FD0"),
        faceStart = AndroidColor.parseColor("#1A2347"),
        faceEnd = AndroidColor.parseColor("#0E1532"),
        innerBorder = AndroidColor.parseColor("#88C4F6FF"),
        primaryInk = AndroidColor.parseColor("#F7FBFF"),
        secondaryInk = AndroidColor.parseColor("#AAC5EB"),
        accentPrimary = AndroidColor.parseColor("#5CEBFF"),
        accentSecondary = AndroidColor.parseColor("#FF80C4"),
        ornamentTint = AndroidColor.parseColor("#B5E8FF"),
        highlightRim = AndroidColor.parseColor("#EEFFFFFF"),
        shadowTint = AndroidColor.parseColor("#8805091B")
    ),
    HOROLOGIUM(
        id = "horologium",
        title = "Horologium",
        tagline = "Swiss Brass & Ivory Enamel",
        isDark = false,
        bezelStart = AndroidColor.parseColor("#E6C88B"),
        bezelMid = AndroidColor.parseColor("#B68B44"),
        bezelEnd = AndroidColor.parseColor("#7C5A23"),
        faceStart = AndroidColor.parseColor("#FBF6EA"),
        faceEnd = AndroidColor.parseColor("#EFE3C8"),
        innerBorder = AndroidColor.parseColor("#C7A35D"),
        primaryInk = AndroidColor.parseColor("#251B10"),
        secondaryInk = AndroidColor.parseColor("#6C583D"),
        accentPrimary = AndroidColor.parseColor("#1D4B7A"),
        accentSecondary = AndroidColor.parseColor("#C59338"),
        ornamentTint = AndroidColor.parseColor("#D4AC5D"),
        highlightRim = AndroidColor.parseColor("#FFF6DE"),
        shadowTint = AndroidColor.parseColor("#55241404")
    ),
    OBSIDIAN_CHRONO(
        id = "obsidian",
        title = "Obsidian Chrono",
        tagline = "Machined Titanium & Ember",
        isDark = true,
        bezelStart = AndroidColor.parseColor("#474E5A"),
        bezelMid = AndroidColor.parseColor("#23272F"),
        bezelEnd = AndroidColor.parseColor("#111318"),
        faceStart = AndroidColor.parseColor("#171A20"),
        faceEnd = AndroidColor.parseColor("#0D0F13"),
        innerBorder = AndroidColor.parseColor("#353C47"),
        primaryInk = AndroidColor.parseColor("#F4F6FA"),
        secondaryInk = AndroidColor.parseColor("#8D97A8"),
        accentPrimary = AndroidColor.parseColor("#FF6B2B"),
        accentSecondary = AndroidColor.parseColor("#FFB347"),
        ornamentTint = AndroidColor.parseColor("#6B7484"),
        highlightRim = AndroidColor.parseColor("#66A5B4CC"),
        shadowTint = AndroidColor.parseColor("#99000000")
    ),
    KYOTO_CERAMIC(
        id = "kyoto",
        title = "Kyoto Ceramic",
        tagline = "Washi Stone & Indigo Lacquer",
        isDark = false,
        bezelStart = AndroidColor.parseColor("#293C5B"),
        bezelMid = AndroidColor.parseColor("#1B2840"),
        bezelEnd = AndroidColor.parseColor("#111A2B"),
        faceStart = AndroidColor.parseColor("#F5F2E8"),
        faceEnd = AndroidColor.parseColor("#E8E2D0"),
        innerBorder = AndroidColor.parseColor("#C8A85A"),
        primaryInk = AndroidColor.parseColor("#1A2334"),
        secondaryInk = AndroidColor.parseColor("#5A6578"),
        accentPrimary = AndroidColor.parseColor("#C83E2B"),
        accentSecondary = AndroidColor.parseColor("#C7A24B"),
        ornamentTint = AndroidColor.parseColor("#D3AF59"),
        highlightRim = AndroidColor.parseColor("#6692B2E5"),
        shadowTint = AndroidColor.parseColor("#55101829")
    ),
    SOLSTICE_GLASS(
        id = "solstice",
        title = "Solstice Prism",
        tagline = "Frosted Sapphire & Aurora",
        isDark = true,
        bezelStart = AndroidColor.parseColor("#64E4F8"),
        bezelMid = AndroidColor.parseColor("#6C7CFF"),
        bezelEnd = AndroidColor.parseColor("#F36B9C"),
        faceStart = AndroidColor.parseColor("#1C223D"),
        faceEnd = AndroidColor.parseColor("#10152B"),
        innerBorder = AndroidColor.parseColor("#55AEEBFF"),
        primaryInk = AndroidColor.parseColor("#F4F9FF"),
        secondaryInk = AndroidColor.parseColor("#9FB5D6"),
        accentPrimary = AndroidColor.parseColor("#4CE5FF"),
        accentSecondary = AndroidColor.parseColor("#FF79A8"),
        ornamentTint = AndroidColor.parseColor("#88D4F8FF"),
        highlightRim = AndroidColor.parseColor("#B0FFFFFF"),
        shadowTint = AndroidColor.parseColor("#77060918")
    ),
    BAUHAUS_BRAUN(
        id = "bauhaus",
        title = "Bauhaus Atelier",
        tagline = "Industrial Matte & Signal Orange",
        isDark = false,
        bezelStart = AndroidColor.parseColor("#DFDDD6"),
        bezelMid = AndroidColor.parseColor("#C7C4BA"),
        bezelEnd = AndroidColor.parseColor("#A5A195"),
        faceStart = AndroidColor.parseColor("#F5F3EE"),
        faceEnd = AndroidColor.parseColor("#E9E6DE"),
        innerBorder = AndroidColor.parseColor("#2B2B29"),
        primaryInk = AndroidColor.parseColor("#161614"),
        secondaryInk = AndroidColor.parseColor("#5E5D57"),
        accentPrimary = AndroidColor.parseColor("#EA4A1F"),
        accentSecondary = AndroidColor.parseColor("#E4B61A"),
        ornamentTint = AndroidColor.parseColor("#474642"),
        highlightRim = AndroidColor.parseColor("#EEFFFFFF"),
        shadowTint = AndroidColor.parseColor("#44141412")
    ),
    BOTANICA_COPPER(
        id = "botanica",
        title = "Botanica Copper",
        tagline = "Forest Enamel & Hammered Copper",
        isDark = true,
        bezelStart = AndroidColor.parseColor("#E29A70"),
        bezelMid = AndroidColor.parseColor("#A8603C"),
        bezelEnd = AndroidColor.parseColor("#69371E"),
        faceStart = AndroidColor.parseColor("#14332A"),
        faceEnd = AndroidColor.parseColor("#0B201A"),
        innerBorder = AndroidColor.parseColor("#D19568"),
        primaryInk = AndroidColor.parseColor("#F9EBD0"),
        secondaryInk = AndroidColor.parseColor("#9FC0B1"),
        accentPrimary = AndroidColor.parseColor("#E7B454"),
        accentSecondary = AndroidColor.parseColor("#4FD395"),
        ornamentTint = AndroidColor.parseColor("#E0A576"),
        highlightRim = AndroidColor.parseColor("#AAEED0B5"),
        shadowTint = AndroidColor.parseColor("#8804110D")
    );

    val family: ThemeFamily
        get() = when (this) {
            ROYAL_HELM -> ThemeFamily.ROYAL_HELM
            CLOUD_PLUSH -> ThemeFamily.CLOUD_PLUSH
            RETRO_CARTRIDGE -> ThemeFamily.RETRO_CARTRIDGE
            VEDIC_BRASS -> ThemeFamily.VEDIC_BRASS
            KYOTO_MATCHA -> ThemeFamily.KYOTO_MATCHA
            TACTILE_MECHANICAL -> ThemeFamily.TACTILE_MECHANICAL
            LIQUID_GLASS -> ThemeFamily.LIQUID_GLASS
            HOROLOGIUM, OBSIDIAN_CHRONO, KYOTO_CERAMIC,
            SOLSTICE_GLASS, BAUHAUS_BRAUN, BOTANICA_COPPER -> ThemeFamily.ATELIER_CLASSIC
        }

    companion object {
        fun fromId(id: String?): WidgetTheme =
            entries.firstOrNull { it.id == id } ?: ROYAL_HELM
    }
}

enum class WidgetSizeClass(val label: String) {
    MICRO_1X1("1×1 Micro"),
    PILL_2X1("2×1 Pill"),
    SQUARE_2X2("2×2 Tile"),
    WIDE_4X2("4×2 Banner"),
    STUDIO_4X3("4×3 Studio")
}

data class SizePreset(
    val label: String,
    val cellsLabel: String,
    val widthDp: Int,
    val heightDp: Int
)

val WIDGET_SIZE_PRESETS = listOf(
    SizePreset("Micro", "1×1", 104, 104),
    SizePreset("Vertical Rail", "1×4", 72, 268),
    SizePreset("Compact Pill", "2×1", 220, 108),
    SizePreset("Square Tile", "2×2", 190, 190),
    SizePreset("Icon Dock", "4×1", 336, 72),
    SizePreset("Wide Plaque", "4×2", 330, 208),
    SizePreset("Studio Tall", "4×3", 330, 265)
)

enum class CountdownFormat(
    val id: String,
    val label: String,
    val shortLabel: String,
    val description: String,
    val isSingleUnit: Boolean,
    val ticksEverySecond: Boolean = false
) {
    // Separate / Single-Unit Formats
    DAYS(
        id = "days",
        label = "Days",
        shortLabel = "Days",
        description = "Total remaining days only",
        isSingleUnit = true
    ),
    WEEKS(
        id = "weeks",
        label = "Weeks",
        shortLabel = "Weeks",
        description = "Total remaining weeks only",
        isSingleUnit = true
    ),
    MONTHS(
        id = "months",
        label = "Months",
        shortLabel = "Months",
        description = "Exact calendar months remaining",
        isSingleUnit = true
    ),
    HOURS(
        id = "hours",
        label = "Hours",
        shortLabel = "Hours",
        description = "Total remaining hours only",
        isSingleUnit = true
    ),

    // Combined Multi-Unit Formats
    MONTHS_WEEKS_DAYS(
        id = "m_w_d",
        label = "Mo • Wk • Day",
        shortLabel = "M • W • D",
        description = "Exact calendar months, weeks & days",
        isSingleUnit = false
    ),
    MONTHS_DAYS(
        id = "m_d",
        label = "Mo • Day",
        shortLabel = "M • D",
        description = "Exact calendar months & remaining days",
        isSingleUnit = false
    ),
    WEEKS_DAYS(
        id = "w_d",
        label = "Wk • Day",
        shortLabel = "W • D",
        description = "Total weeks & remaining days",
        isSingleUnit = false
    ),
    MONTHS_WEEKS_DAYS_HOURS(
        id = "m_w_d_h",
        label = "Mo • Wk • Day • Hr",
        shortLabel = "M•W•D•H",
        description = "Months, weeks, days & hours",
        isSingleUnit = false
    ),
    WEEKS_DAYS_HOURS_MINS(
        id = "w_d_h_m",
        label = "Wk • Day • Hr • Min",
        shortLabel = "W•D•H•M",
        description = "Weeks, days, hours & minutes",
        isSingleUnit = false
    ),
    DAYS_HOURS_MINS_SECS(
        id = "d_h_m_s",
        label = "Live D:H:M:S",
        shortLabel = "D:H:M:S",
        description = "Live ticking days, hours, mins & secs",
        isSingleUnit = false,
        ticksEverySecond = true
    );

    companion object {
        fun singleUnitFormats(): List<CountdownFormat> = entries.filter { it.isSingleUnit }
        fun combinedFormats(): List<CountdownFormat> = entries.filterNot { it.isSingleUnit }
        fun fromId(id: String?): CountdownFormat =
            entries.firstOrNull { it.id == id } ?: DAYS
    }
}

data class RecentAppEntry(
    val packageName: String,
    val appLabel: String,
    val lastUsedMs: Long
)

data class AppUsageEntry(
    val packageName: String,
    val appLabel: String,
    val minutesToday: Int,
    val shareFraction: Float
)

data class WidgetConfig(
    val theme: WidgetTheme = WidgetTheme.ROYAL_HELM,
    val variantIndex: Int = 0,
    val use24Hour: Boolean = false,
    val showSeconds: Boolean = false,
    val showDetailRow: Boolean = true,
    val cornerRadiusFactor: Float = 0.65f,
    val surfaceOpacity: Float = 1.0f,
    val quoteIndex: Int = 0,
    val countdownTitle: String = "NEET",
    val countdownTargetDate: String = "2027-05-02",
    val countdownFormat: CountdownFormat = CountdownFormat.DAYS,
    val recentAppCount: Int = 5,
    val showAppLabels: Boolean = false,
    val screenTimeGoalMins: Int = 240,
    val habitTitle: String = "Study Sessions",
    val habitCount: Int = 0,
    val habitTarget: Int = 8,
    val habitStreak: Int = 0,
    val habitLastDateIso: String = "",
    val noteTitle: String = "Daily Focus",
    val noteBody: String = "Revise Physics formulas\nSolve 45 Biology MCQs\nReview Organic reactions"
)

data class LiveDeviceSnapshot(
    val timeMillis: Long,
    val hour12: Int,
    val hour24: Int,
    val minute: Int,
    val second: Int,
    val amPm: String,
    val utcTimeFormatted: String,
    val dayOfWeekShort: String,
    val dayOfWeekFull: String,
    val monthShort: String,
    val monthFull: String,
    val dayOfMonth: Int,
    val year: Int,
    val dayOfYear: Int,
    val totalDaysInYear: Int,
    val weekOfYear: Int,
    val firstDayOfMonthOffset: Int,
    val daysInMonth: Int,
    val dayProgress: Float,
    val batteryLevel: Int,
    val isCharging: Boolean,
    val batteryTempC: Float,
    val batteryVoltageMv: Int,
    val batteryHealthLabel: String,
    val ramUsedGb: Float,
    val ramTotalGb: Float,
    val ramPercent: Int,
    val storageUsedGb: Float,
    val storageTotalGb: Float,
    val storageFreeGb: Float,
    val storagePercent: Int,
    val uptimeFormatted: String,
    val quoteText: String,
    val quoteAuthor: String,
    val hasUsagePermission: Boolean = false,
    val recentApps: List<RecentAppEntry> = emptyList(),
    val screenTimeTotalMins: Int = 0,
    val topUsageApps: List<AppUsageEntry> = emptyList()
)

fun classifyWidgetSize(widthDp: Int, heightDp: Int): WidgetSizeClass {
    val ratio = widthDp.toFloat() / heightDp.coerceAtLeast(1).toFloat()
    return when {
        widthDp < 145 && heightDp < 145 -> WidgetSizeClass.MICRO_1X1
        heightDp < 126 && ratio >= 1.45f -> WidgetSizeClass.PILL_2X1
        heightDp >= 215 && widthDp >= 220 -> WidgetSizeClass.STUDIO_4X3
        ratio >= 1.38f -> WidgetSizeClass.WIDE_4X2
        else -> WidgetSizeClass.SQUARE_2X2
    }
}
