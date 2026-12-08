package io.github.uveshm003.anchor.buildlogic

import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.kotlin.dsl.configure

class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.application")
            extensions.configure<ApplicationExtension> {
                configureKotlinAndroid(this)
                defaultConfig.targetSdk = libs.version("targetSdk").toInt()
                testOptions.animationsDisabled = true
                configureLint(lint)
                // AGP runs lint in isolated workers when a toolchain is specified. In-process K2 analysis
                // intermittently crashes resolving classes in the app's unit and instrumentation tests (T-3).
                lint.toolchain.languageVersion.set(JavaLanguageVersion.current())
            }
            addLintRules()
            configureKover()
            registerNoInternetPermissionCheck()
            registerModuleCheck("testDebugUnitTest", "lintDebug", "checkNoInternetPermission")
        }
    }
}
