plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
}

fun extractJsonValue(text: String, key: String): String {
  val match = Regex(""""$key"\s*:\s*"([^"]+)"""").find(text)
  return match?.groupValues?.getOrNull(1) ?: ""
}

fun extractDatabaseId(xmlText: String): String {
  val match = Regex("""<string name="firestore_database_id"[^>]*>([^<]+)</string>""").find(xmlText)
  return match?.groupValues?.getOrNull(1) ?: ""
}

val parentGoogleServices = rootProject.file("app/google-services.json")
val gsText = if (parentGoogleServices.exists()) parentGoogleServices.readText() else ""
val appletConfigXml = rootProject.file("app/src/main/res/values/firebase_applet_config.xml")
val dbXmlText = if (appletConfigXml.exists()) appletConfigXml.readText() else ""

android {
  namespace = "com.familyguard.child"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.aistudio.familyguard.child.vkmqrx"
    minSdk = 24
    targetSdk = 36
    versionCode = 1
    versionName = "1.0"

    buildConfigField("String", "FIREBASE_PROJECT_ID", "\"${extractJsonValue(gsText, "project_id")}\"")
    buildConfigField("String", "FIREBASE_PROJECT_NUMBER", "\"${extractJsonValue(gsText, "project_number")}\"")
    buildConfigField("String", "FIREBASE_STORAGE_BUCKET", "\"${extractJsonValue(gsText, "storage_bucket")}\"")
    buildConfigField("String", "FIREBASE_APP_ID", "\"${extractJsonValue(gsText, "mobilesdk_app_id")}\"")
    buildConfigField("String", "FIREBASE_API_KEY", "\"${extractJsonValue(gsText, "current_key")}\"")
    buildConfigField("String", "FIRESTORE_DATABASE_ID", "\"${extractDatabaseId(dbXmlText)}\"")
  }

  buildTypes {
    release {
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }

  buildFeatures {
    compose = true
    buildConfig = true
  }
}

dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(platform(libs.firebase.bom))
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.camera.camera2)
  implementation(libs.androidx.camera.core)
  implementation(libs.androidx.camera.lifecycle)
  implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.work.runtime.ktx)
  implementation(libs.coil.compose)
  implementation(libs.firebase.auth)
  implementation(libs.firebase.firestore)
  implementation(libs.firebase.functions)
  implementation(libs.firebase.messaging)
  implementation(libs.firebase.storage)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.mlkit.barcode.scanning)
  implementation(libs.play.services.location)
}
