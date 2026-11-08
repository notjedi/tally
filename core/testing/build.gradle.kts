plugins {
    alias(libs.plugins.tally.android.library)
}

android {
    namespace = "com.notjedi.tally.core.testing"
}

dependencies {
    api(project(":core:model"))
    api(project(":core:data"))
    api(libs.junit)
    api(libs.kotlinx.coroutines.test)
    api(libs.turbine)
}
