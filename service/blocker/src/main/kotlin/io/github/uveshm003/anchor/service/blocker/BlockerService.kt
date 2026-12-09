package io.github.uveshm003.anchor.service.blocker

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import dagger.hilt.android.AndroidEntryPoint
import io.github.uveshm003.anchor.core.common.dispatchers.ApplicationScope
import io.github.uveshm003.anchor.core.engine.BlockAttemptRecorder
import io.github.uveshm003.anchor.core.engine.ProcessWatcher
import io.github.uveshm003.anchor.service.blocker.detect.BlockAttemptDebouncer
import io.github.uveshm003.anchor.service.blocker.detect.BlockDecider
import io.github.uveshm003.anchor.service.blocker.detect.FeedChecks
import io.github.uveshm003.anchor.service.blocker.detect.FeedDecider
import io.github.uveshm003.anchor.service.blocker.detect.FeedExitRequests
import io.github.uveshm003.anchor.service.blocker.detect.FeedReader
import io.github.uveshm003.anchor.service.blocker.detect.toSnapshot
import io.github.uveshm003.anchor.service.blocker.policy.ActivePolicyStore
import io.github.uveshm003.anchor.service.blocker.ui.BlockActivity
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Detects blocked apps in **all** windows (split-screen, PiP, bubbles, desktop windows) and shows the block
 * screen (ADR 0006). While a session or the always-on setting blocks a short-form feed, it also reads those apps'
 * layouts to find the feed (ADR 0012). Returns immediately when there's nothing to block. No business logic: the
 * engine decides the policy, [BlockDecider] and [FeedDecider] decide what to block.
 */
@AndroidEntryPoint
class BlockerService : AccessibilityService() {
    @Inject lateinit var store: ActivePolicyStore

    @Inject lateinit var recorder: BlockAttemptRecorder

    @Inject lateinit var feedExits: FeedExitRequests

    @Inject @ApplicationScope
    lateinit var scope: CoroutineScope

    /** Trigger listeners that need a running process (ADR 0010); they live as long as this service. */
    @Inject lateinit var watchers: Set<@JvmSuppressWildcards ProcessWatcher>

    private val debouncer = BlockAttemptDebouncer()
    private val feedChecks = FeedChecks()
    private val feedReader by lazy { FeedReader(packageManager) }
    private var readingLayouts = false

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val active = store.active.value
        val alwaysBlocked = store.alwaysBlockedFeeds.value
        readLayouts(alwaysBlocked.isNotEmpty() || active?.policy?.feeds.orEmpty().isNotEmpty())
        if (active == null && alwaysBlocked.isEmpty()) return
        val windowList = windows
        val visible = windowList.toSnapshot().visiblePackages().ifEmpty { setOfNotNull(event.packageName?.toString()) }
        val blocked = active?.let { BlockDecider.blocked(visible, it.policy, packageName) }.orEmpty()
        val watched = FeedDecider.watched(visible, active?.policy, alwaysBlocked, packageName)
        val feeds = feedsOnScreen(event, windowList, watched)
        // Block attempts are counted per session; an always-on feed block outside one isn't recorded.
        active?.let { debouncer.newlyBlocked(it.sessionId, blocked + feeds) }?.forEach { pkg ->
            scope.launch { recorder.record(active.sessionId, pkg) }
        }
        if (blocked.isNotEmpty() || feeds.isNotEmpty()) {
            startActivity(
                Intent(this, BlockActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    // A feed-only block offers "Go back" (leave the feed) instead of "Go home".
                    .putExtra(BlockActivity.EXTRA_FEED_APP, feeds.firstOrNull()?.takeIf { blocked.isEmpty() }),
            )
        }
    }

    /** The [watched] apps showing a short-form feed now. After "Go back" it presses Back once instead. */
    private fun feedsOnScreen(
        event: AccessibilityEvent,
        windowList: List<AccessibilityWindowInfo>,
        watched: Set<String>,
    ): Set<String> {
        val now = SystemClock.uptimeMillis()
        val windowChanged = event.eventType and WINDOW_EVENTS != 0
        return watched.filterTo(mutableSetOf()) { pkg ->
            val feed = feedChecks.showsFeed(pkg, now, windowChanged) {
                feedReader.showsFeed(windowList, pkg, event.eventType)
            }
            val leaving = feed && feedExits.take(pkg, now)
            if (leaving) {
                performGlobalAction(GLOBAL_ACTION_BACK)
                feedChecks.forget(pkg)
            }
            feed && !leaving
        }
    }

    /** Layout events and view IDs only while a feed is blocked (session or always-on); else window changes only. */
    private fun readLayouts(on: Boolean) {
        if (on == readingLayouts) return
        val info = serviceInfo ?: return
        info.eventTypes = if (on) WINDOW_EVENTS or LAYOUT_EVENTS else WINDOW_EVENTS
        info.flags = if (on) {
            info.flags or AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
        } else {
            info.flags and AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS.inv()
        }
        serviceInfo = info
        readingLayouts = on
        feedChecks.clear()
        feedReader.reset()
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        watchers.forEach { it.start() }
    }

    override fun onDestroy() {
        watchers.forEach { it.stop() }
        super.onDestroy()
    }

    override fun onInterrupt() = Unit

    private companion object {
        const val WINDOW_EVENTS =
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or AccessibilityEvent.TYPE_WINDOWS_CHANGED
        const val LAYOUT_EVENTS =
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or AccessibilityEvent.TYPE_VIEW_SCROLLED
    }
}
