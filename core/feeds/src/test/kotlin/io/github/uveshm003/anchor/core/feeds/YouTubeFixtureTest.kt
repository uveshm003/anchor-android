package io.github.uveshm003.anchor.core.feeds

import kotlin.test.assertEquals
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Test

class YouTubeFixtureTest {
    private val pkg = "com.google.android.youtube"
    private val version = 1561170057L
    private val engine = DetectionEngine(listOf(RulesParser.parse(resource("/feeds/$pkg.json"))))

    @Test
    fun explicitlyStableRuleReplaysUnknownVersionWithoutMatchingOrdinaryScreens() {
        val build = 1561317016L
        val file = RulesParser.parse(resource("/feeds/$pkg.json"))
        val stable = file.rules.map { it.copy(stableAcrossVersions = it.versionCode?.max == build) }
        val fallback = DetectionEngine(listOf(file.copy(rules = stable)))
        val viewer = input("shorts", build)
        assertEquals(MatchConfidence.Exact, fallback.detect(viewer).confidence)
        val result = fallback.detect(viewer.copy(versionCode = build + 1))
        assertEquals(DetectedSurface.ShortsPlayer, result.surface)
        assertEquals(MatchConfidence.Fallback, result.confidence)
        for (screen in listOf("home", "regular", "search", "subscriptions", "library")) {
            assertEquals(DetectionResult.None, fallback.detect(input(screen, build).copy(versionCode = build + 1)))
        }
    }

    @Test
    fun samsungYouTubeMatchesExactlyOnTheVerifiedBuildAndFallsBackNextToIt() {
        val samsung = 1561314006L
        val viewer = input("shorts", samsung)
        assertEquals(MatchConfidence.Exact, engine.detect(viewer).confidence)
        assertEquals(MatchConfidence.Fallback, engine.detect(viewer.copy(versionCode = samsung + 1)).confidence)
        for (screen in listOf("home", "regular")) {
            assertEquals(DetectionResult.None, engine.detect(input(screen, samsung)), screen)
        }
    }

    @Test
    fun youtube2147483MatchesOnlyTheShortsPlayer() {
        val build = 1561317016L
        val viewer = input("shorts", build)
        assertEquals(DetectedSurface.ShortsPlayer, engine.detect(viewer).surface)
        val newer = engine.detect(viewer.copy(versionCode = build + 1))
        assertEquals(DetectedSurface.ShortsPlayer, newer.surface)
        assertEquals(MatchConfidence.Fallback, newer.confidence)
        for (screen in listOf("home", "regular", "search", "subscriptions", "library")) {
            assertEquals(DetectionResult.None, engine.detect(input(screen, build)), screen)
        }
    }

    @Test
    fun shorts_matches_the_viewer_exactly_and_falls_back_on_unknown_versions() {
        val viewer = input("shorts")
        assertEquals(MatchConfidence.Exact, engine.detect(viewer).confidence)
        assertEquals(MatchConfidence.Fallback, engine.detect(viewer.copy(versionCode = version + 1)).confidence)
        assertEquals(DetectionResult.None, engine.detect(viewer.copy(packageName = "other.package")))
        for (screen in listOf(
            "home",
            "regular",
            "shared-watch",
        )) {
            assertEquals(DetectionResult.None, engine.detect(input(screen)), screen)
        }
    }

    @Test
    fun service_can_see_the_pager_when_android_omits_its_outer_wrappers() {
        val capture = Json.decodeFromString<Fixture>(resource("/fixtures/$pkg/$version/shorts.json"))
        val pager = capture.subtree("$pkg:id/reel_recycler")!!
        val page = pager.children.single()
        val input = DetectionInput(DetectionEvent.ContentChanged, pkg, version, pager.snapshot())
        assertEquals(DetectedSurface.ShortsPlayer, engine.detect(input).surface)
        val nearMisses = listOf(
            pager.copy(children = emptyList()),
            pager.copy(isVisibleToUser = false),
            pager.copy(children = listOf(page.copy(isVisibleToUser = false))),
        )
        for (nearMiss in nearMisses) {
            assertEquals(
                DetectionResult.None,
                engine.detect(input.copy(root = nearMiss.snapshot())),
            )
        }
    }

    private fun input(screen: String, version: Long = this.version): DetectionInput {
        val fixture = Json.decodeFromString<Fixture>(resource("/fixtures/$pkg/$version/$screen.json"))
        return DetectionInput(DetectionEvent.WindowStateChanged, pkg, version, fixture.snapshot())
    }

    private fun resource(name: String) = checkNotNull(javaClass.getResource(name)).readText()

    @Serializable
    private data class Fixture(
        val viewIdResourceName: String?,
        val className: String?,
        val contentDescription: String?,
        val isVisibleToUser: Boolean,
        val isScrollable: Boolean,
        val isSelected: Boolean,
        val bounds: NodeBounds,
        val children: List<Fixture>,
    ) {
        fun subtree(id: String): Fixture? = if (viewIdResourceName ==
            id
        ) {
            this
        } else {
            children.firstNotNullOfOrNull { it.subtree(id) }
        }

        fun snapshot(): NodeSnapshot {
            check(contentDescription == null || contentDescription == "[redacted]")
            return NodeSnapshot(
                viewIdResourceName,
                className,
                null,
                isVisibleToUser,
                isScrollable,
                isSelected,
                bounds,
                children.map {
                    it.snapshot()
                },
            )
        }
    }
}
