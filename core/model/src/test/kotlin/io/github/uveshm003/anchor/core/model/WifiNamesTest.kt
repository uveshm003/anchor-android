package io.github.uveshm003.anchor.core.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class WifiNamesTest {
    @Test
    fun normalises_ssid_and_bssid_and_drops_redacted_values() {
        assertThat(WifiNames.ssid("\"Home\"")).isEqualTo("Home")
        assertThat(WifiNames.ssid("<unknown ssid>")).isNull()
        assertThat(WifiNames.ssid("\"\"")).isNull()
        assertThat(WifiNames.ssid(null)).isNull()
        assertThat(WifiNames.bssid("AA:BB:CC:DD:EE:FF")).isEqualTo("aa:bb:cc:dd:ee:ff")
        assertThat(WifiNames.bssid("02:00:00:00:00:00")).isNull()
        assertThat(WifiNames.bssid("nope")).isNull()
    }
}
