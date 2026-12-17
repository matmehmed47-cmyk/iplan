plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "net.iplan"
    compileSdk = 36
    defaultConfig {
        // Deneme sürümü: eski iPlan'ın yanına ayrı uygulama olarak kurulur ("iPlan K"). Asıl iPlan'ın yerine geçmek için "net.iplan" yap.
        applicationId = System.getenv("UYGULAMA_KIMLIK") ?: "net.iplan.kotlin"
        minSdk = 26
        targetSdk = 36
        versionCode = (System.getenv("SURUM_KODU") ?: "1").toInt()
        versionName = System.getenv("SURUM_ADI") ?: "1"
        buildConfigField("boolean", "OE", System.getenv("OE") ?: "true")
        // Link sürümü: Verki Hocam'ın sunucusuyla. Play sürümü (VERKI_SUNUCU=false): kullanıcı kendi Gemini anahtarını bağlar.
        buildConfigField("boolean", "VERKI_SUNUCU", System.getenv("VERKI_SUNUCU") ?: "true")
        // Verki cevabı bildirimleri bu adrese e-postayla gelir; boşsa WhatsApp'ta hazır mesaj açılır.
        buildConfigField("String", "BILDIR_EPOSTA", "\"" + (System.getenv("BILDIR_EPOSTA") ?: "") + "\"")
        resValue("string", "uygulama_adi", System.getenv("UYGULAMA_ADI") ?: "iPlan K")
    }
    buildFeatures { compose = true; buildConfig = true }
    signingConfigs {
        create("yayin") {
            storeFile = file(System.getenv("IMZA_DOSYA") ?: "imza.p12")
            storeType = "pkcs12"
            storePassword = System.getenv("IMZA_SIFRE")
            keyAlias = "iplan"
            keyPassword = System.getenv("IMZA_SIFRE")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (System.getenv("IMZA_SIFRE") != null) signingConfigs.getByName("yayin") else signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    testOptions { unitTests.isReturnDefaultValues = true }
}

dependencies {
    val bom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(bom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303") // birim testlerinde gerçek JSON (Android'inki sahte)
}

// GitHub'da imza anahtarı bulunamazsa sessizce deneme imzasıyla APK çıkmasın: derleme dursun.
if (System.getenv("GITHUB_ACTIONS") == "true" && System.getenv("IMZA_SIFRE") == null) {
    tasks.configureEach {
        if (name == "assembleRelease" || name == "bundleRelease") doFirst { throw GradleException("İmza anahtarı yok: yayın sürümü deneme imzasıyla çıkmasın diye durdum.") }
    }
}
