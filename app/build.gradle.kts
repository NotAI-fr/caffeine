import java.util.Properties

plugins {
    id("com.android.application")
}

// Releases are signed with the shared Android apps key, which lives outside the repo. Point
// CAFFEINE_KEYSTORE_PROPERTIES at android-apps-signing.properties to use it. See README.md.
val signing = providers.environmentVariable("CAFFEINE_KEYSTORE_PROPERTIES").orNull?.let { path ->
    file(path).parentFile to Properties().apply { file(path).inputStream().use(::load) }
}

android {
    namespace = "fr.notai.caffeine"
    compileSdk = 36

    defaultConfig {
        applicationId = "fr.notai.caffeine"
        minSdk = 34
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
    }

    signingConfigs {
        signing?.let { (folder, props) ->
            create("release") {
                storeFile = folder.resolve(props.getProperty("storeFile"))
                storePassword = props.getProperty("storePassword")
                keyAlias = props.getProperty("keyAlias")
                keyPassword = props.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        warningsAsErrors = true
        // Asks for cloud backup rules, but the app turns backup off.
        disable += "DataExtractionRules"
        // These fire when a newer tool or Android version comes out, not when the code is wrong.
        disable += setOf("GradleDependency", "AndroidGradlePluginVersion", "OldTargetApi", "NewerVersionAvailable")
    }

    testOptions.unitTests {
        isIncludeAndroidResources = true
        all {
            it.systemProperty(
                "robolectric.dependency.repo.url",
                "https://maven-central.storage-download.googleapis.com/maven2",
            )
        }
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.18.1")
}
