plugins {
    id("com.android.application")
    id("com.google.devtools.ksp")
    id("androidx.room")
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
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Os dados da chave ficam no gradle.properties do usuário, fora do Git. Sem eles (CI, outro
    // computador), a versão final é montada sem assinatura.
    val signingStore = providers.gradleProperty("tanquecerto.signing.storeFile").orNull
    if (signingStore != null) {
        signingConfigs.create("release") {
            storeFile = file(signingStore)
            storePassword = providers.gradleProperty("tanquecerto.signing.storePassword").get()
            keyAlias = providers.gradleProperty("tanquecerto.signing.keyAlias").get()
            keyPassword = storePassword
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
        }
    }

    buildFeatures {
        viewBinding = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

// O esquema de cada versão do banco fica no Git: é com ele que se testam as migrações.
room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.core:core:1.16.0")
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("androidx.activity:activity:1.10.1")
    implementation("androidx.fragment:fragment:1.8.9")
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    implementation("androidx.room:room-runtime:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")

    testImplementation("junit:junit:4.13.2")
    // O org.json do android.jar não funciona em teste JVM.
    testImplementation("org.json:json:20250517")

    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.room:room-testing:2.8.5")
}

tasks.withType<Test>().configureEach {
    // Há teste que lê o XML de cores do carro: sem isto, mudar só a cor não o executa de novo.
    inputs.file("src/main/res/values/colors_car.xml")
    maxParallelForks = (Runtime.getRuntime().availableProcessors() / 4).coerceAtLeast(1)
}
