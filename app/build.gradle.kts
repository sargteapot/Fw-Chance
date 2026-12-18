plugins { id("com.android.application") }
android {
    namespace = "nz.co.fordwalls.chance"
    compileSdk = 35
    defaultConfig {
        applicationId = "nz.co.fordwalls.chance"
        minSdk = 26
        targetSdk = 35
        versionCode = (providers.gradleProperty("fwBuild").orNull ?: "18").toInt()
        versionName = providers.gradleProperty("fwVersion").orNull ?: "0.1.17-alpha"
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    buildTypes { release { isMinifyEnabled = false } }
}
dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
