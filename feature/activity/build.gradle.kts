plugins {
    alias(libs.plugins.tally.android.feature)
}

android {
    namespace = "com.notjedi.tally.feature.activity"
}

dependencies {
    implementation(libs.androidx.paging.compose)
}
dependencies {
    testImplementation(libs.androidx.paging.testing)
}
