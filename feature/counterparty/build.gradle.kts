plugins {
    alias(libs.plugins.tally.android.feature)
}

android {
    namespace = "com.notjedi.tally.feature.counterparty"
}

dependencies {
    implementation(libs.androidx.paging.compose)
    implementation(libs.androidx.activity.compose)
}
