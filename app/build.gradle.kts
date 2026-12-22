plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.tanquecerto.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.tanquecerto.app"
        minSdk = 26
        targetSdk = 37
        versionCode = 2
        versionName = "2.0"
    }

    buildFeatures {
        viewBinding = true
    }

    dependencies {
        implementation("com.google.android.material:material:1.12.0")
        implementation("androidx.core:core:1.16.0")
        implementation("androidx.appcompat:appcompat:1.7.1")
        implementation("androidx.activity:activity:1.10.1")
        implementation("androidx.fragment:fragment:1.8.9")
        implementation("androidx.recyclerview:recyclerview:1.4.0")

        testImplementation("junit:junit:4.13.2")
        // O org.json do android.jar não funciona em teste JVM.
        testImplementation("org.json:json:20250517")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

// Há teste que lê o XML de cores do carro: sem isto, mudar só a cor não o executa de novo.
tasks.withType<Test>().configureEach {
    inputs.file("src/main/res/values/colors_car.xml")
}
