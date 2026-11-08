plugins {
    alias(libs.plugins.tally.android.feature)
}

android {
    namespace = "com.notjedi.tally.feature.transaction"
}

dependencies {
    implementation(libs.androidx.activity.compose)
}
