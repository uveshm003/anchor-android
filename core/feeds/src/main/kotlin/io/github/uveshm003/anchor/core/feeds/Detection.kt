package io.github.uveshm003.anchor.core.feeds

import java.util.Collections
import kotlinx.serialization.Serializable

@Serializable
data class NodeBounds(val left: Int, val top: Int, val right: Int, val bottom: Int)

class NodeSnapshot(
    val viewIdResourceName: String?,
    val className: String?,
    val contentDescription: String? = null,
    val isVisibleToUser: Boolean,
    val isScrollable: Boolean,
    val isSelected: Boolean,
    val bounds: NodeBounds,
    children: List<NodeSnapshot> = emptyList(),
) {
    val children: List<NodeSnapshot> = if (children.isEmpty()) {
        emptyList()
    } else {
        Collections.unmodifiableList(
            ArrayList(children),
        )
    }
}

enum class DetectionEvent { WindowStateChanged, ContentChanged, ViewScrolled }

data class DetectionInput(
    val event: DetectionEvent,
    val packageName: String,
    val versionCode: Long,
    val root: NodeSnapshot?,
    val eventTimeMillis: Long? = null,
    val scrollPosition: ScrollPosition? = null,
)

/** An indexed position reported by the pager source. An unavailable index must be omitted. */
data class ScrollPosition(val source: NodeSnapshot, val firstVisibleItem: Int)

@Serializable
enum class DetectedSurface { None, ReelsTab, ReelsViewer, ShortsPlayer }

enum class MatchConfidence { Exact, Fallback }

data class DetectionResult(
    val surface: DetectedSurface,
    val isSwipeToNext: Boolean,
    val ruleId: String?,
    val confidence: MatchConfidence? = if (ruleId == null) null else MatchConfidence.Exact,
) {
    companion object {
        val None = DetectionResult(DetectedSurface.None, false, null)
    }
}
