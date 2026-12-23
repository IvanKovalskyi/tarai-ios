import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

/** Reads a git-ignored properties file next to this project; empty when it isn't there. */
fun localProperties(name: String) = Properties().apply {
    val text = providers.fileContents(rootProject.layout.projectDirectory.file(name)).asText.orNull
    if (text != null) load(text.reader())
}

val config = localProperties("config.properties")
val keystore = localProperties("keystore.properties")

android {
    namespace = "com.ivankovalskyi.tarai"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "com.ivankovalskyi.tarai"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"

        for (key in listOf("READING_FUNCTION_URL", "SUPABASE_ANON_KEY", "REVENUECAT_API_KEY", "REVENUECAT_ENTITLEMENT_ID")) {
            buildConfigField("String", key, "\"${config.getProperty(key, "").trim()}\"")
        }
    }

    signingConfigs {
        if (!keystore.isEmpty) {
            create("upload") {
                storeFile = rootProject.file(keystore.getProperty("storeFile"))
                storePassword = keystore.getProperty("storePassword")
                keyAlias = keystore.getProperty("keyAlias")
                keyPassword = keystore.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Without keystore.properties the release build is signed with the debug key, so it can
            // be installed by hand. Google Play needs the real upload key.
            signingConfig = signingConfigs.findByName("upload") ?: signingConfigs.getByName("debug")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    androidResources {
        localeFilters += listOf("en", "uk")
        generateLocaleConfig = true
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

/**
 * The deck, card scans and sounds are shared with the iOS app and live only there. This copies
 * them into the APK's assets, so an edited meaning or image reaches both apps.
 */
abstract class SharedAssetsTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val resources: DirectoryProperty

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val assetCatalog: DirectoryProperty

    @get:OutputDirectory
    abstract val output: DirectoryProperty

    @get:Inject
    abstract val files: FileSystemOperations

    @TaskAction
    fun copy() {
        files.sync {
            into(output)
            from(resources) { include("deck.json", "spreads.json") }
            from(resources.dir("Sounds")) { into("sounds") }
            from(assetCatalog.asFileTree.matching { include("Cards/**/*.jpg", "CardBack.imageset/*.jpg") }.files) {
                into("cards")
            }
        }
    }
}

val sharedAssets = tasks.register<SharedAssetsTask>("sharedAssets") {
    val ios = rootProject.layout.projectDirectory.dir("../ios/Tarai")
    resources = ios.dir("Resources")
    assetCatalog = ios.dir("Assets.xcassets")
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(sharedAssets, SharedAssetsTask::output)
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.core.ktx)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.process)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.serialization.json)
    implementation(libs.coroutines.android)
    implementation(libs.okhttp)
    implementation(libs.revenuecat)

    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
}
