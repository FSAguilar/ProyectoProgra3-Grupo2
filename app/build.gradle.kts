import com.google.firebase.appdistribution.gradle.firebaseAppDistribution
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
    alias(libs.plugins.google.services)
    alias(libs.plugins.firebase.appdistribution)
}

val localProperties = Properties().apply {
    val contents = providers.fileContents(rootProject.layout.projectDirectory.file("local.properties"))
    contents.asBytes.orNull?.inputStream()?.use { load(it) }
}

val releaseProperties = Properties()
val releasePropertiesError = try {
    val contents = providers.fileContents(rootProject.layout.projectDirectory.file("keystore.properties"))
    val bytes = contents.asBytes.orNull
    if (bytes == null) {
        "Falta keystore.properties en la raíz del proyecto."
    } else {
        bytes.inputStream().use { releaseProperties.load(it) }
        null
    }
} catch (_: java.io.IOException) {
    "No se pudo leer keystore.properties."
} catch (_: IllegalArgumentException) {
    "El formato de keystore.properties no es válido."
}

val requiredSigningKeys = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
val missingSigningKeys = requiredSigningKeys.filter { releaseProperties.getProperty(it).isNullOrBlank() }
val releaseKeystore = releaseProperties.getProperty("storeFile")
    ?.takeIf { it.isNotBlank() }
    ?.let { rootProject.file(it) }
val releaseSigningError = when {
    releasePropertiesError != null -> releasePropertiesError
    missingSigningKeys.isNotEmpty() -> "Faltan propiedades de firma: ${missingSigningKeys.joinToString()}."
    releaseKeystore?.isFile != true -> "El keystore indicado en storeFile no existe o no es un archivo."
    else -> null
}

val checkReleaseSigning = tasks.register("checkReleaseSigning") {
    val error = releaseSigningError
    val keystore = releaseKeystore
    doLast {
        if (error != null) throw GradleException(error)
        if (keystore?.isFile != true) {
            throw GradleException("El keystore indicado en storeFile no existe o no es un archivo.")
        }
    }
}

// Comprueba las credenciales antes de que AGP empaquete el APK o firme el AAB.
tasks.configureEach {
    if (name in setOf("validateSigningRelease", "packageRelease", "signReleaseBundle")) {
        dependsOn(checkReleaseSigning)
    }
}

fun Properties.apiKey(name: String): String = getProperty(name, "").trim().buildConfigString()

fun String.buildConfigString(): String = buildString {
    append('"')
    for (character in this@buildConfigString) {
        append(when (character) {
            '"' -> "\\\""
            '\\' -> "\\\\"
            '\n' -> "\\n"
            '\r' -> "\\r"
            '\t' -> "\\t"
            else -> if (character.isISOControl()) "\\%03o".format(character.code) else character
        })
    }
    append('"')
}

android {
    namespace = "com.upb.vamospues"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.upb.vamospues"
        minSdk = 24
        targetSdk = 37
        versionCode = 3
        versionName = "0.3.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("boolean", "MODO_DEMO", "false")
        buildConfigField("String", "GEOAPIFY_API_KEY", localProperties.apiKey("GEOAPIFY_API_KEY"))
        buildConfigField("String", "CALENDARIFIC_API_KEY", localProperties.apiKey("CALENDARIFIC_API_KEY"))
    }

    signingConfigs {
        create("release") {
            if (releaseSigningError == null) {
                storeFile = releaseKeystore
                storePassword = releaseProperties.getProperty("storePassword")
                keyAlias = releaseProperties.getProperty("keyAlias")
                keyPassword = releaseProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            val demo = localProperties.getProperty("MODO_DEMO", "").trim().equals("true", ignoreCase = true)
            buildConfigField("boolean", "MODO_DEMO", demo.toString())
        }
        release {
            signingConfig = signingConfigs.getByName("release")
            optimization {
                enable = true
                packageScope = setOf("androidx.**")
            }
            // Solo declara la subida; no se ejecuta al compilar. Credenciales y correos
            // quedan fuera del repositorio (ver docs/FIREBASE_APP_DISTRIBUTION.md).
            firebaseAppDistribution {
                artifactType = "APK"
                groups = "vamospues-team"
                releaseNotesFile = rootProject.file("distribution/release-notes.txt").path
            }
        }
    }
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    // Firebase Authentication
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
    androidTestImplementation(libs.androidx.room.testing)
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.0.3")
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation("androidx.compose.material:material-icons-extended")
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
