package io.github.uveshm003.anchor.service.blocker.detect

import android.content.pm.PackageManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import io.github.uveshm003.anchor.core.feeds.DetectionEvent
import io.github.uveshm003.anchor.core.feeds.DetectionInput
import io.github.uveshm003.anchor.core.feeds.FeedDetector

/** The windows from `AccessibilityService.getWindows()`, reduced to what blocking needs. */
internal fun List<AccessibilityWindowInfo>.toSnapshot() = WindowSnapshot(
    map { window ->
        VisibleWindow(
            packageName = window.root?.packageName?.toString(),
            kind = window.type.toKind(),
            pictureInPicture = window.isInPictureInPictureMode,
        )
    },
)

private fun Int.toKind() = when (this) {
    AccessibilityWindowInfo.TYPE_APPLICATION -> WindowKind.Application
    AccessibilityWindowInfo.TYPE_INPUT_METHOD -> WindowKind.InputMethod
    AccessibilityWindowInfo.TYPE_SYSTEM -> WindowKind.System
    AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY -> WindowKind.AccessibilityOverlay
    AccessibilityWindowInfo.TYPE_SPLIT_SCREEN_DIVIDER -> WindowKind.SplitScreenDivider
    else -> WindowKind.Other
}

/** Reads an app's windows and asks the feed rules whether one shows a short-form feed (ADR 0012). */
internal class FeedReader(private val packageManager: PackageManager) {
    private val snapshots = NodeSnapshots()
    private val detector by lazy { FeedDetector() }
    private val versions = mutableMapOf<String, Long>()

    fun showsFeed(windows: List<AccessibilityWindowInfo>, packageName: String, eventType: Int): Boolean {
        val version = versionOf(packageName) ?: return false
        val event = when (eventType) {
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> DetectionEvent.ContentChanged
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> DetectionEvent.ViewScrolled
            else -> DetectionEvent.WindowStateChanged
        }
        return windows.asSequence()
            .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
            .mapNotNull { it.root }
            .filter { it.packageName?.toString() == packageName }
            .any { root -> detector.isFeed(DetectionInput(event, packageName, version, snapshots.read(root))) }
    }

    /** Forgets cached app versions (an app may have updated since). */
    fun reset() = versions.clear()

    private fun versionOf(packageName: String): Long? = versions[packageName]
        ?: runCatching { packageManager.getPackageInfo(packageName, 0).longVersionCode }.getOrNull()
            ?.also { versions[packageName] = it }
}
