plugins {
    alias(libs.plugins.anchor.jvm.library)
    alias(libs.plugins.kotlin.serialization)
}

// Short-form feed detection (Reels, Shorts), ported from Unreel (ADR 0012). Pure Kotlin: the blocker service turns
// accessibility nodes into NodeSnapshot trees and asks this module whether they show a feed.
dependencies {
    implementation(libs.kotlinx.serialization.json)
}
