package io.github.uveshm003.anchor.service.blocker.ui

import io.github.uveshm003.anchor.core.feeds.FeedKind

/** A short-form feed blocked inside an app that otherwise works (ADR 0012). */
data class FeedBlock(val appLabel: String, val kind: FeedKind)
