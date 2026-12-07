import java.util.Properties

// AGP 9 trae Kotlin integrado: ya no se aplica el plugin org.jetbrains.kotlin.android.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.roborazzi)
}

/** Valores de local.properties (no se sube al repositorio). */
val propiedadesLocales = Properties().apply {
    val archivo = rootProject.file("local.properties")
    if (archivo.isFile) archivo.inputStream().use { load(it) }
}

fun propiedad(nombre: String, porDefecto: String): String =
    (propiedadesLocales.getProperty(nombre) ?: System.getenv(nombre))?.takeIf { it.isNotBlank() } ?: porDefecto

android {
    namespace = "mx.gotadevida"
    compileSdk = 37

    defaultConfig {
        applicationId = "mx.gotadevida"
        minSdk = 26
        targetSdk = 37
        versionCode = 7
        versionName = "0.7.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // En el emulador, localhost de la computadora es 10.0.2.2.
        buildConfigField("String", "API_BASE_URL", "\"${propiedad("API_BASE_URL", "http://10.0.2.2:8080/")}\"")
        // ID de cliente WEB de OAuth (Google Cloud Console). Vacío = se oculta "Continuar con Google".
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"${propiedad("GOOGLE_WEB_CLIENT_ID", "")}\"")
        // Firebase Cloud Messaging sin google-services.json: los datos van en local.properties.
        // Vacíos = la app funciona igual, solo no recibe avisos push.
        listOf("FIREBASE_APP_ID", "FIREBASE_API_KEY", "FIREBASE_PROJECT_ID", "FIREBASE_SENDER_ID").forEach {
            buildConfigField("String", it, "\"${propiedad(it, "")}\"")
        }
    }

    // Llave de depuración fija (contraseñas estándar de Android, no es secreta): el APK de
    // cualquier compu o del CI tiene la misma huella SHA-1, que Google pide para iniciar sesión,
    // y cada APK nuevo se instala encima del anterior sin desinstalar.
    signingConfigs {
        getByName("debug") {
            storeFile = file("firma/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        // Llave de la versión final: vive fuera del repositorio. En el CI llega por secretos
        // (FIRMA_ARCHIVO es la ruta donde el CI la deja); en una compu, en local.properties.
        val archivoFirma = propiedad("FIRMA_ARCHIVO", "")
        if (archivoFirma.isNotEmpty() && file(archivoFirma).isFile) {
            create("release") {
                storeFile = file(archivoFirma)
                storePassword = propiedad("FIRMA_CLAVE", "")
                keyAlias = propiedad("FIRMA_ALIAS", "gotadevida")
                keyPassword = propiedad("FIRMA_CLAVE_ALIAS", propiedad("FIRMA_CLAVE", ""))
            }
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            // Versión final: R8 quita el código y los recursos que no se usan (APK más ligero y rápido).
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
        // Robolectric necesita los recursos (fuentes, textos, colores) para las capturas de pantalla.
        unitTests.isIncludeAndroidResources = true
        unitTests.all { prueba ->
            // Sin red (o con límite de descargas): ROBOLECTRIC_DEPS apunta a una carpeta con el
            // android-all-instrumented ya descargado. En el CI no hace falta.
            System.getenv("ROBOLECTRIC_DEPS")?.let { carpeta ->
                prueba.systemProperty("robolectric.offline", "true")
                prueba.systemProperty("robolectric.dependency.dir", carpeta)
            }
        }
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.navigation.compose)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.viewmodel.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)

    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.google.id)

    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)
    implementation(libs.osmdroid)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.mlkit.barcode)
    implementation(libs.zxing.core)
    implementation(libs.androidx.glance.appwidget)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.turbine)

    // Capturas de pantalla sin teléfono: Robolectric dibuja la pantalla y Roborazzi guarda el PNG.
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
