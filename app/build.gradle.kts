plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// Versión: en GitHub Actions se pasa con -PappVersionName=1.2.0 (sale del tag "v1.2.0").
// El versionCode se calcula solo: 1.2.3 -> 10203.
val appVersionName = (project.findProperty("appVersionName") as String?) ?: "1.0.0"
val appVersionCode = appVersionName.split(".").map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
    .let { p -> p.getOrElse(0) { 0 } * 10000 + p.getOrElse(1) { 0 } * 100 + p.getOrElse(2) { 0 } }

// Firma de release: la ponen los "secrets" de GitHub (o tus variables de entorno).
val keystoreFile: String? = System.getenv("KEYSTORE_FILE")

android {
    namespace = "com.eduardo.horarios"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.eduardo.horarios"
        minSdk = 26
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Cada prueba empieza con la app recién instalada y guarda capturas en build/outputs
        testInstrumentationRunnerArguments["clearPackageData"] = "true"
        testInstrumentationRunnerArguments["useTestStorageService"] = "true"
    }

    testOptions {
        execution = "ANDROIDX_TEST_ORCHESTRATOR"
        animationsDisabled = true
        unitTests.isReturnDefaultValues = true
    }

    signingConfigs {
        if (keystoreFile != null) {
            create("release") {
                storeFile = file(keystoreFile)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    // Dos variantes de la misma app:
    //  - github: se instala con APK y se actualiza sola desde las Releases.
    //  - play:   para Google Play (sin autoactualizador ni permiso de instalar paquetes).
    flavorDimensions += "store"
    productFlavors {
        create("github") {
            dimension = "store"
            buildConfigField("boolean", "SELF_UPDATE", "true")
        }
        create("play") {
            dimension = "store"
            // En Google Play la app es «Horaria» de Grulla Studio. Este nombre de paquete no se puede
            // cambiar una vez publicada (la variante GitHub sigue con com.eduardo.horarios).
            applicationId = "com.grullastudio.horaria"
            buildConfigField("boolean", "SELF_UPDATE", "false")
        }
    }

    buildTypes {
        release {
            if (keystoreFile != null) signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    // Google Play parte el .aab por idiomas y solo instala el del móvil. Como la app deja elegir
    // idioma dentro de Ajustes, hay que incluir todos: si no, al elegir inglés en un móvil en español
    // solo se traduce lo que viene del sistema (la fecha) y el resto sigue en español.
    bundle {
        language { enableSplit = false }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // Android Lint (check «lint» de los PR). Los avisos que ya había al activarlo están en
    // lint-baseline.xml y no bloquean: solo fallan los errores nuevos.
    lint {
        baseline = file("lint-baseline.xml")
        textReport = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.zxing.core)
    // Lector de QR de Google Play (importar un horario compartido); no pide permiso de cámara
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
    // Suscripción Horarios Pro (solo en la variante de Google Play)
    // Versión 8: Google Play no acepta apps con la 7 desde el 31/08/2026 (la 8 vale hasta el 31/08/2027)
    "playImplementation"("com.android.billingclient:billing:8.3.0")
    debugImplementation(libs.androidx.ui.tooling)

    // Pruebas en el ordenador (lógica pura)
    testImplementation("junit:junit:4.13.2")
    // org.json de verdad (en Android viene con el sistema; en el ordenador hace falta para BackupFormat)
    testImplementation("org.json:json:20240303")

    // Pruebas en emulador (pantallas, base de datos)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:rules:1.6.1")
    androidTestImplementation("androidx.test:core-ktx:1.6.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation("androidx.test.services:storage:1.5.0")
    androidTestUtil("androidx.test:orchestrator:1.5.1")
    androidTestUtil("androidx.test.services:test-services:1.5.0")
}
