package com.dlocker.app.data.model

enum class AppThemeId(val displayName: String, val isLight: Boolean) {
    CYBER_VAULT_BLUE("Cyber-Vault Blue", false),
    DAYLIGHT_EMERALD("Daylight Emerald", true),
    SUNSET_AMBER("Sunset Amber", false),
    NORDIC_FOREST("Nordic Forest", false)
}

enum class ThemeMode(val displayName: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("Auto System")
}

enum class StorageMode(val label: String) {
    SERVER_ONLY("Cloud Only"),
    OFFLINE_PINNED("Offline Available"),
    LOCAL_ONLY("Local-Only")
}

enum class SyncState(val label: String) {
    SYNCED("Up to date"),
    PENDING_UPLOAD("Pending Upload"),
    DOWNLOADING("Downloading"),
    CONFLICT("Sync Conflict"),
    LOCAL_ONLY("Local Only"),
    ERROR("Sync Error")
}

enum class DocumentStatusBadge(val label: String) {
    VALID("Valid"),
    VERIFIED("Verified"),
    PROVISIONAL("Provisional"),
    PENDING_RENEWAL("Pending Renewal"),
    EXPIRES_SOON("Expires Soon"),
    EXPIRED("Expired")
}

enum class AutoLockDuration(val label: String, val durationMs: Long) {
    IMMEDIATE("Immediate", 0L),
    ONE_MINUTE("1 min", 60_000L),
    FIVE_MINUTES("5 min", 300_000L)
}

enum class CompressionPreset(val label: String, val jpegQuality: Int, val maxWidthPx: Int) {
    ORIGINAL("Original", 95, 3000),
    BALANCED("Balanced", 80, 1800),
    COMPACT("Compact", 62, 1280)
}

enum class DocumentCategoryTemplate(
    val displayName: String,
    val defaultIcon: String,
    val defaultAccentHex: String,
    val expectedSlots: List<String>
) {
    BLANK("Blank Folder", "folder", "#00E5FF", emptyList()),
    VEHICLE(
        "Vehicle Vault",
        "directions_car",
        "#0EA5E9",
        listOf("RC Book", "Insurance Policy", "PUC Certificate", "Driving License", "Service Bill")
    ),
    PERSONAL_IDS(
        "Personal IDs",
        "badge",
        "#6366F1",
        listOf("Passport", "National ID / Aadhaar", "PAN / Tax ID", "Driving License", "Voter ID")
    ),
    FINANCE_TAX(
        "Finance & Tax",
        "account_balance",
        "#10B981",
        listOf("Bank Statement", "ITR / Tax Return", "Salary Slip", "Investment Proof")
    ),
    PROPERTY_HOME(
        "Property & Home",
        "home",
        "#F59E0B",
        listOf("Sale Deed / Lease", "Electricity Bill", "Property Tax", "Warranty Card")
    ),
    HEALTH_MEDICAL(
        "Health & Medical",
        "medical_services",
        "#EC4899",
        listOf("Health Insurance", "Lab Report", "Prescription", "Vaccination Card")
    )
}
