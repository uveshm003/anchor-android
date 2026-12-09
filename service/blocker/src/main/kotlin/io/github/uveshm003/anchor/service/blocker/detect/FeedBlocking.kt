package io.github.uveshm003.anchor.service.blocker.detect

import io.github.uveshm003.anchor.core.model.AppPolicy
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Which visible apps need their layout checked for a short-form feed (ADR 0012): feeds the session's [policy]
 * blocks, and [alwaysBlocked] feeds, unless the session already blocks the whole app. Pure.
 */
object FeedDecider {
    fun watched(visible: Set<String>, policy: AppPolicy?, alwaysBlocked: Set<String>, ownPackage: String): Set<String> =
        visible.filterTo(mutableSetOf()) { pkg ->
            val feedBlocked = pkg in alwaysBlocked || policy?.blocksFeedOf(pkg) == true
            pkg != ownPackage && feedBlocked && policy?.blocks(pkg) != true
        }
}

/**
 * The last feed check per app, so a stream of layout changes (a playing video) reads the window at most once per
 * [intervalMillis]. A window change always reads again. Times are `SystemClock.uptimeMillis()`.
 */
class FeedChecks(private val intervalMillis: Long = DEFAULT_INTERVAL_MS) {
    private val last = mutableMapOf<String, Check>()

    fun showsFeed(packageName: String, nowMillis: Long, windowChanged: Boolean, read: () -> Boolean): Boolean {
        val cached = last[packageName]
        if (!windowChanged && cached != null && nowMillis - cached.at < intervalMillis) return cached.feed
        return read().also { last[packageName] = Check(nowMillis, it) }
    }

    /** Forgets [packageName]'s result, e.g. after pressing Back in it. */
    fun forget(packageName: String) {
        last.remove(packageName)
    }

    fun clear() = last.clear()

    private data class Check(val at: Long, val feed: Boolean)

    private companion object {
        const val DEFAULT_INTERVAL_MS = 400L
    }
}

/**
 * "Go back" on a feed block screen: the block screen closes, and the next time that app is in front with its feed the
 * service presses Back once instead of covering it again. A request is only good for [TTL_MS], so a stale one never
 * presses Back later. Shared by the block screen and the service (one process).
 */
@Singleton
class FeedExitRequests @Inject constructor() {
    private var pending: String? = null
    private var at = 0L

    @Synchronized
    fun request(packageName: String, nowMillis: Long) {
        pending = packageName
        at = nowMillis
    }

    /** True, once, when a fresh request for [packageName] is waiting. */
    @Synchronized
    fun take(packageName: String, nowMillis: Long): Boolean {
        val fresh = pending == packageName && nowMillis - at in 0..TTL_MS
        if (fresh) pending = null
        return fresh
    }

    private companion object {
        const val TTL_MS = 3_000L
    }
}
