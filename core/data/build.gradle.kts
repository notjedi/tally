plugins {
    alias(libs.plugins.tally.android.library)
    alias(libs.plugins.tally.hilt)
}

android {
    namespace = "com.notjedi.tally.core.data"
}

dependencies {
    api(project(":core:model"))
    implementation(project(":core:database"))
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.datastore.preferences)
    api(libs.androidx.paging.runtime)

    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.paging.testing)
}
