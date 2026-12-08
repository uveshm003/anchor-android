package io.github.uveshm003.anchor.buildlogic

import com.android.build.api.dsl.CommonExtension
import io.github.takahirom.roborazzi.RoborazziExtension
import io.github.takahirom.roborazzi.RoborazziPlugin.RestoreOutputDirRoborazziTask
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.jetbrains.kotlin.compose.compiler.gradle.ComposeCompilerGradlePluginExtension

/** Compose + Roborazzi screenshot testing for any Android module that renders UI. */
internal fun Project.configureAndroidCompose(commonExtension: CommonExtension) {
    pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
    pluginManager.apply("io.github.takahirom.roborazzi")

    commonExtension.buildFeatures.compose = true

    dependencies {
        val bom = libs.lib("androidx-compose-bom")
        add("implementation", platform(bom))
        add("androidTestImplementation", platform(bom))
        add("testImplementation", platform(bom))
        add("implementation", libs.lib("androidx-compose-ui-tooling-preview"))
        add("debugImplementation", libs.lib("androidx-compose-ui-tooling"))
        add("debugImplementation", libs.lib("androidx-compose-ui-test-manifest"))

        add("testImplementation", libs.lib("androidx-compose-ui-test-junit4"))
        add("testImplementation", libs.lib("junit4"))
        add("testImplementation", libs.lib("androidx-test-ext-junit"))
        add("testImplementation", libs.lib("robolectric"))
        // Compose ui-test and Robolectric bring Espresso 3.5, which cannot drive the API 37 InputManager.
        add("testImplementation", libs.lib("androidx-test-espresso-core"))
        add("androidTestImplementation", libs.lib("androidx-test-espresso-core"))
        add("testImplementation", libs.lib("roborazzi"))
        add("testImplementation", libs.lib("roborazzi-compose"))
        add("testImplementation", libs.lib("roborazzi-junit-rule"))
    }

    extensions.configure<ComposeCompilerGradlePluginExtension> {
        val reports = layout.buildDirectory.dir("compose-reports")
        if (providers.gradleProperty("enableComposeCompilerReports").orNull == "true") {
            reportsDestination.set(reports)
            metricsDestination.set(reports)
        }
    }

    // Golden images live next to the tests so they are reviewed in PRs.
    extensions.configure<RoborazziExtension> {
        outputDir.set(layout.projectDirectory.dir("src/test/screenshots"))
    }

    // An empty golden directory is a valid checkout. Never seed it from a previous build.
    tasks.withType(RestoreOutputDirRoborazziTask::class.java).configureEach { enabled = false }

    // On a cache hit Roborazzi copies its intermediates back into outputDir. Only recording
    // may write reviewed goldens, including when record is requested through an aggregate task.
    val recordByProperty = providers.gradleProperty("roborazzi.test.record").orNull == "true"
    tasks.matching { it.name.startsWith("finalizeTestRoborazzi") }.configureEach {
        val variant = name.removePrefix("finalizeTestRoborazzi")
        val module = project.path
        gradle.taskGraph.whenReady {
            val verifyOrCompare = hasTask("$module:verifyRoborazzi$variant") ||
                hasTask("$module:compareRoborazzi$variant")
            enabled = hasTask("$module:recordRoborazzi$variant") ||
                hasTask("$module:verifyAndRecordRoborazzi$variant") ||
                (recordByProperty && !verifyOrCompare)
        }
    }
}
