import com.android.build.api.artifact.SingleArtifact
import javax.xml.parsers.DocumentBuilderFactory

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
        versionCode = 1
        versionName = "0.4"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Os dados da chave ficam no gradle.properties do usuário, fora do Git. Sem eles (CI, outro
    // computador), a versão final é montada sem assinatura e a de desenvolvimento usa a chave padrão.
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
        // A mesma chave nas duas: uma se instala por cima da outra sem apagar os dados.
        debug {
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
        release {
            signingConfig = signingConfigs.findByName("release")
            // O leitor de prints traz código nativo: só as arquiteturas dos celulares, para o APK não dobrar.
            //noinspection ChromeOsAbiSupport
            ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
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
    // Com o modelo dentro do app: a leitura funciona sem internet, que o app não tem.
    implementation("com.google.mlkit:text-recognition:16.0.1")

    testImplementation("junit:junit:4.13.2")
    // O org.json do android.jar não funciona em teste JVM.
    testImplementation("org.json:json:20250517")

    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.room:room-testing:2.8.5")
}

/** O app promete não ter internet, e uma biblioteca nova pode trazer a permissão sem ninguém notar. */
abstract class CheckNoNetworkPermission : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val manifest: RegularFileProperty

    @TaskAction
    fun check() {
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(manifest.get().asFile)
        val declared = listOf("uses-permission", "uses-permission-sdk-23").flatMap { tag ->
            val nodes = document.getElementsByTagName(tag)
            (0 until nodes.length).map { nodes.item(it).attributes.getNamedItem("android:name").nodeValue }
        }
        val network = declared.filter { it in networkPermissions }
        if (network.isNotEmpty()) {
            throw GradleException("O manifesto final pede acesso à rede: ${network.joinToString()}")
        }
    }

    private companion object {
        val networkPermissions = setOf(
            "android.permission.INTERNET",
            "android.permission.ACCESS_NETWORK_STATE",
            "android.permission.ACCESS_WIFI_STATE"
        )
    }
}

androidComponents.onVariants { variant ->
    val name = variant.name.replaceFirstChar(Char::uppercase)
    val checkNoNetwork = tasks.register<CheckNoNetworkPermission>("checkNoNetworkPermission$name") {
        group = "verification"
        description = "Confere que o manifesto final (${variant.name}) não pede acesso à rede."
        manifest = variant.artifacts.get(SingleArtifact.MERGED_MANIFEST)
    }
    // O assemble$name só nasce depois desta configuração.
    tasks.matching { it.name == "check" || it.name == "assemble$name" }.configureEach { dependsOn(checkNoNetwork) }
}

tasks.withType<Test>().configureEach {
    // Há testes que leem o XML de cores do carro e o catálogo: sem isto, mudar só eles não os executa de novo.
    inputs.files("src/main/res/values/colors_car.xml", "src/main/res/values-night/colors_car.xml")
    inputs.file("src/main/assets/inmetro_veiculos.json")
    maxParallelForks = (Runtime.getRuntime().availableProcessors() / 4).coerceAtLeast(1)
}
