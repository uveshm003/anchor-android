package io.github.uveshm003.anchor.core.feeds

/** A short-form feed Anchor can block inside an app, and what the app calls it. */
enum class FeedKind { Shorts, Reels }

/** Apps whose short-form feed Anchor can recognise. Only packages with bundled rules belong here. */
object FeedApps {
    const val YOUTUBE = "com.google.android.youtube"

    val supported: Map<String, FeedKind> = mapOf(YOUTUBE to FeedKind.Shorts)

    fun kindOf(packageName: String): FeedKind? = supported[packageName]
}

/** The rule files shipped in this module's resources (`/feeds/<package>.json`), parsed and validated. */
object BundledRules {
    fun load(packages: Collection<String> = FeedApps.supported.keys): List<DetectionRules> = packages.map { pkg ->
        val text = checkNotNull(BundledRules::class.java.getResource("/feeds/$pkg.json")) {
            "No bundled feed rules for $pkg"
        }.readText()
        RulesParser.parse(text).also {
            require(it.packageName == pkg) { "Rules file for $pkg names ${it.packageName}" }
        }
    }
}

/**
 * Answers one question for the blocker: does this window show a short-form feed? Exact and fallback matches both
 * count (ADR 0012): a fallback means the app updated and the newest known layout still matches. One detector per
 * event stream, as [DetectionEngine] keeps swipe state.
 */
class FeedDetector(rules: List<DetectionRules> = BundledRules.load()) {
    private val engine = DetectionEngine(rules)

    fun isFeed(input: DetectionInput): Boolean = engine.detect(input).surface != DetectedSurface.None
}
