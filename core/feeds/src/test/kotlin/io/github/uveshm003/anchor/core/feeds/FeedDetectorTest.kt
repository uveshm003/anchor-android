package io.github.uveshm003.anchor.core.feeds

import com.google.common.truth.Truth.assertThat
import kotlin.test.assertFailsWith
import org.junit.Test

class FeedDetectorTest {
    private val detector = FeedDetector()

    @Test
    fun `bundled rules cover every supported app`() {
        val rules = BundledRules.load()

        assertThat(rules.map { it.packageName }).containsExactlyElementsIn(FeedApps.supported.keys)
        assertThat(rules.flatMap { it.rules }.any { it.stableAcrossVersions }).isTrue()
    }

    @Test
    fun `a package without bundled rules fails loudly`() {
        assertFailsWith<IllegalStateException> { BundledRules.load(listOf("com.example.none")) }
    }

    @Test
    fun `YouTube is the Shorts app and other apps have no feed`() {
        assertThat(FeedApps.kindOf(FeedApps.YOUTUBE)).isEqualTo(FeedKind.Shorts)
        assertThat(FeedApps.kindOf("com.android.chrome")).isNull()
    }

    @Test
    fun `the Shorts player is a feed, on an unknown newer build too`() {
        val shorts = shortsPlayer()

        assertThat(detector.isFeed(input(shorts, version = 1561317016))).isTrue()
        assertThat(detector.isFeed(input(shorts, version = 1569999999))).isTrue()
    }

    @Test
    fun `a window without the Shorts player, or from another app, is not a feed`() {
        val home =
            NodeSnapshot("$YT:id/results", "androidx.recyclerview.widget.RecyclerView", null, true, true, false, BOUNDS)

        assertThat(detector.isFeed(input(home))).isFalse()
        assertThat(detector.isFeed(input(shortsPlayer(), pkg = "com.android.chrome"))).isFalse()
        assertThat(detector.isFeed(input(null))).isFalse()
    }

    private fun shortsPlayer() = NodeSnapshot(
        "$YT:id/reel_recycler",
        "androidx.recyclerview.widget.RecyclerView",
        null,
        true,
        true,
        false,
        BOUNDS,
        listOf(
            NodeSnapshot(
                "$YT:id/reel_player_page_container",
                "android.widget.FrameLayout",
                null,
                true,
                false,
                false,
                BOUNDS,
            ),
        ),
    )

    private fun input(root: NodeSnapshot?, version: Long = 1561317016, pkg: String = YT) =
        DetectionInput(DetectionEvent.WindowStateChanged, pkg, version, root)

    private companion object {
        const val YT = FeedApps.YOUTUBE
        val BOUNDS = NodeBounds(0, 0, 1080, 2400)
    }
}
