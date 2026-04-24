plugins {
    alias(libs.plugins.kotlin.multiplatform)
}

group = "dev.usbharu"
version = "0.1.0-SNAPSHOT"

kotlin {
    jvm()
    js(IR) {
        nodejs()
        browser()
    }
    linuxX64()
    mingwX64()
    macosArm64()

    applyDefaultHierarchyTemplate()

    sourceSets {
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }

    explicitApi()
}
