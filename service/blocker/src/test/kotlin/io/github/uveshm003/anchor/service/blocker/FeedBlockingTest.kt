package io.github.uveshm003.anchor.service.blocker

import com.google.common.truth.Truth.assertThat
import io.github.uveshm003.anchor.core.model.AppPolicy
import io.github.uveshm003.anchor.service.blocker.detect.FeedChecks
import io.github.uveshm003.anchor.service.blocker.detect.FeedDecider
import io.github.uveshm003.anchor.service.blocker.detect.FeedExitRequests
import org.junit.Test

class FeedBlockingTest {
    @Test
    fun `only visible apps with a blocked feed are watched, never Anchor or a fully blocked app`() {
        val policy = AppPolicy.BlockList(setOf(SOCIAL), feeds = setOf(YOUTUBE, SOCIAL, OWN))

        assertThat(FeedDecider.watched(setOf(YOUTUBE, SOCIAL, OWN, MAPS), policy, OWN)).containsExactly(YOUTUBE)
        assertThat(FeedDecider.watched(setOf(MAPS), policy, OWN)).isEmpty()
    }

    @Test
    fun `layout changes reuse a recent check, window changes and forget read again`() {
        val checks = FeedChecks(intervalMillis = 400)
        var reads = 0
        val read = {
            reads++
            true
        }

        assertThat(checks.showsFeed(YOUTUBE, 1_000, windowChanged = false, read)).isTrue()
        checks.showsFeed(YOUTUBE, 1_300, windowChanged = false, read)
        assertThat(reads).isEqualTo(1)
        checks.showsFeed(YOUTUBE, 1_300, windowChanged = true, read)
        checks.showsFeed(YOUTUBE, 1_800, windowChanged = false, read)
        assertThat(reads).isEqualTo(3)
        checks.forget(YOUTUBE)
        checks.showsFeed(YOUTUBE, 1_801, windowChanged = false, read)
        checks.clear()
        checks.showsFeed(YOUTUBE, 1_802, windowChanged = false, read)
        assertThat(reads).isEqualTo(5)
    }

    @Test
    fun `go back is taken once, only for its app, and expires`() {
        val exits = FeedExitRequests()

        exits.request(YOUTUBE, nowMillis = 1_000)
        assertThat(exits.take(SOCIAL, 1_100)).isFalse()
        assertThat(exits.take(YOUTUBE, 1_200)).isTrue()
        assertThat(exits.take(YOUTUBE, 1_300)).isFalse()

        exits.request(YOUTUBE, nowMillis = 2_000)
        assertThat(exits.take(YOUTUBE, 2_000 + 3_001)).isFalse()
    }

    private companion object {
        const val YOUTUBE = "com.google.android.youtube"
        const val SOCIAL = "com.social"
        const val MAPS = "com.maps"
        const val OWN = "io.github.uveshm003.anchor"
    }
}
