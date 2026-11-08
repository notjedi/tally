plugins {
    alias(libs.plugins.tally.android.library)
    alias(libs.plugins.tally.android.compose)
}

android {
    namespace = "com.notjedi.tally.core.ui"
}

dependencies {
    api(project(":core:model"))
    api(project(":core:designsystem"))
    api(project(":core:data"))
    implementation(libs.coil.compose)
}
