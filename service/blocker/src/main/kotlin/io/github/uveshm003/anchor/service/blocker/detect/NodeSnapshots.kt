package io.github.uveshm003.anchor.service.blocker.detect

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import io.github.uveshm003.anchor.core.feeds.NodeBounds
import io.github.uveshm003.anchor.core.feeds.NodeSnapshot

/**
 * Copies one window's node tree for the feed rules (ADR 0012): view IDs, class names, visibility, scrolling and
 * selection. Never text or content descriptions. Gives up (null) past [limit] nodes or [depthLimit] levels, or when a
 * child belongs to another app, so a huge or mixed window can't stall the service or match by accident.
 */
internal class NodeSnapshots(private val limit: Int = NODE_LIMIT, private val depthLimit: Int = DEPTH_LIMIT) {
    fun read(root: AccessibilityNodeInfo): NodeSnapshot? = Capture(root.packageName?.toString()).node(root, 0)

    private inner class Capture(private val packageName: String?) {
        private var remaining = limit
        private val rect = Rect()

        fun node(info: AccessibilityNodeInfo, depth: Int): NodeSnapshot? {
            val complete = remaining-- > 0 && depth <= depthLimit && info.packageName?.toString() == packageName
            val children = (if (complete) children(info, depth) else null) ?: return null
            info.getBoundsInScreen(rect)
            return NodeSnapshot(
                viewIdResourceName = info.viewIdResourceName,
                className = info.className?.toString(),
                contentDescription = null,
                isVisibleToUser = info.isVisibleToUser,
                isScrollable = info.isScrollable,
                isSelected = info.isSelected,
                bounds = NodeBounds(rect.left, rect.top, rect.right, rect.bottom),
                children = children,
            )
        }

        /** All children, or null as soon as one can't be read (the window is then too big or mixed to judge). */
        private fun children(info: AccessibilityNodeInfo, depth: Int): List<NodeSnapshot>? {
            val count = info.childCount
            if (count > remaining || (count > 0 && depth == depthLimit)) return null
            val read = (0 until count).asSequence()
                .map { index -> info.getChild(index)?.let { node(it, depth + 1) } }
                .takeWhile { it != null }
                .filterNotNull()
                .toList()
            return read.takeIf { it.size == count }
        }
    }

    private companion object {
        const val NODE_LIMIT = 512
        const val DEPTH_LIMIT = 40
    }
}
