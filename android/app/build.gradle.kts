import java.net.URI
import java.security.MessageDigest
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// Built-in settings: the server address and the sign-in project (hayz.properties, D-065, D-066).
val hayz = Properties().apply { rootProject.file("hayz.properties").reader().use(::load) }
// Reading notifications aloud (D-062) is off unless asked for with -PhayzReadNotifications=true: Google Play
// Protect blocks any app from a website that can see notifications (D-069).
val readsNotifications = (findProperty("hayzReadNotifications") as String?)?.toBoolean() ?: false

fun hayzSetting(name: String): String = hayz.getProperty(name, "").trim().also {
    require(!it.contains('"') && !it.contains('\\')) { "hayz.properties: $name has a quote or backslash" }
}

android {
    namespace = "com.projectx.pa"
    // The Compose libraries need API 37.1 or later to compile against.
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.projectx.pa"
        minSdk = 34
        targetSdk = 37
        versionCode = 1
        versionName = "0.1"
        // The "Hey Z" spotter's native code is shipped for phones (64-bit ARM) and the emulator only.
        ndk { abiFilters += listOf("arm64-v8a", "x86_64") }

        buildConfigField("String", "SERVER_ADDRESS", "\"${hayzSetting("serverAddress")}\"")
        buildConfigField("String", "FIREBASE_PROJECT_ID", "\"${hayzSetting("firebaseProjectId")}\"")
        buildConfigField("String", "FIREBASE_API_KEY", "\"${hayzSetting("firebaseApiKey")}\"")
        buildConfigField("String", "FIREBASE_APP_ID", "\"${hayzSetting("firebaseAppId")}\"")
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"${hayzSetting("googleWebClientId")}\"")
        buildConfigField("boolean", "READS_NOTIFICATIONS", readsNotifications.toString())
    }

    // The notification listener's manifest joins the app only when reading notifications is on.
    if (readsNotifications) {
        sourceSets.getByName("debug").manifest.srcFile("src/notifications/AndroidManifest.xml")
        sourceSets.getByName("release").manifest.srcFile("src/notifications/AndroidManifest.xml")
    }

    // One fixed signing key for the builds people download (D-066). Google sign-in only works for an
    // app whose key fingerprint is listed in Firebase, and GitHub's computers would otherwise make a
    // new key for every build. This key is shared in the (private) repository on purpose; a private
    // release key replaces it before Hayz goes to more people.
    signingConfigs {
        getByName("debug") {
            storeFile = file("hayz-shared.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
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
}

// The shape of each version of the chat database, kept in Git so a later change can be migrated.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.sherpa.onnx)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.googleid)
    ksp(libs.androidx.room.compiler)

    testImplementation(libs.junit)
}

// The "Hey Z" spotter's model (D-057, Q-16): sherpa-onnx's Chinese and English keyword model, 3 million
// parameters, from the sherpa-onnx project's own release page. It is downloaded when the app is first
// built, checked against its fingerprint, and only the four files the spotter needs go into the app.
abstract class FetchWakeModel : DefaultTask() {
    @get:Input abstract val url: Property<String>
    @get:Input abstract val sha256: Property<String>
    @get:Input abstract val sounds: SetProperty<String>
    @get:OutputDirectory abstract val outputDir: DirectoryProperty
    @get:Inject abstract val archives: ArchiveOperations
    @get:Inject abstract val files: FileSystemOperations

    @TaskAction
    fun fetch() {
        val archive = temporaryDir.resolve("model.tar.bz2")
        URI(url.get()).toURL().openStream().use { input -> archive.outputStream().use { input.copyTo(it) } }
        val digest = MessageDigest.getInstance("SHA-256").digest(archive.readBytes())
            .joinToString("") { "%02x".format(it) }
        check(digest == sha256.get()) {
            "The wake model download does not match its fingerprint: expected ${sha256.get()}, got $digest"
        }
        val wanted = mapOf(
            "encoder-epoch-13-avg-2-chunk-16-left-64.int8.onnx" to "encoder.int8.onnx",
            "decoder-epoch-13-avg-2-chunk-16-left-64.onnx" to "decoder.onnx",
            "joiner-epoch-13-avg-2-chunk-16-left-64.int8.onnx" to "joiner.int8.onnx",
            "tokens.txt" to "tokens.txt",
        )
        val target = outputDir.get().asFile
        files.delete { delete(target) }
        files.copy {
            from(archives.tarTree(archives.bzip2(archive)))
            include(wanted.keys.map { "**/$it" })
            eachFile { path = "wake/model/" + wanted.getValue(name) }
            includeEmptyDirs = false
            into(target)
        }
        val copied = wanted.values.map { target.resolve("wake/model/$it") }
        check(copied.all { it.isFile }) { "The wake model is missing files: ${copied.filterNot { it.isFile }}" }
        // Every sound in "Hey Z" must be one the model knows, or the spotter could never hear it.
        val known = target.resolve("wake/model/tokens.txt").readLines().map { it.substringBefore(' ') }.toSet()
        val unknown = sounds.get() - known
        check(unknown.isEmpty()) { "The wake model does not know these sounds of \"Hey Z\": $unknown" }
    }
}

// The fingerprint (SHA-256) of the wake model download, so a changed or broken file is refused.
val WAKE_MODEL_SHA256 = "68447f4fbc67e70eee3a93961f36e81e98f47aef73ce7e7ca00885c6cd3616a6"

val fetchWakeModel = tasks.register<FetchWakeModel>("fetchWakeModel") {
    url = "https://github.com/k2-fsa/sherpa-onnx/releases/download/kws-models/sherpa-onnx-kws-zipformer-zh-en-3M-2025-12-20.tar.bz2"
    sha256 = providers.gradleProperty("wakeModelSha256").orElse(WAKE_MODEL_SHA256)
    // Kept in step with WAKE_SOUNDS in wake/WakePhrase.kt and src/main/assets/wake/keywords.txt.
    sounds = setOf("HH", "EY1", "Z", "IY1", "EH1", "D")
    outputDir = layout.buildDirectory.dir("generated/wakeModel")
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(fetchWakeModel, FetchWakeModel::outputDir)
    }
}
