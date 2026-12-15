import java.util.Properties
import java.net.URI
import java.security.cert.CertificateFactory
import java.util.Base64

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.jetbrains.kotlin.android)
}

val localProperties = Properties()
rootProject.file("local.properties").takeIf { it.isFile }?.inputStream()?.use(localProperties::load)

fun dbConfigValue(key: String): String =
    localProperties.getProperty(key, "")
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("\r", "\\r")
        .replace("\n", "\\n")
        .replace("\t", "\\t")
        .let { "\"$it\"" }

// Optional private distribution. Only public TLS material is embedded.
val updateOrigin = providers.gradleProperty("tokinOtaOrigin").orNull ?: "github"
val updateCert = providers.gradleProperty("tokinOtaCertificate").orNull
val nextgenCode = providers.gradleProperty("tokinNextgenCode").orNull?.toInt()
    ?: if (updateOrigin == "github") 2 else 3
if (updateOrigin == "github") {
    require(updateCert == null)
} else {
    val origin = URI.create(updateOrigin)
    require(origin.scheme == "https" && !origin.host.isNullOrEmpty() &&
        origin.rawUserInfo == null && origin.rawPath == "" && origin.rawQuery == null &&
        origin.rawFragment == null && !updateOrigin.endsWith(':') &&
        (origin.port == -1 || origin.port in 1..65535))
    require(nextgenCode >= 3)
}
require(nextgenCode in 1..2100000000)
val updateTrust = updateCert?.let { path ->
    rootProject.file(path).inputStream().use {
        Base64.getEncoder().encodeToString(CertificateFactory.getInstance("X.509").generateCertificate(it).encoded)
    }
} ?: "system"

android {
    namespace = "com.sungsan.thaiscannerv1"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.sungsan.thaiscannerv1"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.2"

        buildConfigField("String", "DB_HOST", dbConfigValue("tokin.db.host"))
        buildConfigField("String", "DB_PRODUCTION", dbConfigValue("tokin.db.production"))
        buildConfigField("String", "DB_WAREHOUSE", dbConfigValue("tokin.db.warehouse"))
        buildConfigField("String", "DB_USER", dbConfigValue("tokin.db.user"))
        buildConfigField("String", "DB_PASSWORD", dbConfigValue("tokin.db.password"))

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("debug")

            applicationVariants.all {
                val variant = this
                val app_name = "Thai Scanner"
                variant.outputs
                    .map { it as com.android.build.gradle.internal.api.BaseVariantOutputImpl }
                    .forEach { output ->
                        //val outputFileName = "${app_name} V${variant.versionName}-${variant.versionCode}.apk"
                        val outputFileName = if (variant.buildType.name == "nextgen") {
                            "Tokin-NextGen.apk"
                        } else {
                            "${app_name} V${variant.versionName}.apk"
                        }
                        output.outputFileName = outputFileName
                    }
            }

        }
        // Independent installation alongside the original scanner on the same handheld.
        create("nextgen") {
            initWith(getByName("release"))
            resValue("string", "ota_origin", updateOrigin)
            resValue("string", "ota_cert", updateTrust)
            // Device provisioning is the only source of NextGen database settings.
            buildConfigField("String", "DB_HOST", "\"\"")
            buildConfigField("String", "DB_PRODUCTION", "\"\"")
            buildConfigField("String", "DB_WAREHOUSE", "\"\"")
            buildConfigField("String", "DB_USER", "\"\"")
            buildConfigField("String", "DB_PASSWORD", "\"\"")
            applicationIdSuffix = ".nextgen"
            versionNameSuffix = "-nextgen"
            matchingFallbacks += "release"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
    kotlinOptions {
        jvmTarget = "1.8"
    }
    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
}

// Only NextGen can receive OTA updates.
androidComponents {
    onVariants(selector().withBuildType("nextgen")) { variant ->
        variant.outputs.forEach { it.versionCode.set(nextgenCode) }
    }
}

val keyenceSdkJar = providers.gradleProperty("keyenceSdkJar").orNull
    ?: localProperties.getProperty("keyence.sdk.jar")
    ?: "libs/keyence-sdk.jar"

dependencies {
    add("nextgenImplementation", "com.google.code.gson:gson:2.11.0")
    implementation(files(keyenceSdkJar))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.constraintlayout)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    implementation ("net.sourceforge.jtds:jtds:1.3.1")
    implementation(kotlin("script-runtime"))
}
