plugins {
    alias(libs.plugins.android.application)
    // Appliqué seulement quand app/google-services.json existe (voir plus bas).
    alias(libs.plugins.google.services) apply false
}

// Le fichier Firebase n'est pas versionné : sans lui, le push est simplement inactif.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

android {
    namespace = "fr.umontpellier.florepartage"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "fr.umontpellier.florepartage"
        minSdk = 24
        targetSdk = 37
        versionCode = 16
        versionName = "0.16"
    }

    signingConfigs {
        create("release") {
            // Signature de développement : suffisante pour installer l'APK de démonstration.
            storeFile = file("${System.getProperty("user.home")}/.android/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            optimization {
                enable = false
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        buildConfig = true
    }

    // Le calendrier français doit rester disponible quelle que soit la langue du téléphone.
    bundle {
        language {
            enableSplit = false
        }
    }
}

dependencies {
    implementation(libs.appcompat)
    implementation(libs.lifecycle.viewmodel)
    implementation(libs.lifecycle.livedata)
    implementation(libs.exifinterface)
    implementation(libs.osmdroid)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
}

// Javadoc HTML de l'application : les sources référencent R et BuildConfig,
// générés par le build ; on les ajoute au classpath et on tolère les symboles
// non résolus (ils sont documentés par ailleurs dans le code).
tasks.register<Javadoc>("javadoc") {
    dependsOn("compileDebugJavaWithJavac")
    source(android.sourceSets.getByName("main").java.directories)
    val dossierSdk = rootProject.file("local.properties").takeIf { it.exists() }
        ?.readLines()?.firstOrNull { it.startsWith("sdk.dir=") }
        ?.substringAfter("=")?.replace("\\:", ":")?.replace("\\\\", "\\")
        ?: System.getenv("ANDROID_HOME")
        ?: "${System.getProperty("user.home")}/AppData/Local/Android/Sdk"
    val androidJar = file("$dossierSdk/platforms/android-37.0/android.jar")
    val classesAar = fileTree("${gradle.gradleUserHomeDir}/caches") {
        include("**/transforms/**/transformed/**/classes.jar")
        include("**/transforms/**/transformed/**/jars/classes.jar")
    }
    classpath = files(androidJar) + classesAar +
            configurations.getByName("debugCompileClasspath") +
            files(
                layout.buildDirectory.file(
                    "intermediates/compile_and_runtime_r_class_jar/debug/processDebugResources/R.jar"),
                layout.buildDirectory.dir(
                    "intermediates/javac/debug/compileDebugJavaWithJavac/classes"),
                layout.buildDirectory.dir("generated/source/buildConfig/debug")
            )
    destinationDir = layout.buildDirectory.dir("docs/javadoc").get().asFile
    options.encoding = "UTF-8"
    (options as StandardJavadocDocletOptions).addBooleanOption("Xdoclint:none", true)
    isFailOnError = false
}

