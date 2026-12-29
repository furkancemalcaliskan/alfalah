import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("multiplatform")
}

kotlin {
    jvm {
        compilerOptions.jvmTarget.set(JvmTarget.JVM_17)
    }
    if (providers.gradleProperty("alfalahPlatform").orNull != "android" &&
        System.getProperty("os.name").startsWith("Mac", ignoreCase = true)
    ) {
        listOf(iosArm64(), iosSimulatorArm64(), iosX64()).forEach { target ->
            target.binaries.framework {
                baseName = "AlFalah"
                isStatic = true
            }
        }
    }
    sourceSets {
        commonMain.dependencies {
            implementation("com.batoulapps.adhan:adhan2:0.0.6")
            implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.7.1")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}
