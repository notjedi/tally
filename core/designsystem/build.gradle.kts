plugins {
    alias(libs.plugins.tally.android.library)
    alias(libs.plugins.tally.android.compose)
}

android {
    namespace = "com.notjedi.tally.core.designsystem"
}

dependencies {
    api(platform(libs.compose.bom))
    api(libs.compose.ui)
    api(libs.compose.ui.graphics)
    api(libs.compose.foundation)
    api(libs.compose.material3)
    api(libs.compose.ui.tooling.preview)
}
