plugins {
  alias(libs.plugins.android.library)
}

android {
  namespace = "com.example.shared"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    minSdk = 24
    consumerProguardFiles("consumer-rules.pro")
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
}

dependencies {
  implementation(libs.androidx.core.ktx)
  testImplementation(libs.junit)
  // Real org.json implementation for JVM unit tests. Without this, the Android framework's
  // `org.json` stub is on the test classpath and every JSONObject/JSONArray call throws
  // "Method not mocked" — which is why WearSyncCodec had no round-trip coverage.
  testImplementation(libs.json)
}
