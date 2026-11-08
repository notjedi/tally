plugins {
    alias(libs.plugins.tally.android.library)
    alias(libs.plugins.tally.room)
    alias(libs.plugins.tally.hilt)
}

android {
    namespace = "com.notjedi.tally.core.database"
}

dependencies {
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.androidx.paging.runtime)

    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.paging.testing)
}

android {
    // MigrationTestHelper reads exported schemas as test assets.
    sourceSets.getByName("test").assets.srcDir("$projectDir/schemas")
}
