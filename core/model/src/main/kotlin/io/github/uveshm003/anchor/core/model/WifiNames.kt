package io.github.uveshm003.anchor.core.model

/** Normalises what Android reports for the connected Wi-Fi network (`WifiInfo`). */
object WifiNames {
    /** `"Home"` (quoted) becomes `Home`; null for an unknown, hidden or redacted SSID. */
    fun ssid(raw: String?): String? = raw?.removeSurrounding("\"")?.takeIf { it.isNotBlank() && it != UNKNOWN_SSID }

    /** Lower-case BSSID; null when redacted (`02:00:00:00:00:00`) or not a MAC address. */
    fun bssid(raw: String?): String? = raw?.lowercase()?.takeIf { MAC.matches(it) && it != REDACTED_BSSID }

    /** `WifiManager.UNKNOWN_SSID`. */
    private const val UNKNOWN_SSID = "<unknown ssid>"
    private const val REDACTED_BSSID = "02:00:00:00:00:00"
    private val MAC = Regex("^([0-9a-f]{2}:){5}[0-9a-f]{2}$")
}
