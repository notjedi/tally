plugins {
    alias(libs.plugins.tally.android.feature)
}

android {
    namespace = "com.notjedi.tally.feature.settings"
}

dependencies {
    implementation(project(":core:contacts"))
    implementation(libs.androidx.activity.compose)
}
