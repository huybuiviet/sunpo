plugins { id("com.android.application") }

android {
    namespace = "vn.doxa"
    compileSdk = 35
    defaultConfig {
        applicationId = "vn.doxa"
        minSdk = 26
        ndk { abiFilters += "arm64-v8a" }
        targetSdk = 35
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        versionCode = 6
        versionName = "2.0"
    }
    providers.gradleProperty("visionFixtures").orNull?.let { folder ->
        sourceSets.getByName("androidTest").assets.srcDir(folder)
    }
    androidResources { noCompress += "tflite" }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
dependencies {
    implementation("com.google.ar:core:1.48.0")
    implementation("org.tensorflow:tensorflow-lite-task-vision:0.4.4")
    implementation("org.opencv:opencv:4.11.0")
    implementation("com.google.mlkit:segmentation-selfie:16.0.0-beta6")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    testImplementation("junit:junit:4.13.2")
}







