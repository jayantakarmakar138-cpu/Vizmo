import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.aistudio.vizmo.qxrktm"
    minSdk = 24
    targetSdk = 36
    versionCode = 1
    versionName = "1.0"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

    val vizmoAdMobAppId = (project.findProperty("VIZMO_ADMOB_APP_ID") as? String)
      ?: System.getenv("VIZMO_ADMOB_APP_ID")
      ?: "ca-app-pub-8812356484715598~6323223899"
    val vizmoAdSensePublisherId = (project.findProperty("VIZMO_ADSENSE_PUBLISHER_ID") as? String)
      ?: System.getenv("VIZMO_ADSENSE_PUBLISHER_ID")
      ?: "pub-8812356484715598"
    val vizmoInterstitialAdUnitId = (project.findProperty("VIZMO_ADMOB_INTERSTITIAL_UNIT_ID") as? String)
      ?: System.getenv("VIZMO_ADMOB_INTERSTITIAL_UNIT_ID")
      ?: "ca-app-pub-8812356484715598/8757815549"
    val vizmoBannerAdUnitId = (project.findProperty("VIZMO_ADMOB_BANNER_UNIT_ID") as? String)
      ?: "ca-app-pub-3940256099942544/6300978111"
    val vizmoLongVideoInterstitialUnitId = (project.findProperty("VIZMO_ADMOB_LONG_VIDEO_UNIT_ID") as? String)
      ?: vizmoInterstitialAdUnitId
    val vizmoShortsVerticalUnitId = (project.findProperty("VIZMO_ADMOB_SHORTS_VERTICAL_UNIT_ID") as? String)
      ?: vizmoInterstitialAdUnitId
    val vizmoShortsSponsoredNativeUnitId = (project.findProperty("VIZMO_ADMOB_SHORTS_NATIVE_UNIT_ID") as? String)
      ?: "ca-app-pub-3940256099942544/1044960115"
    val vizmoImaVmapTagUri = (project.findProperty("VIZMO_IMA_VMAP_TAG_URI") as? String)
      ?: "https://pubads.g.doubleclick.net/gampad/ads?iu=/21775744923/external/vmap_ad_samples&sz=640x480&cust_params=sample_ar%3Dpremidpostpod&ciu_szs=300x250&gdfp_req=1&ad_rule=1&output=vmap&unviewed_position_start=1&env=vp&impl=s&cmsid=496&vid=short_onecue&correlator="

    manifestPlaceholders["admobAppId"] = vizmoAdMobAppId
    buildConfigField("String", "ADMOB_APP_ID", "\"$vizmoAdMobAppId\"")
    buildConfigField("String", "PLATFORM_ADSENSE_PUBLISHER_ID", "\"$vizmoAdSensePublisherId\"")
    buildConfigField("String", "ADMOB_INTERSTITIAL_AD_UNIT_ID", "\"$vizmoInterstitialAdUnitId\"")
    buildConfigField("String", "ADMOB_BANNER_AD_UNIT_ID", "\"$vizmoBannerAdUnitId\"")
    buildConfigField("String", "ADMOB_LONG_VIDEO_INTERSTITIAL_AD_UNIT_ID", "\"$vizmoLongVideoInterstitialUnitId\"")
    buildConfigField("String", "ADMOB_SHORTS_VERTICAL_AD_UNIT_ID", "\"$vizmoShortsVerticalUnitId\"")
    buildConfigField("String", "ADMOB_SHORTS_SPONSORED_NATIVE_AD_UNIT_ID", "\"$vizmoShortsSponsoredNativeUnitId\"")
    buildConfigField("String", "IMA_PREROLL_MIDROLL_VAST_TAG_URI", "\"$vizmoImaVmapTagUri\"")
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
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
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
  ignoreList.add("RAZORPAY_KEY_SECRET")
  ignoreList.add("BUNNY_STREAM_API_KEY")
  ignoreList.add("BUNNY_STORAGE_API_KEY")
  ignoreList.add("CLOUDFLARE_STREAM_API_TOKEN")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.camera.camera2)
  implementation(libs.androidx.camera.core)
  implementation(libs.androidx.camera.lifecycle)
  implementation(libs.androidx.camera.video)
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
  implementation(libs.androidx.media3.exoplayer)
  implementation(libs.androidx.media3.exoplayer.ima)
  implementation(libs.androidx.media3.ui)
  // implementation(libs.androidx.navigation.compose)
  // implementation(libs.androidx.room.ktx)
  // implementation(libs.androidx.room.runtime)
  implementation(libs.coil.compose)
  // implementation(libs.converter.moshi)
  implementation(libs.firebase.ai)
  implementation(libs.firebase.analytics)
  implementation(libs.firebase.firestore)
  implementation(libs.firebase.auth)
  implementation(libs.firebase.messaging)
  implementation(libs.firebase.storage)
  implementation(libs.androidx.credentials)
  implementation(libs.androidx.credentials.play.services)
  implementation(libs.googleid)
  implementation(libs.play.services.ads)
  implementation(libs.razorpay.checkout)
  implementation(libs.play.billing.ktx)
  implementation(libs.firebase.appcheck.recaptcha)
  implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  // implementation(libs.okhttp)
  // implementation(libs.play.services.location)
  // implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  // "ksp"(libs.androidx.room.compiler)
  // "ksp"(libs.moshi.kotlin.codegen)
}
