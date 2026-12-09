plugins {
    alias(libs.plugins.anchor.android.feature)
}

dependencies {
    implementation(projects.core.data)
    implementation(projects.core.feeds)
    implementation(projects.core.nfc)
}
