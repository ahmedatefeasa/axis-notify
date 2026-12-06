plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.axisnotify"
    compileSdk = 34
    defaultConfig { applicationId = "com.axisnotify"; minSdk = 24; targetSdk = 34; versionCode = 3; versionName = "1.2" }
    signingConfigs {
        create("rel") { storeFile = file("release.jks"); storePassword = "axisnotify"; keyAlias = "axis"; keyPassword = "axisnotify" }
    }
    buildTypes {
        release { isMinifyEnabled = true; signingConfig = signingConfigs.getByName("rel"); proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt")) }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
