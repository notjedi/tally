plugins {
    alias(libs.plugins.tally.android.library)
    alias(libs.plugins.tally.hilt)
}

android {
    namespace = "com.notjedi.tally.core.contacts"
}

dependencies {
    implementation(project(":core:data"))
    implementation(libs.kotlinx.coroutines.android)
}

dependencies {
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)
}
