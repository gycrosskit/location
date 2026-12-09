import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins { kotlin("multiplatform"); id("com.android.library"); `maven-publish` }

kotlin {
    androidTarget {
        publishLibraryVariants("release")
        compilerOptions { jvmTarget.set(JvmTarget.JVM_11) }
    }
    sourceSets.androidMain.dependencies {
        api(project(":location-core"))
        implementation("com.amap.api:location:11.3.101")
        implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    }
    sourceSets.androidUnitTest.dependencies {
        implementation(kotlin("test-junit"))
        implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
    }
}

android {
    namespace = "io.github.gycrosskit.location.amap"
    compileSdk = 36
    defaultConfig {
        minSdk = 24
        consumerProguardFiles("consumer-rules.pro")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

publishing {
    repositories { maven { name = "staging"; url = uri(rootProject.layout.buildDirectory.dir("maven")) } }
}
