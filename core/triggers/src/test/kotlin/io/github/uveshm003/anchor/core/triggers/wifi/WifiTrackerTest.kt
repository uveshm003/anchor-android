package io.github.uveshm003.anchor.core.triggers.wifi

import com.google.common.truth.Truth.assertThat
import io.github.uveshm003.anchor.core.engine.Input
import io.github.uveshm003.anchor.core.engine.TriggerKey
import org.junit.Test

class WifiTrackerTest {
    private val ap1 = TriggerKey.Wifi("Office", "aa:aa:aa:aa:aa:01")
    private val ap2 = TriggerKey.Wifi("Office", "aa:aa:aa:aa:aa:02")

    @Test
    fun reports_changes_only_and_starts_the_new_access_point_before_ending_the_old() {
        val tracker = WifiTracker()
        assertThat(tracker.connected("Office", ap1.bssid)).containsExactly(Input.TriggerStarted(ap1))
        assertThat(tracker.connected("Office", ap1.bssid)).isEmpty() // signal strength changes
        assertThat(tracker.connected("Office", ap2.bssid))
            .containsExactly(Input.TriggerStarted(ap2), Input.TriggerEnded(ap1)).inOrder()
        assertThat(tracker.lost()).containsExactly(Input.TriggerEnded(ap2))
        assertThat(tracker.lost()).isEmpty()
    }

    @Test
    fun a_redacted_ssid_ends_the_current_network() {
        val tracker = WifiTracker()
        tracker.connected("Home", null)
        assertThat(tracker.connected(null, null)).containsExactly(Input.TriggerEnded(TriggerKey.Wifi("Home")))
    }
}
