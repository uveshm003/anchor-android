package io.github.uveshm003.anchor.service.blocker.ui

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import io.github.uveshm003.anchor.core.designsystem.theme.AnchorTheme
import io.github.uveshm003.anchor.core.feeds.FeedApps
import io.github.uveshm003.anchor.core.feeds.FeedKind
import io.github.uveshm003.anchor.service.blocker.detect.FeedExitRequests
import io.github.uveshm003.anchor.service.blocker.policy.ActivePolicyStore
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.delay

/**
 * Full-screen block screen (ADR 0006). Back and "Go home" go to the launcher; it closes when the session ends. For a
 * blocked short-form feed ([EXTRA_FEED_APP]), Back and "Go back" leave the feed and keep the app; a feed blocked all
 * the time shows [FeedGuardScreen] and closes when that setting is turned off (ADR 0012).
 */
@AndroidEntryPoint
class BlockActivity : ComponentActivity() {
    @Inject lateinit var store: ActivePolicyStore

    @Inject lateinit var clock: Clock

    @Inject lateinit var feedExits: FeedExitRequests

    private var feedApp by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        feedApp = intent.getStringExtra(EXTRA_FEED_APP)
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() = leave()
            },
        )
        setContent {
            val policy by store.active.collectAsStateWithLifecycle()
            val alwaysBlocked by store.alwaysBlockedFeeds.collectAsStateWithLifecycle()
            val view = BlockView.of(policy, alwaysBlocked, feedApp)
            val feed = remember(feedApp) { feedApp?.let(::feedBlock) }
            val now by produceState(clock.instant()) {
                while (true) {
                    delay(TICK_MS)
                    value = clock.instant()
                }
            }
            LaunchedEffect(view == null) { if (view == null) finish() }
            AnchorTheme {
                when (view) {
                    is BlockView.Session -> BlockScreen(
                        policy = view.policy,
                        now = now,
                        zone = clock.zone,
                        onLeave = ::leave,
                        onEmergencyUnlock = ::openEmergencyUnlock,
                        feed = feed.takeIf { view.feedApp != null },
                    )

                    is BlockView.AlwaysOn -> feed?.let { FeedGuardScreen(it, onGoBack = ::leave) }

                    null -> Unit
                }
            }
        }
    }

    /** The service starts this again (single task) when another app or feed needs covering. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        feedApp = intent.getStringExtra(EXTRA_FEED_APP)
    }

    private fun leave() = feedApp?.let(::goBack) ?: goHome()

    /** Leaves the feed: closes this screen, and the service presses Back once in [packageName]. */
    private fun goBack(packageName: String) {
        feedExits.request(packageName, SystemClock.uptimeMillis())
        finish()
    }

    private fun feedBlock(packageName: String): FeedBlock {
        val label = runCatching {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
        }.getOrDefault(packageName)
        return FeedBlock(label, FeedApps.kindOf(packageName) ?: FeedKind.Shorts)
    }

    private fun goHome() {
        startActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        finish()
    }

    /** Opens Anchor on its emergency-unlock entry (the app handles [EXTRA_OPEN]). */
    private fun openEmergencyUnlock() {
        packageManager.getLaunchIntentForPackage(packageName)
            ?.putExtra(EXTRA_OPEN, OPEN_EMERGENCY_UNLOCK)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            ?.let(::startActivity)
        finish()
    }

    companion object {
        const val EXTRA_OPEN = "io.github.uveshm003.anchor.extra.OPEN"
        const val OPEN_EMERGENCY_UNLOCK = "emergency_unlock"

        /** The app whose short-form feed is blocked, when only a feed is blocked. */
        const val EXTRA_FEED_APP = "io.github.uveshm003.anchor.extra.FEED_APP"
        private const val TICK_MS = 30_000L
    }
}
