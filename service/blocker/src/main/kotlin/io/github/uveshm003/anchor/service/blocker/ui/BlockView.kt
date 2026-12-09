package io.github.uveshm003.anchor.service.blocker.ui

import io.github.uveshm003.anchor.service.blocker.policy.ActivePolicy

/** What the block screen shows. */
sealed interface BlockView {
    /** The session's screen; [feedApp] when only that app's feed is blocked by the session's mode. */
    data class Session(val policy: ActivePolicy, val feedApp: String?) : BlockView

    /** [feedApp]'s feed is blocked all the time from Settings, whether or not a session runs (ADR 0012). */
    data class AlwaysOn(val feedApp: String) : BlockView

    companion object {
        /** Null when nothing the screen was started for is blocked any more: it closes. Pure. */
        fun of(session: ActivePolicy?, alwaysBlocked: Set<String>, feedApp: String?): BlockView? = when {
            feedApp == null -> session?.let { Session(it, feedApp = null) }
            session != null && session.policy.blocksFeedOf(feedApp) -> Session(session, feedApp)
            feedApp in alwaysBlocked -> AlwaysOn(feedApp)
            else -> null
        }
    }
}
